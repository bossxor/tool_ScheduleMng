package com.bossxor.harugyeol.ui

import java.time.LocalDate
import java.time.YearMonth

/** Use the same preferred day after passing through a shorter month. */
internal fun calendarDateInMonth(month: YearMonth, preferredDay: Int): LocalDate =
    month.atDay(preferredDay.coerceIn(1, month.lengthOfMonth()))
