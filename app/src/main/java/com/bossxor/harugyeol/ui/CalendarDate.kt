package com.bossxor.harugyeol.ui

import java.time.LocalDate
import java.time.YearMonth

/** 짧은 달을 지나도 선호한 일자를 유지한다. 그 달에 없는 일은 말일로 맞춘다. */
internal fun calendarDateInMonth(month: YearMonth, preferredDay: Int): LocalDate =
    month.atDay(preferredDay.coerceIn(1, month.lengthOfMonth()))
