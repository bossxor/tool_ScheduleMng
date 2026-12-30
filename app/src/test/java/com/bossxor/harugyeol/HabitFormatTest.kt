package com.bossxor.harugyeol

import com.bossxor.harugyeol.habit.MAX_AMOUNT
import com.bossxor.harugyeol.habit.formatQuantity
import com.bossxor.harugyeol.habit.parseMinutes
import com.bossxor.harugyeol.habit.parseQuantity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HabitFormatTest {
    @Test fun `수량은 소수 둘째 자리까지 받고 쉼표를 점으로 바꾼다`() {
        assertEquals(150L, parseQuantity("1.5"))
        assertEquals(150L, parseQuantity(" 1,5 "))
        assertEquals(100L, parseQuantity("1"))
        assertEquals(0L, parseQuantity("0"))
        assertEquals(1L, parseQuantity("0.01"))
        assertEquals(MAX_AMOUNT, parseQuantity((MAX_AMOUNT / 100).toString()))
    }

    @Test fun `수량 빈값·잘못된 형식·소수 셋째·음수·범위 초과는 거부한다`() {
        assertNull(parseQuantity(""))
        assertNull(parseQuantity("   "))
        assertNull(parseQuantity("abc"))
        assertNull(parseQuantity("1.234"))
        assertNull(parseQuantity("-1"))
        assertNull(parseQuantity("."))
        assertNull(parseQuantity((MAX_AMOUNT / 100).toString() + ".01"))
    }

    @Test fun `분은 초로 바꾸고 빈값·음수·비숫자는 거부한다`() {
        assertEquals(0L, parseMinutes("0"))
        assertEquals(60L, parseMinutes("1"))
        assertEquals(1800L, parseMinutes(" 30 "))
        assertNull(parseMinutes(""))
        assertNull(parseMinutes(" "))
        assertNull(parseMinutes("-1"))
        assertNull(parseMinutes("1.5"))
        assertNull(parseMinutes("분"))
        assertNull(parseMinutes((MAX_AMOUNT / 60 + 1).toString()))
    }

    @Test fun `표시용 수량은 불필요한 소수 0을 붙이지 않는다`() {
        assertEquals("1", formatQuantity(100))
        assertEquals("1.5", formatQuantity(150))
        assertEquals("0.01", formatQuantity(1))
        assertEquals("0", formatQuantity(0))
    }
}
