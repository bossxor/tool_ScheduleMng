package com.bossxor.harugyeol.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.extra.Routine
import com.bossxor.harugyeol.habit.MeasureType
import com.bossxor.harugyeol.habit.amountText
import com.bossxor.harugyeol.habit.dayState
import com.bossxor.harugyeol.habit.goalFor
import com.bossxor.harugyeol.habit.isDone
import com.bossxor.harugyeol.habit.logOf
import java.time.LocalDate

@Composable
fun RoutineEditScreen(
    data: AppData, initial: Routine?, onBack: () -> Unit,
    onSave: (name: String, ids: List<String>) -> Unit, onDelete: () -> Unit,
) {
    val c = LocalHaru.current
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    // 선택한 순서가 실행 순서다
    var ids by rememberSaveable { mutableStateOf(ArrayList(initial?.habitIds.orEmpty())) }
    val habits = data.habits.filter { it.archivedAt == null }.sortedBy { it.sortOrder }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar(if (initial == null) "루틴 만들기" else "루틴 편집", onBack) {
            PillButton("저장", HabitPalettes[1].fill, Color.White) { onSave(name, ids) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HaruTextField(name, { name = it }, "예: 아침 루틴", Modifier.fillMaxWidth())
            Text("습관을 누른 순서대로 진행해요", style = HaruType.bodyS, color = c.textSub)
            if (habits.isEmpty()) Text("먼저 습관을 만들어 주세요", style = HaruType.body, color = c.textSub)
            habits.forEach { h ->
                val order = ids.indexOf(h.id)
                val p = palette(h.colorIndex)
                PopCard(
                    Modifier.fillMaxWidth(), fill = if (order >= 0) p.tintBg(c) else c.surface,
                    onClick = { ids = ArrayList(if (order >= 0) ids - h.id else ids + h.id) },
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Sticker(h.name, p, h.dayState(LocalDate.now()), 0f, 48.dp, h.iconKey)
                        Text(h.name, style = HaruType.headline, color = c.text, modifier = Modifier.weight(1f))
                        if (order >= 0) Text("${order + 1}", style = HaruType.display, color = p.accent(c))
                    }
                }
            }
            if (initial != null) PillButton("루틴 삭제", c.errorBg, c.errorText, Modifier.fillMaxWidth(), onClick = onDelete)
        }
    }
}

/** 루틴의 습관을 하나씩 처리한다. 달성 여부는 저장된 기록에서 계산한다. */
@Composable
fun RoutineRunScreen(
    data: AppData, routine: Routine, today: LocalDate, onBack: () -> Unit, onEdit: () -> Unit,
    onCheck: (String) -> Unit, onPlusOne: (String) -> Unit, onTimer: (String) -> Unit,
) {
    val c = LocalHaru.current
    val habits = routine.habitIds.mapNotNull { id -> data.habits.firstOrNull { it.id == id && it.archivedAt == null } }
    // 다시 들어오면 아직 안 한 습관부터 이어간다
    var index by rememberSaveable(routine.id) { mutableStateOf(habits.indexOfFirst { !it.dayState(today).isDone }.coerceAtLeast(0)) }
    val doneCount = habits.count { it.dayState(today).isDone }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar(routine.name, onBack) { PillButton("편집", c.surface, c.text, onClick = onEdit) }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (index >= habits.size) {
                HabitArtIcon("state_all_done", Modifier.size(160.dp))
                Text(if (habits.isEmpty()) "진행할 습관이 없어요" else "루틴 끝", style = HaruType.display, color = c.text)
                Text("$doneCount / ${habits.size}개 달성", style = HaruType.body, color = c.textSub)
                PillButton("홈으로", HabitPalettes[1].fill, Color.White, Modifier.fillMaxWidth(), onClick = onBack)
                if (habits.isNotEmpty()) PillButton("처음부터", c.surface, c.text, Modifier.fillMaxWidth()) { index = 0 }
                return@Column
            }
            val h = habits[index]
            val p = palette(h.colorIndex)
            val state = h.dayState(today)
            val amount = h.logOf(today)?.amount ?: 0
            val target = h.goalFor(today)?.targetAmount ?: 1
            Text("${index + 1} / ${habits.size}", style = HaruType.headline, color = c.textSub)
            Sticker(h.name, p, state, (amount.toFloat() / target).coerceIn(0f, 1f), 168.dp, h.iconKey)
            Text(h.name, style = HaruType.title, color = c.text, textAlign = TextAlign.Center)
            if (h.measureType != MeasureType.CHECK) Text(h.amountText(amount, target), style = HaruType.number, color = p.accent(c))
            when {
                state.isDone -> Text("달성했어요", style = HaruType.headline, color = c.achievedText)
                state == com.bossxor.harugyeol.habit.DayState.REST -> Text("오늘은 쉬는 습관이에요", style = HaruType.body, color = c.textSub)
                h.measureType == MeasureType.CHECK -> PillButton("완료", p.fill, p.onFill, Modifier.fillMaxWidth()) { onCheck(h.id); index++ }
                h.measureType == MeasureType.QUANTITY -> PillButton("＋1", p.fill, p.onFill, Modifier.fillMaxWidth()) { onPlusOne(h.id) }
                else -> PillButton("▶ 타이머", p.fill, p.onFill, Modifier.fillMaxWidth()) { onTimer(h.id) }
            }
            PillButton(if (state.isDone) "다음" else "건너가기", c.surface, c.text, Modifier.fillMaxWidth()) { index++ }
        }
    }
}
