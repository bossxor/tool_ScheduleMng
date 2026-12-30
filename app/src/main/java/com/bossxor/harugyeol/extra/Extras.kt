package com.bossxor.harugyeol.extra

import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.habit.Habit
import com.bossxor.harugyeol.habit.HabitInputException
import com.bossxor.harugyeol.habit.LocalDateSerializer
import com.bossxor.harugyeol.habit.counts
import com.bossxor.harugyeol.habit.dayState
import com.bossxor.harugyeol.habit.isAchieved
import com.bossxor.harugyeol.habit.isDone
import com.bossxor.harugyeol.habit.weekStart
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

// 날짜별 메모·기분, 루틴, 챌린지와 전체 리포트 계산. 기록(logs)은 건드리지 않는다.

@Serializable
data class DayNote(
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val mood: Int = 0, // 0 없음, 1~5
    val text: String = "",
)

@Serializable
data class Routine(val id: String, val name: String, val habitIds: List<String>)

@Serializable
data class Challenge(
    val habitId: String,
    @Serializable(LocalDateSerializer::class) val startDate: LocalDate,
    val days: Int,
)

private fun fail(msg: String): Nothing = throw HabitInputException(msg)

fun AppData.noteOn(date: LocalDate): DayNote? = dayNotes.firstOrNull { it.date == date }

fun AppData.setDayNote(date: LocalDate, mood: Int, text: String, today: LocalDate): AppData {
    if (date.isAfter(today)) fail("미래 날짜에는 남길 수 없어요")
    if (mood !in 0..5) fail("기분을 다시 골라 주세요")
    val t = text.trim()
    if (t.length > 500) fail("한 줄 메모는 500자까지예요")
    val rest = dayNotes.filter { it.date != date }
    return copy(dayNotes = if (mood == 0 && t.isEmpty()) rest else (rest + DayNote(date, mood, t)).sortedBy { it.date })
}

fun AppData.saveRoutine(id: String?, name: String, habitIds: List<String>): AppData {
    val n = name.trim()
    if (n.length !in 1..50) fail("루틴 이름을 1~50자로 입력해 주세요")
    val ids = habitIds.distinct().filter { hid -> habits.any { it.id == hid } }
    if (ids.isEmpty()) fail("습관을 하나 이상 골라 주세요")
    if (id == null) return copy(routines = routines + Routine(UUID.randomUUID().toString(), n, ids))
    if (routines.none { it.id == id }) fail("루틴을 찾을 수 없어요")
    return copy(routines = routines.map { if (it.id == id) Routine(id, n, ids) else it })
}

fun AppData.deleteRoutine(id: String): AppData = copy(routines = routines.filter { it.id != id })

fun AppData.startChallenge(habitId: String, days: Int, today: LocalDate): AppData {
    if (habits.none { it.id == habitId }) fail("습관을 찾을 수 없어요")
    if (days !in 1..365) fail("기간은 1~365일이에요")
    return copy(challenges = challenges.filter { it.habitId != habitId } + Challenge(habitId, today, days))
}

fun AppData.endChallenge(habitId: String): AppData = copy(challenges = challenges.filter { it.habitId != habitId })

/** 시작일부터 오늘까지 목표를 달성한 날 수(연속이 아니어도 센다) */
fun Habit.challengeProgress(c: Challenge, today: LocalDate): Int =
    logs.count { !it.date.isBefore(c.startDate) && !it.date.isAfter(today) && isAchieved(it.date) }.coerceAtMost(c.days)

/** 습관이 삭제되면 루틴·챌린지의 참조도 함께 지운다 */
fun AppData.withoutHabitRefs(habitId: String): AppData = copy(
    routines = routines.map { r -> r.copy(habitIds = r.habitIds - habitId) }.filter { it.habitIds.isNotEmpty() },
    challenges = challenges.filter { it.habitId != habitId },
)

// ── 리포트 ──

data class DayScore(val date: LocalDate, val done: Int, val total: Int) {
    val ratio: Float get() = if (total == 0) 0f else done.toFloat() / total
}

fun AppData.dayScore(date: LocalDate): DayScore {
    val states = habits.map { it.dayState(date) }.filter { it.counts }
    return DayScore(date, states.count { it.isDone }, states.size)
}

fun AppData.dayScores(from: LocalDate, to: LocalDate): List<DayScore> =
    generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { dayScore(it) }.toList()

fun List<DayScore>.percent(): Int? {
    val total = sumOf { it.total }
    return if (total == 0) null else sumOf { it.done } * 100 / total
}

data class WeekCompare(val thisWeek: Int?, val lastWeek: Int?)

/** 이번 주(월~오늘)와 지난주의 같은 요일까지 비교 */
fun AppData.weekCompare(today: LocalDate): WeekCompare {
    val start = weekStart(today)
    return WeekCompare(
        dayScores(start, today).percent(),
        dayScores(start.minusWeeks(1), today.minusWeeks(1)).percent(),
    )
}

/** 최근 8주(어제까지)에서 달성률이 가장 높은 요일 */
fun AppData.bestWeekday(today: LocalDate): Pair<DayOfWeek, Int>? =
    dayScores(today.minusWeeks(8), today.minusDays(1)).groupBy { it.date.dayOfWeek }
        .mapNotNull { (day, list) -> list.percent()?.let { day to it } }
        .maxByOrNull { it.second }
        ?.takeIf { it.second > 0 }
