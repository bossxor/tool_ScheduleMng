package com.bossxor.harugyeol.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.extra.challengeProgress
import com.bossxor.harugyeol.extra.noteOn
import com.bossxor.harugyeol.habit.Habit
import java.time.LocalDate

private val moodNames = listOf("힘들어요", "별로예요", "그냥 그래요", "좋아요", "최고예요")

/** 오늘의 기분과 한 줄 메모 */
@Composable
fun MoodCard(data: AppData, today: LocalDate, onSave: (mood: Int, text: String) -> Unit) {
    val c = LocalHaru.current
    val note = data.noteOn(today)
    val mood = note?.mood ?: 0
    var text by remember(today, note?.text) { mutableStateOf(note?.text.orEmpty()) }
    PopCard(Modifier.fillMaxWidth(), fill = HabitPalettes[2].tintBg(c)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("오늘 하루 어땠어요?", style = HaruType.headline, color = c.text)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (i in 1..5) {
                    val on = mood == i
                    Box(
                        Modifier.size(52.dp)
                            .background(if (on) Color.White else Color.Transparent, CircleShape)
                            .border(if (on) 3.dp else 0.dp, if (on) c.outline else Color.Transparent, CircleShape)
                            .clickable(onClickLabel = moodNames[i - 1]) { onSave(if (on) 0 else i, text) }
                            .semantics { contentDescription = moodNames[i - 1] + if (on) ", 선택됨" else "" },
                        contentAlignment = Alignment.Center,
                    ) { HabitArtIcon("mood_$i", Modifier.size(36.dp).alpha(if (mood == 0 || on) 1f else 0.4f)) }
                }
            }
            HaruTextField(text, { text = it.take(500) }, "한 줄 남겨 보세요", Modifier.fillMaxWidth())
            if (text.trim() != note?.text.orEmpty()) {
                PillButton("메모 저장", HabitPalettes[1].fill, Color.White, Modifier.fillMaxWidth()) { onSave(mood, text) }
            }
        }
    }
}

/** 홈의 루틴 바로가기 */
@Composable
fun RoutineRow(data: AppData, onRun: (String) -> Unit, onNew: () -> Unit) {
    val c = LocalHaru.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("루틴", style = HaruType.headline, color = c.text)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            data.routines.forEachIndexed { i, r ->
                val p = HabitPalettes[i % HabitPalettes.size]
                PillButton("▶ ${r.name} ${r.habitIds.size}", p.fill, p.onFill) { onRun(r.id) }
            }
            PillButton("＋ 루틴 만들기", c.surface, c.text, onClick = onNew)
        }
    }
}

/** 습관 상세의 챌린지 */
@Composable
fun ChallengeCard(data: AppData, habit: Habit, today: LocalDate, onStart: (Int) -> Unit, onEnd: () -> Unit) {
    val c = LocalHaru.current
    val p = palette(habit.colorIndex)
    val ch = data.challenges.firstOrNull { it.habitId == habit.id }
    PopCard(Modifier.fillMaxWidth(), fill = p.tintBg(c)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (ch == null) {
                Text("챌린지 도전", style = HaruType.headline, color = c.text)
                Text("오늘부터 목표를 달성한 날이 쌓여요. 연속이 아니어도 괜찮아요.", style = HaruType.bodyS, color = c.textSub)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 21, 66).forEach { n -> PillButton("${n}일", p.fill, p.onFill, Modifier.weight(1f)) { onStart(n) } }
                }
            } else {
                val done = habit.challengeProgress(ch, today)
                val complete = done >= ch.days
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HabitArtIcon(if (complete) "ms_100" else "flag", Modifier.size(56.dp))
                    Column {
                        Text(if (complete) "${ch.days}일 챌린지 완주!" else "${ch.days}일 챌린지", style = HaruType.headline, color = c.text)
                        Text("$done / ${ch.days}일 달성", style = HaruType.number, color = p.accent(c))
                    }
                }
                Box(Modifier.fillMaxWidth().height(14.dp).background(c.surface, CircleShape).border(2.dp, c.outline, CircleShape)) {
                    if (done > 0) Box(Modifier.fillMaxWidth(done.toFloat() / ch.days).fillMaxHeight().background(p.fill, CircleShape))
                }
                PillButton(if (complete) "새 챌린지 고르기" else "그만하기", c.surface, c.text, onClick = onEnd)
            }
        }
    }
}
