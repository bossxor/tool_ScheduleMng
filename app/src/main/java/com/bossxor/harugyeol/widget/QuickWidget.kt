package com.bossxor.harugyeol.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import androidx.compose.ui.graphics.toArgb
import com.bossxor.harugyeol.ui.HabitArt
import com.bossxor.harugyeol.ui.palette
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.bossxor.harugyeol.HarugyeolApp
import com.bossxor.harugyeol.MainActivity
import com.bossxor.harugyeol.R
import com.bossxor.harugyeol.habit.MeasureType
import com.bossxor.harugyeol.habit.addAmount
import com.bossxor.harugyeol.habit.amountText
import com.bossxor.harugyeol.habit.counts
import com.bossxor.harugyeol.habit.dayState
import com.bossxor.harugyeol.habit.goalFor
import com.bossxor.harugyeol.habit.isDone
import com.bossxor.harugyeol.habit.logOf
import com.bossxor.harugyeol.habit.setTotal
import com.bossxor.harugyeol.reminders.Notifier
import com.bossxor.harugyeol.reminders.ReminderScheduler
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

private const val EXTRA_HABIT = "habitId"
private const val EXTRA_DATE = "date"

private val rows = listOf(R.id.quick_row_1, R.id.quick_row_2, R.id.quick_row_3, R.id.quick_row_4)
private val icons = listOf(R.id.quick_icon_1, R.id.quick_icon_2, R.id.quick_icon_3, R.id.quick_icon_4)
private val names = listOf(R.id.quick_name_1, R.id.quick_name_2, R.id.quick_name_3, R.id.quick_name_4)
private val buttons = listOf(R.id.quick_button_1, R.id.quick_button_2, R.id.quick_button_3, R.id.quick_button_4)

/** 홈 화면 전용. 습관 이름이 보이므로 잠금화면 위젯으로는 제공하지 않는다. */
class QuickWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in listOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) refresh(context)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickWidget::class.java))
            if (ids.isEmpty()) return
            manager.updateAppWidget(ids, build(context))
        }

        fun build(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_quick)
            val today = LocalDate.now()
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            views.setOnClickPendingIntent(R.id.quick_title, open)
            // 아직 남은 습관을 먼저 보여준다
            val habits = try {
                (context.applicationContext as HarugyeolApp).store.state.value.habits
                    .filter { it.archivedAt == null && it.dayState(today).counts }
                    .sortedWith(compareBy({ it.dayState(today).isDone }, { it.sortOrder }))
            } catch (_: Exception) { emptyList() }
            views.setViewVisibility(R.id.quick_empty, if (habits.isEmpty()) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.quick_list, if (habits.isEmpty()) View.GONE else View.VISIBLE)
            views.setOnClickPendingIntent(R.id.quick_empty, open)
            rows.forEachIndexed { i, row ->
                val h = habits.getOrNull(i)
                // 빈 칸도 자리를 차지해 습관이 적어도 카드 높이가 늘어나지 않는다
                views.setViewVisibility(row, if (h == null) View.INVISIBLE else View.VISIBLE)
                if (h == null) return@forEachIndexed
                val color = palette(h.colorIndex)
                views.setColorStateList(row, "setBackgroundTintList", ColorStateList.valueOf(color.fill.toArgb()))
                views.setTextColor(names[i], color.onFill.toArgb())
                views.setImageViewResource(icons[i], HabitArt.drawables[h.iconKey] ?: R.drawable.habit_star)
                val done = h.dayState(today).isDone
                val amount = h.logOf(today)?.amount ?: 0
                val target = h.goalFor(today)?.targetAmount ?: 1
                views.setTextViewText(names[i], if (h.measureType == MeasureType.CHECK) h.name else "${h.name} ${h.amountText(amount, target)}")
                views.setTextViewText(buttons[i], when {
                    done -> "✓"
                    h.measureType == MeasureType.CHECK -> "완료"
                    h.measureType == MeasureType.QUANTITY -> "＋1"
                    else -> "열기"
                })
                views.setOnClickPendingIntent(names[i], open)
                // 행마다 다른 requestCode를 써서 버튼 액션이 서로 덮이지 않게 한다
                views.setOnClickPendingIntent(buttons[i], if (done || h.measureType == MeasureType.DURATION) open else PendingIntent.getBroadcast(
                    context, i + 1,
                    Intent(context, QuickRecordReceiver::class.java)
                        .setData(Uri.Builder().scheme("haru").authority("quick").appendPath(h.id).appendPath(today.toString()).build())
                        .putExtra(EXTRA_HABIT, h.id).putExtra(EXTRA_DATE, today.toString()),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ))
            }
            return views
        }
    }
}

/** 위젯 버튼. 화면에 그린 날짜가 지났으면 기록하지 않고 새로 그린다. */
class QuickRecordReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_HABIT) ?: return
        val today = LocalDate.now()
        if (intent.getStringExtra(EXTRA_DATE) != today.toString()) return QuickWidget.refresh(context)
        try {
            val store = (context.applicationContext as HarugyeolApp).store
            runBlocking {
                store.update { data ->
                    val h = data.habits.first { it.id == id }
                    val now = System.currentTimeMillis()
                    if (h.measureType == MeasureType.QUANTITY) data.addAmount(id, today, 100, today, now)
                    else data.setTotal(id, today, 1, today, now)
                }
            }
            Notifier.cancel(context, id)
            ReminderScheduler.rescheduleAll(context, store.state.value)
        } catch (_: Exception) {
            // 기록할 수 없는 상태(삭제·보관·비대상)면 화면만 갱신한다
        }
        QuickWidget.refresh(context)
    }
}
