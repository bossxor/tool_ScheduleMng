package com.bossxor.harugyeol

import com.bossxor.harugyeol.ui.availableFilter
import com.bossxor.harugyeol.ui.isMutableTaskOccurrence
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TaskListSelectionTest {
    @Test fun removedFilterDoesNotClearOtherSelection() {
        assertNull(availableFilter("deleted", listOf("retained")))
        assertEquals("retained", availableFilter("retained", listOf("retained")))
        assertNull(availableFilter(null, listOf("retained")))
    }

    @Test fun oldHistoryAndForecastCannotMutateLiveTaskButOrdinaryRowsStayEditable() {
        val old = LocalDate.of(2026, 12, 19)
        val now = old.plusDays(1)
        assertFalse(isMutableTaskOccurrence(old, 10L, now, 20L, false, true))
        assertFalse(isMutableTaskOccurrence(old, 10L, old, 10L, false, true))
        assertFalse(isMutableTaskOccurrence(old, 10L, old, 20L, false, false))
        assertFalse(isMutableTaskOccurrence(now.plusDays(1), null, now, null, true, false))
        assertTrue(isMutableTaskOccurrence(now, null, now, null, true, false))
        assertTrue(isMutableTaskOccurrence(now, 20L, now, 20L, false, false))
        assertTrue(isMutableTaskOccurrence(null, null, null, null, false, false))
    }
}
