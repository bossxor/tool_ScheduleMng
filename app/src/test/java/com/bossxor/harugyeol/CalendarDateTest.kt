package com.bossxor.harugyeol

import com.bossxor.harugyeol.ui.calendarDateInMonth
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarDateTest {
    @Test fun preferred31ReturnsAfterApril() {
        val march = YearMonth.of(2027, 3)
        assertEquals(LocalDate.of(2027, 4, 30), calendarDateInMonth(march.plusMonths(1), 31))
        assertEquals(LocalDate.of(2027, 5, 31), calendarDateInMonth(march.plusMonths(2), 31))
        assertEquals(LocalDate.of(2027, 3, 31), calendarDateInMonth(march, 31))
    }

    @Test fun februaryClampsToLeapOrCommonMonthEnd() {
        assertEquals(LocalDate.of(2028, 2, 29), calendarDateInMonth(YearMonth.of(2028, 2), 31))
        assertEquals(LocalDate.of(2027, 2, 28), calendarDateInMonth(YearMonth.of(2027, 2), 31))
    }

    @Test fun selectingAnotherDayUsesThatDayAcrossMonths() {
        assertEquals(LocalDate.of(2027, 5, 12), calendarDateInMonth(YearMonth.of(2027, 5), 12))
    }
}
