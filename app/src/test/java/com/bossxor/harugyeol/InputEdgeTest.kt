package com.bossxor.harugyeol

import com.bossxor.harugyeol.extra.saveRoutine
import com.bossxor.harugyeol.extra.setDayNote
import com.bossxor.harugyeol.extra.startChallenge
import com.bossxor.harugyeol.habit.GoalMode
import com.bossxor.harugyeol.habit.HabitInputException
import com.bossxor.harugyeol.habit.MeasureType
import com.bossxor.harugyeol.habit.addHabit
import com.bossxor.harugyeol.task.RepeatRule
import com.bossxor.harugyeol.task.RepeatUnit
import com.bossxor.harugyeol.task.TaskReminder
import com.bossxor.harugyeol.task.validateTaskSchedule
import com.bossxor.harugyeol.ui.calendarDateInMonth
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class InputEdgeTest {
    private val today = LocalDate.of(2026, 12, 30)

    private inline fun rejects(block: () -> Unit) {
        try {
            block()
            fail("거부되어야 한다")
        } catch (_: HabitInputException) {
        }
    }

    private fun habitData() =
        AppData().addHabit("물", 0, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, today, today, 0)

    @Test fun `습관 이름 빈값·미래 시작일·잘못된 색은 거부한다`() {
        rejects { AppData().addHabit("  ", 0, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, today, today, 0) }
        rejects { AppData().addHabit("", 0, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, today, today, 0) }
        rejects { AppData().addHabit("물", -1, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, today, today, 0) }
        rejects { AppData().addHabit("물", 0, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, today.plusDays(1), today, 0) }
        rejects { AppData().addHabit("물", 0, MeasureType.QUANTITY, "  ", GoalMode.DAILY, null, null, 100, today, today, 0) }
        rejects { AppData().addHabit("물", 0, MeasureType.QUANTITY, "잔", GoalMode.DAILY, null, null, 0, today, today, 0) }
    }

    @Test fun `하루 메모는 미래·잘못된 기분·너무 긴 글을 거부한다`() {
        val d = habitData()
        rejects { d.setDayNote(today.plusDays(1), 3, "ok", today) }
        rejects { d.setDayNote(today, 6, "ok", today) }
        rejects { d.setDayNote(today, -1, "ok", today) }
        rejects { d.setDayNote(today, 1, "가".repeat(501), today) }
    }

    @Test fun `루틴 빈 이름·습관 없음·없는 id는 거부한다`() {
        val d = habitData()
        val id = d.habits.single().id
        rejects { d.saveRoutine(null, "  ", listOf(id)) }
        rejects { d.saveRoutine(null, "아침", emptyList()) }
        rejects { d.saveRoutine(null, "아침", listOf("missing")) }
        rejects { d.saveRoutine("gone", "아침", listOf(id)) }
        val saved = d.saveRoutine(null, "아침", listOf(id))
        val rid = saved.routines.single().id
        assertEquals("저녁", saved.saveRoutine(rid, "저녁", listOf(id)).routines.single().name)
    }

    @Test fun `챌린지 기간 경계는 1과 365만 허용한다`() {
        val d = habitData()
        val id = d.habits.single().id
        rejects { d.startChallenge(id, 0, today) }
        rejects { d.startChallenge(id, 366, today) }
        rejects { d.startChallenge("missing", 7, today) }
        assertEquals(1, d.startChallenge(id, 1, today).challenges.single().days)
        assertEquals(365, d.startChallenge(id, 365, today).challenges.single().days)
    }

    @Test fun `할 일 일정은 날짜 없이 시각·반복·알림을 붙일 수 없다`() {
        rejects { validateTaskSchedule(null, "09:00", null, emptyList()) }
        rejects { validateTaskSchedule(null, null, RepeatRule(RepeatUnit.DAY, 1, today), emptyList()) }
        rejects { validateTaskSchedule(today, "24:00", null, emptyList()) }
        rejects { validateTaskSchedule(today, "9:00", null, emptyList()) }
        rejects { validateTaskSchedule(today, "09:00", null, listOf(TaskReminder(0), TaskReminder(0))) }
        validateTaskSchedule(today, "09:00", null, listOf(TaskReminder(0)))
        validateTaskSchedule(today, null, RepeatRule(RepeatUnit.DAY, 1, today), emptyList())
    }

    @Test fun `달력 선호 일 0과 과도한 값은 해당 월 범위로 맞춘다`() {
        val feb = YearMonth.of(2027, 2)
        assertEquals(LocalDate.of(2027, 2, 1), calendarDateInMonth(feb, 0))
        assertEquals(LocalDate.of(2027, 2, 28), calendarDateInMonth(feb, 99))
        assertEquals(LocalDate.of(2028, 2, 29), calendarDateInMonth(YearMonth.of(2028, 2), 31))
    }
}
