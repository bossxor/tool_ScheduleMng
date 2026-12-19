package com.bossxor.harugyeol

import com.bossxor.harugyeol.task.*
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarTaskCountsTest {
    private val selected = LocalDate.of(2027, 4, 11)
    private val previous = selected.minusDays(1)
    private val restored = Task(
        "recurring", "반복", dueDate = previous, createdAt = 1, updatedAt = 2,
        recurrence = RepeatRule(RepeatUnit.DAY, 1, previous),
        occurrences = listOf(TaskOccurrence(selected, "09:00", 2)),
    )

    @Test fun recordedCompletionOverridesForecastButNotOtherTask() {
        val another = Task("another", "두 번째", dueDate = selected, createdAt = 1, updatedAt = 1)
        val data = AppData(tasks = listOf(restored, another))
        assertEquals(listOf(selected), restored.scheduledDates(selected, selected))
        assertEquals(mapOf(previous to 1, selected to 2), data.calendarTaskCounts(previous, selected))
        val entries = data.tasksOn(selected)
        assertEquals(listOf("another", "recurring"), entries.map { it.id })
        assertNull(entries[0].completedAt)
        assertEquals(2L, entries[1].completedAt)
        assertEquals("09:00", entries[1].dueTime)
    }

    @Test fun completedSingleAndHistoricalEntriesAgreeWithCalendarCount() {
        val changed = restored.copy(recurrence = null, completedAt = 3)
        val deleted = restored.copy(id = "deleted", deletedAt = 4)
        val data = AppData(tasks = listOf(changed, deleted))
        assertEquals(mapOf(previous to 1, selected to 1), data.calendarTaskCounts(previous, selected))
        assertEquals(listOf(3L), data.tasksOn(previous).map { it.completedAt })
        assertEquals(listOf(2L), data.tasksOn(selected).map { it.completedAt })
    }
}
