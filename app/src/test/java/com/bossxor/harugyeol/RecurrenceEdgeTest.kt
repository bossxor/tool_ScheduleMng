package com.bossxor.harugyeol

import com.bossxor.harugyeol.habit.HabitInputException
import com.bossxor.harugyeol.task.RepeatRule
import com.bossxor.harugyeol.task.RepeatUnit
import com.bossxor.harugyeol.task.nextOnOrAfter
import com.bossxor.harugyeol.task.validate
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class RecurrenceEdgeTest {
    private val anchor = LocalDate.of(2026, 1, 31)

    private inline fun rejects(block: () -> Unit) {
        try {
            block()
            fail("거부되어야 한다")
        } catch (_: HabitInputException) {
        }
    }

    @Test fun `반복 간격·종료일·요일 검증`() {
        rejects { RepeatRule(RepeatUnit.DAY, 0, anchor).validate() }
        rejects { RepeatRule(RepeatUnit.DAY, 1000, anchor).validate() }
        rejects { RepeatRule(RepeatUnit.DAY, 1, anchor, untilDate = anchor.minusDays(1)).validate() }
        rejects { RepeatRule(RepeatUnit.WEEK, 1, anchor, weekdays = null).validate() }
        rejects { RepeatRule(RepeatUnit.WEEK, 1, anchor, weekdays = emptyList()).validate() }
        rejects { RepeatRule(RepeatUnit.WEEK, 1, anchor, weekdays = listOf(1, 1)).validate() }
        rejects { RepeatRule(RepeatUnit.WEEK, 1, anchor, weekdays = listOf(0)).validate() }
        rejects { RepeatRule(RepeatUnit.DAY, 1, anchor, weekdays = listOf(1)).validate() }
        RepeatRule(RepeatUnit.DAY, 1, anchor, untilDate = anchor).validate()
    }

    @Test fun `월 반복은 짧은 달에서 말일로 맞추고 원래 일을 복구한다`() {
        val rule = RepeatRule(RepeatUnit.MONTH, 1, anchor)
        assertEquals(LocalDate.of(2026, 2, 28), rule.nextOnOrAfter(LocalDate.of(2026, 2, 1)))
        assertEquals(LocalDate.of(2026, 3, 31), rule.nextOnOrAfter(LocalDate.of(2026, 3, 1)))
    }

    @Test fun `종료일 이후에는 다음 회차가 없다`() {
        val rule = RepeatRule(RepeatUnit.DAY, 1, anchor, untilDate = anchor.plusDays(1))
        assertEquals(anchor, rule.nextOnOrAfter(anchor))
        assertEquals(anchor.plusDays(1), rule.nextOnOrAfter(anchor.plusDays(1)))
        assertNull(rule.nextOnOrAfter(anchor.plusDays(2)))
    }

    @Test fun `윤년 2월 29일 연 반복은 평년에서 28일로 맞춘다`() {
        val leap = LocalDate.of(2024, 2, 29)
        val rule = RepeatRule(RepeatUnit.YEAR, 1, leap)
        assertEquals(LocalDate.of(2025, 2, 28), rule.nextOnOrAfter(LocalDate.of(2025, 2, 1)))
        assertEquals(LocalDate.of(2028, 2, 29), rule.nextOnOrAfter(LocalDate.of(2028, 2, 1)))
    }
}
