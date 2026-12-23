package com.bossxor.harugyeol.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.extra.bestWeekday
import com.bossxor.harugyeol.extra.dayScores
import com.bossxor.harugyeol.extra.weekCompare
import com.bossxor.harugyeol.habit.rate
import com.bossxor.harugyeol.habit.weekStart
import java.time.LocalDate

private const val WEEKS = 17

@Composable
fun ReportScreen(data: AppData, today: LocalDate, onOpen: (String) -> Unit) {
    val c = LocalHaru.current
    val scores = remember(data.habits, today) { data.dayScores(weekStart(today).minusWeeks(WEEKS - 1L), today) }
    val week = remember(data.habits, today) { data.weekCompare(today) }
    val best = remember(data.habits, today) { data.bestWeekday(today) }
    val ranking = remember(data.habits, today) {
        data.habits.filter { it.archivedAt == null }
            .mapNotNull { h -> h.rate(today.minusDays(30), today, today)?.let { h to it.percent } }
            .sortedByDescending { it.second }
    }
    val notes = data.dayNotes.sortedByDescending { it.date }.take(7)

    Column(Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("리포트", style = HaruType.title, color = c.text)
        if (data.habits.isEmpty()) {
            HabitArtIcon("state_empty_habits", Modifier.size(140.dp).align(Alignment.CenterHorizontally))
            Text("습관을 만들고 기록하면 여기에 쌓여요", style = HaruType.body, color = c.textSub)
            return@Column
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigStat("이번 주", week.thisWeek?.let { "$it%" } ?: "–", HabitPalettes[1], Modifier.weight(1f))
            BigStat("지난주 같은 때", week.lastWeek?.let { "$it%" } ?: "–", HabitPalettes[2], Modifier.weight(1f))
        }
        if (week.thisWeek != null && week.lastWeek != null) {
            val diff = week.thisWeek - week.lastWeek
            Text(
                if (diff > 0) "지난주보다 ${diff}%p 올랐어요" else if (diff < 0) "지난주보다 ${-diff}%p 낮아요. 다시 채워 봐요" else "지난주와 같아요",
                style = HaruType.headline, color = c.text,
            )
        }

        PopCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("달성 잔디 · 최근 ${WEEKS}주", style = HaruType.headline, color = c.text)
                Text("진한 칸일수록 그날 많이 달성했어요", style = HaruType.caption, color = c.textSub)
                // 열 = 주, 행 = 월~일. 진할수록 그날 많이 달성했다.
                Row(Modifier.fillMaxWidth().semantics { contentDescription = "최근 ${WEEKS}주 달성 잔디" }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    scores.chunked(7).forEach { weekDays ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (i in 0..6) {
                                val s = weekDays.getOrNull(i)
                                Box(
                                    Modifier.fillMaxWidth().aspectRatio(1f).background(
                                        when {
                                            s == null -> Color.Transparent
                                            s.total == 0 || s.done == 0 -> c.stripeBg
                                            else -> HabitPalettes[3].fill.copy(alpha = 0.25f + 0.75f * s.ratio)
                                        },
                                        RoundedCornerShape(4.dp),
                                    ).border(if (s?.date == today) 2.dp else 0.dp, if (s?.date == today) c.outline else Color.Transparent, RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        best?.let { (day, percent) ->
            PopCard(Modifier.fillMaxWidth(), fill = HabitPalettes[3].tintBg(c)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HabitArtIcon("star", Modifier.size(48.dp))
                    Column {
                        Text("가장 잘 지키는 요일", style = HaruType.bodyS, color = c.textSub)
                        Text("${"월화수목금토일"[day.value - 1]}요일 · $percent%", style = HaruType.title, color = c.text)
                    }
                }
            }
        }

        if (ranking.isNotEmpty()) {
            Text("습관별 달성률 · 최근 30일", style = HaruType.headline, color = c.text)
            ranking.forEachIndexed { i, (h, percent) ->
                val p = palette(h.colorIndex)
                PopCard(Modifier.fillMaxWidth(), onClick = { onOpen(h.id) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (i < 3) HabitArtIcon(listOf("ms_30", "ms_7", "ms_3")[i], Modifier.size(32.dp))
                        else Text("${i + 1}", style = HaruType.headline, color = c.textSub, modifier = Modifier.width(32.dp))
                        HabitArtIcon(h.iconKey, Modifier.size(32.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(h.name, style = HaruType.headline, color = c.text, maxLines = 1)
                            Box(Modifier.fillMaxWidth().height(10.dp).background(c.stripeBg, RoundedCornerShape(6.dp))) {
                                if (percent > 0) Box(Modifier.fillMaxWidth(percent / 100f).fillMaxHeight().background(p.fill, RoundedCornerShape(6.dp)))
                            }
                        }
                        Text("$percent%", style = HaruType.number, color = p.accent(c))
                    }
                }
            }
        } else Text("하루가 지나면 습관별 달성률이 보여요", style = HaruType.bodyS, color = c.textSub)

        if (notes.isNotEmpty()) {
            Text("최근 남긴 하루", style = HaruType.headline, color = c.text)
            notes.forEach { n ->
                PopCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (n.mood > 0) HabitArtIcon("mood_${n.mood}", Modifier.size(36.dp))
                        Column {
                            Text("${n.date.monthValue}월 ${n.date.dayOfMonth}일", style = HaruType.caption, color = c.textSub)
                            if (n.text.isNotEmpty()) Text(n.text, style = HaruType.body, color = c.text)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BigStat(label: String, value: String, p: HabitPalette, modifier: Modifier) {
    val c = LocalHaru.current
    PopCard(modifier, fill = p.tintBg(c)) {
        Column(Modifier.padding(16.dp)) {
            Text(value, style = HaruType.display, color = p.accent(c))
            Text(label, style = HaruType.bodyS, color = c.textSub)
        }
    }
}
