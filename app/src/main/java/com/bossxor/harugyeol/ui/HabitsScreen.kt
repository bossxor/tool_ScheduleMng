package com.bossxor.harugyeol.ui

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.habit.dayProgress
import com.bossxor.harugyeol.habit.DayState
import com.bossxor.harugyeol.habit.GoalMode
import com.bossxor.harugyeol.habit.Habit
import com.bossxor.harugyeol.habit.MeasureType
import com.bossxor.harugyeol.habit.StreakUnit
import com.bossxor.harugyeol.habit.streak
import com.bossxor.harugyeol.habit.amountText
import com.bossxor.harugyeol.habit.counts
import com.bossxor.harugyeol.habit.dayState
import com.bossxor.harugyeol.habit.formatQuantity
import com.bossxor.harugyeol.habit.goalFor
import com.bossxor.harugyeol.habit.goalLabel
import com.bossxor.harugyeol.habit.isDone
import com.bossxor.harugyeol.habit.logOf
import com.bossxor.harugyeol.habit.parseMinutes
import com.bossxor.harugyeol.habit.parseQuantity
import com.bossxor.harugyeol.habit.weekAchievedDays
import com.bossxor.harugyeol.habit.weekStart
import com.bossxor.harugyeol.habit.weekTarget
import java.time.LocalDate

class HabitActions(
    val addAmount: (id: String, delta: Long) -> Unit,
    val setTotal: (id: String, amount: Long) -> Unit,
    val setSkipped: (id: String, skipped: Boolean) -> Unit,
    val move: (id: String, up: Boolean) -> Unit,
)

@Composable
fun HabitsScreen(
    data: AppData, today: LocalDate, actions: HabitActions,
    onAdd: () -> Unit, onOpen: (String) -> Unit, onTimer: (String) -> Unit,
    onArchive: () -> Unit,
    onStickers: () -> Unit, onDate: (LocalDate) -> Unit, banner: String = "",
    extras: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
) {
    val c = LocalHaru.current
    val habits = data.habits.filter { it.archivedAt == null }.sortedBy { it.sortOrder }
    val states = habits.associate { it.id to it.dayState(today) }
    fun state(h: Habit) = states.getValue(h.id)

    val daily = habits.filter { state(it) in setOf(DayState.EMPTY, DayState.PARTIAL) && it.goalFor(today)?.mode != GoalMode.WEEKLY_COUNT }
    val weekly = habits.filter { state(it) in setOf(DayState.EMPTY, DayState.PARTIAL) && it.goalFor(today)?.mode == GoalMode.WEEKLY_COUNT }
    val finished = habits.filter { state(it).isDone || state(it) == DayState.SKIPPED }
    val rest = habits.filter { state(it) == DayState.REST }
    var restOpen by remember { mutableStateOf(false) }
    var reorder by remember { mutableStateOf(false) }
    var dialogHabit by remember { mutableStateOf<Habit?>(null) }
    val timerHabit = data.timer?.habitId
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(habits.isEmpty()) { if (habits.isEmpty()) listState.scrollToItem(0) }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(16.dp, if (habits.isEmpty() || reorder) 16.dp else 0.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (habits.isEmpty() || reorder) item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("하루결", style = HaruType.title, color = c.text)
                        Text("${today.monthValue}월 ${today.dayOfMonth}일 · ${"월화수목금토일"[today.dayOfWeek.value - 1]}요일", style = HaruType.bodyS, color = c.textSub)
                    }
                    if (reorder) {
                        PillButton("완료", HabitPalettes[1].fill, Color.White) { reorder = false }
                    } else {
                        TextAction("순서") { reorder = true }
                        TextAction("보관함", onArchive)
                    }
                }
            }
            if (habits.isNotEmpty() && !reorder) item(key = "hero") {
                HeroHeader(habits, states, today, onStickers, onDate, { reorder = true }, onArchive)
            }
            if (banner.isNotEmpty() && !reorder) item {
                PopCard(Modifier.fillMaxWidth(), fill = HabitPalettes[1].tintBg(c)) {
                    Text(banner, style = HaruType.body, color = HabitPalettes[1].accent(c), modifier = Modifier.padding(14.dp))
                }
            }
            if (data.timer != null && timerHabit != null && !reorder) {
                val th = habits.firstOrNull { it.id == timerHabit }
                if (th != null) item {
                    PopCard(Modifier.fillMaxWidth(), fill = HabitPalettes[2].tintBg(c), onClick = { onTimer(th.id) }) {
                        Text(
                            "${th.name} 타이머가 켜져 있어요 · 눌러서 열기",
                            style = HaruType.body, color = HabitPalettes[2].accent(c), modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
            if (reorder) {
                items(habits, key = { it.id }) { h ->
                    ReorderRow(h, first = h.id == habits.first().id, last = h.id == habits.last().id, actions)
                }
            } else {
                if (habits.isNotEmpty()) item { extras() }
                if (habits.isEmpty()) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HabitArtIcon("state_empty_habits", Modifier.size(148.dp))
                            Text("작은 시작이 하루를 바꿔요", style = HaruType.headline, color = c.text)
                            Text("물 한 잔, 짧은 산책처럼\n부담 없는 습관부터 기록해 보세요.", style = HaruType.body, color = c.textSub, textAlign = TextAlign.Center)
                            PillButton("첫 습관 만들기", HabitPalettes[1].fill, HabitPalettes[1].onFill, onClick = onAdd)
                        }
                    }
                }
                section("오늘 할 습관", daily) { HabitCard(it, today, state(it), actions, { onOpen(it.id) }, { onTimer(it.id) }) { dialogHabit = it } }
                section("이번 주 목표", weekly) { HabitCard(it, today, state(it), actions, { onOpen(it.id) }, { onTimer(it.id) }) { dialogHabit = it } }
                section("끝낸 습관", finished) { HabitCard(it, today, state(it), actions, { onOpen(it.id) }, { onTimer(it.id) }) { dialogHabit = it } }
                if (rest.isNotEmpty()) {
                    item {
                        Text(
                            (if (restOpen) "▾ " else "▸ ") + "오늘 쉬는 습관 (${rest.size})",
                            style = HaruType.headline, color = c.textSub,
                            modifier = Modifier.clickable { restOpen = !restOpen }.padding(vertical = 12.dp),
                        )
                    }
                    if (restOpen) items(rest, key = { it.id }) {
                        HabitCard(it, today, DayState.REST, actions, { onOpen(it.id) }, {}) {}
                    }
                }
                if (habits.isNotEmpty()) item { footer() }
            }
        }
        if (habits.isNotEmpty() && !reorder) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .size(60.dp)
                    .background(HabitPalettes[1].fill, RoundedCornerShape(22.dp))
                    .semantics { contentDescription = "습관 추가" }
                    .clickable(onClickLabel = "습관 추가", onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Text("＋", style = HaruType.title, color = Color.White) }
        }
    }

    dialogHabit?.let { h ->
        AmountDialog(h, today, onDismiss = { dialogHabit = null }) { amount ->
            actions.setTotal(h.id, amount)
            dialogHabit = null
        }
    }
}

@Composable
private fun TextAction(text: String, onClick: () -> Unit) {
    Box(Modifier.heightIn48().clickable(onClick = onClick).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
        Text(text, style = HaruType.body, color = LocalHaru.current.textSub)
    }
}

private fun Modifier.heightIn48() = this.then(Modifier.heightIn(min = 48.dp))

@Composable
private fun ReorderRow(h: Habit, first: Boolean, last: Boolean, actions: HabitActions) {
    val c = LocalHaru.current
    PopCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Sticker(h.name, palette(h.colorIndex), DayState.REST, 0f, 44.dp, h.iconKey)
            Text(h.name, style = HaruType.headline, color = c.text, maxLines = 1, modifier = Modifier.weight(1f))
            ArrowButton("▲", "${h.name} 위로", enabled = !first) { actions.move(h.id, true) }
            ArrowButton("▼", "${h.name} 아래로", enabled = !last) { actions.move(h.id, false) }
        }
    }
}

@Composable
private fun ArrowButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalHaru.current
    Box(
        Modifier.size(48.dp).clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(symbol, style = HaruType.headline, color = if (enabled) c.text else c.stripe) }
}

private fun LazyListScope.section(title: String, list: List<Habit>, card: @Composable (Habit) -> Unit) {
    if (list.isEmpty()) return
    item(key = "h-$title") { SectionTitle(title) }
    items(list, key = { it.id }) { card(it) }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = HaruType.headline, color = LocalHaru.current.text, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun HeroHeader(
    habits: List<Habit>, states: Map<String, DayState>, today: LocalDate,
    onStickers: () -> Unit, onDate: (LocalDate) -> Unit, onReorder: () -> Unit, onArchive: () -> Unit,
) {
    val counted = habits.filter { states.getValue(it.id).counts }
    val done = counted.count { states.getValue(it.id).isDone }
    val hour = java.time.LocalTime.now().hour
    val (greeting, heroKey, heroIndex) = when (hour) {
        in 5..10 -> Triple("좋은 아침", "hero_morning", 1)
        in 11..16 -> Triple("좋은 오후", "hero_day", 1)
        in 17..20 -> Triple("좋은 저녁", "hero_evening", 0)
        else -> Triple("편안한 밤", "hero_night", 1)
    }
    val allDone = counted.isNotEmpty() && done == counted.size
    val field = HabitPalettes[if (allDone) 3 else heroIndex]
    val streak = habits.map { it.streak(today) }.filter { it.unit == StreakUnit.DAY }.maxOfOrNull { it.current } ?: 0
    ColorField(field.fill, Modifier.fullBleed()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("하루결", style = HaruType.title, color = field.onFill)
                Text("${today.monthValue}월 ${today.dayOfMonth}일 · ${"월화수목금토일"[today.dayOfWeek.value - 1]}요일", style = HaruType.number, color = field.onFill)
            }
            FieldAction("순서", field.onFill, onReorder)
            FieldAction("보관함", field.onFill, onArchive)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (allDone) "오늘 완성" else greeting, style = HaruType.title, color = field.onFill)
                Text(if (counted.isEmpty()) "쉬는 날" else "$done/${counted.size}", style = HaruType.display.copy(fontSize = 56.sp, lineHeight = 60.sp), color = field.onFill)
            }
            HabitArtIcon(if (allDone) "state_all_done" else heroKey, Modifier.size(108.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (streak >= 2) Tag("${streak}일 연속", art = "ic_fire")
            Box(Modifier.heightIn48().clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onStickers), contentAlignment = Alignment.Center) {
                Tag("모은 스티커", Color.White, "star")
            }
        }
        PopCard(Modifier.fillMaxWidth()) {
            Box(Modifier.padding(10.dp)) { WeekStrip(habits, today, onDate) }
        }
    }
}

@Composable
private fun FieldAction(text: String, color: Color, onClick: () -> Unit) {
    Box(Modifier.heightIn48().clickable(onClick = onClick).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
        Text(text, style = HaruType.button, color = color)
    }
}

@Composable
private fun WeekStrip(habits: List<Habit>, today: LocalDate, onDate: (LocalDate) -> Unit) {
    val c = LocalHaru.current
    val start = weekStart(today)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 0..6) {
            val d = start.plusDays(i.toLong())
            val sts = habits.map { it.dayState(d) }.filter { it.counts }
            val allDone = sts.isNotEmpty() && sts.all { it.isDone }
            val someDone = sts.any { it.isDone || it == DayState.PARTIAL }
            val future = d.isAfter(today)
            val progress = if (future) 0f else dayProgress(habits, d)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("월화수목금토일"[i].toString(), style = HaruType.caption, color = c.textSub)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .size(36.dp)
                        .clickable(onClickLabel = "${d.monthValue}월 ${d.dayOfMonth}일 기록 보기") { onDate(d) }
                        .background(if (allDone) HabitPalettes[3].fill else c.surface, CircleShape)
                        .border(
                            if (d == today) 3.dp else if (sts.isEmpty() || future) 1.dp else 2.dp,
                            if (someDone || allDone || d == today) c.outline else c.dashed,
                            CircleShape,
                        )
                        .semantics {
                            contentDescription = "${d.monthValue}월 ${d.dayOfMonth}일, " +
                                if (allDone) "모두 달성" else if (sts.isEmpty()) "대상 없음" else "${sts.count { it.isDone }}/${sts.size} 달성, 진행 ${(progress * 100).toInt()}%"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (someDone && !allDone && !future) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        drawArc(HabitPalettes[3].fill, -90f, 360f * progress, false, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                    }
                    Text(
                        d.dayOfMonth.toString(), style = HaruType.number,
                        color = if (allDone) Color.White else if (future) c.textSub else c.text,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitCard(
    h: Habit, today: LocalDate, state: DayState, actions: HabitActions,
    onOpen: () -> Unit, onTimer: () -> Unit, onInput: () -> Unit,
) {
    val c = LocalHaru.current
    val p = palette(h.colorIndex)
    val goal = h.goalFor(today)
    val log = h.logOf(today)
    val amount = log?.amount ?: 0
    val target = goal?.targetAmount ?: 1
    val progress = if (target > 0) (amount.toFloat() / target).coerceIn(0f, 1f) else 0f
    // 오늘 대상인 습관은 원색 면, 쉬거나 건너뛴 습관은 차분한 면
    val vivid = state != DayState.REST && state != DayState.SKIPPED
    val fill = if (vivid) p.fill else if (state == DayState.SKIPPED) c.stripeBg else c.surface
    val fg = if (vivid) p.onFill else c.text
    val shadow = if (c.dark) Color.Black else c.outline
    var menu by remember { mutableStateOf(false) }

    @Composable fun RowScope.info() {
        Box(Modifier.size(80.dp).background(Color.White, CircleShape).border(2.dp, Ink, CircleShape), contentAlignment = Alignment.Center) {
            if (h.iconKey != null) HabitArtIcon(h.iconKey, Modifier.size(54.dp))
            else Text(h.name.take(1), style = HaruType.display, color = Ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(h.name, style = HaruType.title, color = fg, maxLines = 2)
            if (vivid) {
                val week = if (goal?.mode == GoalMode.WEEKLY_COUNT) " · 이번 주 ${h.weekAchievedDays(today)}/${h.weekTarget(today)}일" else ""
                val main = if (!state.isDone) h.amountText(amount, target) else if (h.measureType == MeasureType.CHECK) "달성" else h.amountText(amount, target) + " · 달성"
                Text(main + week, style = HaruType.headline, color = fg)
                ThickBar(progress, if (p.onFill == Color.White) Ink else p.onFill)
            } else {
                Text(
                    if (state == DayState.SKIPPED) "오늘은 쉬어요" else h.goalLabel() + " · 오늘은 대상이 아니에요",
                    style = HaruType.bodyS, color = c.textSub,
                )
            }
        }
    }
    @Composable fun RowScope.recordActions() {
            if (state != DayState.REST) {
                RecordButton(h, state, p, actions, onTimer, onInput)
                Box {
                    Box(
                        Modifier.size(48.dp).clickable(onClickLabel = "더보기") { menu = true },
                        contentAlignment = Alignment.Center,
                    ) { Text("⋮", style = HaruType.number.copy(fontSize = 22.sp), color = fg) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        val canSkip = amount == 0L
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (state == DayState.SKIPPED) "건너뛰기 취소"
                                    else if (canSkip) "오늘 건너뛰기" else "기록이 있어 건너뛸 수 없어요",
                                    style = HaruType.body,
                                )
                            },
                            enabled = state == DayState.SKIPPED || canSkip,
                            onClick = { menu = false; actions.setSkipped(h.id, state != DayState.SKIPPED) },
                        )
                        if (h.measureType == MeasureType.DURATION) {
                            DropdownMenuItem(
                                text = { Text("시간 직접 입력", style = HaruType.body) },
                                onClick = { menu = false; onInput() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("기록 초기화", style = HaruType.body) },
                            enabled = amount > 0,
                            onClick = { menu = false; actions.setTotal(h.id, 0) },
                        )
                    }
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
    }
    val largeText = LocalDensity.current.fontScale >= 1.5f
    PopCard(Modifier.fillMaxWidth(), fill = fill, shadow = shadow, onClick = onOpen) {
        Column(Modifier.padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                info()
                if (!largeText) recordActions()
            }
            if (largeText && state != DayState.REST) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                recordActions()
            }
        }
    }
}

@Composable
private fun RecordButton(h: Habit, state: DayState, p: HabitPalette, actions: HabitActions, onTimer: () -> Unit, onInput: () -> Unit) {
    val c = LocalHaru.current
    val done = state.isDone
    when (h.measureType) {
        MeasureType.CHECK -> Box(
            Modifier
                .size(48.dp)
                .background(if (done) Sun else Color.White, CircleShape)
                .border(2.dp, Ink, CircleShape)
                .clickable(onClickLabel = if (done) "${h.name} 취소" else "${h.name} 완료") {
                    actions.setTotal(h.id, if (done) 0 else 1)
                },
            contentAlignment = Alignment.Center,
        ) { Text(if (done) "✓" else "", style = HaruType.title, color = Ink) }

        MeasureType.QUANTITY -> PillButton(
            "+1", Color.White, Ink,
            onLongClick = onInput,
            onClick = { actions.addAmount(h.id, 100) },
        )

        MeasureType.DURATION -> PillButton("▶ 시작", Color.White, Ink, onLongClick = onInput, onClick = onTimer)
    }
}

@Composable
private fun ProgressBar(progress: Float, p: HabitPalette) {
    val c = LocalHaru.current
    val shape = RoundedCornerShape(6.dp)
    Box(Modifier.fillMaxWidth().height(6.dp).background(c.stripeBg, shape)) {
        if (progress > 0f) Box(Modifier.fillMaxWidth(progress).height(6.dp).background(p.fill, shape))
    }
}

@Composable
private fun AmountDialog(h: Habit, today: LocalDate, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    val c = LocalHaru.current
    val current = h.logOf(today)?.amount ?: 0
    val initial = when (h.measureType) {
        MeasureType.QUANTITY -> if (current == 0L) "" else formatQuantity(current)
        else -> if (current == 0L) "" else (current / 60).toString()
    }
    var text by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val unit = if (h.measureType == MeasureType.DURATION) "분" else h.unit.orEmpty()

    Dialog(onDismissRequest = onDismiss) {
        PopCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(h.name, style = HaruType.headline, color = c.text)
                Text(
                    if (h.measureType == MeasureType.DURATION) "오늘 기록한 시간을 분 단위로 입력해요"
                    else "오늘 기록한 양을 입력해요",
                    style = HaruType.bodyS, color = c.textSub,
                )
                HaruTextField(text, { text = it; error = null }, "0 $unit", Modifier.fillMaxWidth(), numeric = true)
                error?.let { Text(it, style = HaruType.bodyS, color = c.errorText) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PillButton("취소", c.surface, c.text, Modifier.weight(1f), onClick = onDismiss)
                    PillButton("저장", HabitPalettes[1].fill, Color.White, Modifier.weight(1f)) {
                        val v = if (h.measureType == MeasureType.DURATION) parseMinutes(text) else parseQuantity(text)
                        if (v == null) error = "0 이상 소수 둘째 자리까지 입력해 주세요" else onSave(v)
                    }
                }
            }
        }
    }
}
