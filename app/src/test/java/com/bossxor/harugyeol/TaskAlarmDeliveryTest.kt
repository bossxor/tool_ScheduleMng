package com.bossxor.harugyeol

import com.bossxor.harugyeol.reminders.*
import com.bossxor.harugyeol.task.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TaskAlarmDeliveryTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val due = LocalDate.of(2027, 4, 11)
    private val task = Task("task", "할 일", dueDate = due,
        recurrence = RepeatRule(RepeatUnit.DAY, 1, due),
        createdAt = 1, updatedAt = 1, reminders = listOf(TaskReminder(10)))

    @Test fun editBetweenConsumptionAndDeliverySuppressesOldCurrentOccurrence() = runBlocking {
        var latest = AppData(tasks = listOf(task))
        val received = taskAlarmPlans(latest, 0, zone).single()
        val consumed = CompletableDeferred<Unit>()
        val allowDelivery = CompletableDeferred<Unit>()
        val delivery = launch {
            val expected = currentTaskAlarm(latest, received, zone)!!
            consumed.complete(Unit)
            allowDelivery.await()
            assertNull(taskForAlarmDelivery(latest, expected, zone))
        }
        consumed.await()
        latest = latest.copy(tasks = listOf(task.copy(dueDate = due.plusDays(1))))
        allowDelivery.complete(Unit)
        delivery.join()
    }

    @Test fun consumedSnoozeCanPostButRearmedOrRemovedReminderCannot() {
        val base = AppData(tasks = listOf(task))
        val canonical = taskAlarmPlans(base, 0, zone).single()
        val snoozedTime = canonical.at + 600_000
        val snoozed = task.copy(reminders = listOf(TaskReminder(10, snoozedTime)))
        val before = base.copy(tasks = listOf(snoozed))
        val received = matchesTaskAlarm(before, canonical.key, snoozedTime, snoozedTime, zone)!!
        val expected = currentTaskAlarm(base, received, zone)!!
        assertEquals(canonical, expected)
        assertNotNull(taskForAlarmDelivery(base, expected, zone))
        for (replacement in listOf(
            snoozed, task.copy(reminders = listOf(TaskReminder(10, canonical.at))),
            task.copy(reminders = emptyList()), task.copy(completedAt = 3), task.copy(deletedAt = 3),
        )) {
            assertNull(taskForAlarmDelivery(base.copy(tasks = listOf(replacement)), expected, zone))
        }
        assertNull(taskForAlarmDelivery(base.copy(settings = Settings(allDayReminderTime = "10:00")), expected, zone))
        val renamed = base.copy(tasks = listOf(task.copy(title = "새 제목")))
        assertEquals("새 제목", taskForAlarmDelivery(renamed, expected, zone)?.title)
    }

    @Test fun completedHistoricalOccurrenceIsNeverTheActiveAlarm() {
        val next = task.copy(dueDate = due.plusDays(1), occurrences = listOf(TaskOccurrence(due, null, 3)))
        val historicalPlan = taskAlarmPlans(AppData(tasks = listOf(task)), 0, zone).single()
        assertNull(currentTaskAlarm(AppData(tasks = listOf(next)), historicalPlan, zone))
    }
}
