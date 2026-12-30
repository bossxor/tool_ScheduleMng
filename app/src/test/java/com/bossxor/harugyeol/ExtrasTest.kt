package com.bossxor.harugyeol

import com.bossxor.harugyeol.backup.Backup
import com.bossxor.harugyeol.extra.*
import com.bossxor.harugyeol.habit.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class ExtrasTest {
    @get:Rule val tmp = TemporaryFolder()
    private val mon = LocalDate.of(2026, 12, 21) // 월요일
    private val today = mon.plusDays(2)

    private fun base(start: LocalDate = mon.minusDays(7)) =
        AppData().addHabit("운동", 0, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, start, today, 0)

    private fun AppData.done(vararg d: LocalDate) = d.fold(this) { a, x -> a.setTotal(a.habits.single().id, x, 1, today, 0) }

    @Test fun `버전 2 파일은 그대로 읽히고 저장 전에 원본을 남긴다`() = runBlocking {
        val v2 = """{"schemaVersion":2,"habits":[{"id":"h1","name":"물","measureType":"CHECK","startDate":"2026-12-01","createdAt":1,"updatedAt":1,"goals":[{"effectiveFrom":"2026-12-01","mode":"DAILY","targetAmount":1}],"logs":[{"date":"2026-12-02","amount":1}]}]}"""
        val file = File(tmp.root, "data.json").apply { writeText(v2) }
        val store = AppStore.open(file)
        assertEquals(1, store.state.value.habits.single().logs.size)
        assertTrue(store.state.value.dayNotes.isEmpty())
        store.update { it.setDayNote(today, 4, "좋았어", today) }
        assertEquals(v2, File(tmp.root, "migration-v2.json").readText())
        assertEquals("좋았어", AppStore.open(file).state.value.noteOn(today)!!.text)
    }

    @Test fun `메모와 루틴과 챌린지는 백업을 왕복해도 유지된다`() {
        var d = base()
        val id = d.habits.single().id
        d = d.setDayNote(today, 5, "", today).saveRoutine(null, "아침", listOf(id)).startChallenge(id, 21, today)
        assertEquals(d, Backup.decode(Backup.encode(d)))
    }

    @Test fun `빈 메모는 지워진다`() {
        val d = base().setDayNote(today, 3, "x", today).setDayNote(today, 0, "  ", today)
        assertTrue(d.dayNotes.isEmpty())
    }

    @Test fun `습관을 지우면 루틴과 챌린지 참조도 지워진다`() {
        var d = base()
        val id = d.habits.single().id
        d = d.saveRoutine(null, "아침", listOf(id)).startChallenge(id, 7, today).deleteHabit(id)
        assertTrue(d.routines.isEmpty())
        assertTrue(d.challenges.isEmpty())
        Backup.validate(d)
    }

    @Test fun `챌린지는 시작일 이후 달성한 날만 센다`() {
        var d = base().done(mon.minusDays(1))
        val id = d.habits.single().id
        d = d.startChallenge(id, 7, mon).done(mon, today)
        assertEquals(2, d.habits.single().challengeProgress(d.challenges.single(), today))
    }

    @Test fun `이번 주와 지난주 같은 요일까지를 비교한다`() {
        val d = base().done(mon.minusDays(7), mon, mon.plusDays(1), today)
        val w = d.weekCompare(today)
        assertEquals(100, w.thisWeek)
        assertEquals(33, w.lastWeek)
    }

    @Test fun `최고 요일은 최근 8주에서 달성률이 가장 높은 요일이다`() {
        // 집계 구간(오늘 제외 8주)의 수요일만 달성
        val from = today.minusWeeks(8)
        val wednesdays = generateSequence(from) { it.plusDays(1) }
            .takeWhile { it.isBefore(today) }
            .filter { it.dayOfWeek == java.time.DayOfWeek.WEDNESDAY }
            .toList()
        val d = base(start = from).done(*wednesdays.toTypedArray())
        val best = d.bestWeekday(today)
        assertEquals(java.time.DayOfWeek.WEDNESDAY, best!!.first)
        assertEquals(100, best.second)
    }

    @Test fun `챌린지 진행은 목표 일수를 넘지 않는다`() {
        var d = base(start = mon.minusDays(20))
        val id = d.habits.single().id
        val days = (0..9).map { mon.minusDays(9L - it) }.toTypedArray()
        d = d.startChallenge(id, 7, mon.minusDays(9)).done(*days)
        assertEquals(7, d.habits.single().challengeProgress(d.challenges.single(), today))
    }

    @Test fun `루틴 편집은 없는 습관 id를 버리고 순서를 유지한다`() {
        var d = base()
        val id = d.habits.single().id
        d = d.addHabit("물", 1, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, mon, today, 1)
        val water = d.habits.last().id
        d = d.saveRoutine(null, "아침", listOf(water, "gone", id, water))
        assertEquals(listOf(water, id), d.routines.single().habitIds)
    }
}
