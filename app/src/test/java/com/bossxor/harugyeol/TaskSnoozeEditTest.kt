package com.bossxor.harugyeol

import com.bossxor.harugyeol.backup.Backup
import com.bossxor.harugyeol.reminders.matchesTaskAlarm
import com.bossxor.harugyeol.reminders.taskAlarmPlans
import com.bossxor.harugyeol.task.Task
import com.bossxor.harugyeol.task.TaskDraft
import com.bossxor.harugyeol.task.TaskReminder
import com.bossxor.harugyeol.task.saveTask
import com.bossxor.harugyeol.task.snoozeTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class TaskSnoozeEditTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val date = LocalDate.of(2027, 3, 14)
    private val original = Task(
        "synthetic", "원래 할 일", dueDate = date, dueTime = "09:00",
        createdAt = 1, updatedAt = 1, reminders = listOf(TaskReminder(0), TaskReminder(20)),
    )
    private val before = AppData(tasks = listOf(original))
    private val draft = TaskDraft(
        "제목만 바꿈", "", 0, date, "09:00", reminders = listOf(TaskReminder(0), TaskReminder(20)),
    )

    private fun at(value: String) = LocalDateTime.parse(value).atZone(zone).toInstant().toEpochMilli()

    @Test fun `editing a title keeps the current pending snoozed alarm after reload`() {
        val now = at("2027-03-14T09:00:30")
        val snoozed = before.snoozeTask(original.id, date, 0, now)
        val expected = taskAlarmPlans(snoozed, now, zone).single()
        assertEquals(now + 600_000, expected.at)

        val saved = snoozed.saveTask(original.id, draft, now + 1000)
        val reloaded = Backup.decode(Backup.encode(saved))
        assertEquals("제목만 바꿈", reloaded.tasks.single().title)
        assertEquals(listOf(expected), taskAlarmPlans(reloaded, now + 1000, zone))
        assertNotNull(matchesTaskAlarm(reloaded, expected.key, expected.at, expected.at, zone))
    }

    @Test fun `moving date or time discards the old snooze and schedules the new time`() {
        val now = at("2027-03-14T09:00:30")
        val snoozed = before.snoozeTask(original.id, date, 0, now)
        val oldAlarm = taskAlarmPlans(snoozed, now, zone).single()

        for (changed in listOf(draft.copy(dueDate = date.plusDays(1)), draft.copy(dueTime = "11:00"))) {
            val saved = snoozed.saveTask(original.id, changed, now + 1000)
            assertNull(saved.tasks.single().reminders.first().snoozedUntil)
            val newPlan = taskAlarmPlans(saved, now + 1000, zone).first { it.minutesBefore == 0 }
            val expected = changed.dueDate!!.atTime(java.time.LocalTime.parse(changed.dueTime)).atZone(zone)
            assertEquals(expected.toInstant().toEpochMilli(), newPlan.at)
            assertNull(matchesTaskAlarm(saved, oldAlarm.key, oldAlarm.at, oldAlarm.at, zone))
        }
    }

    @Test fun `removing a reminder never transfers its snooze to a different offset`() {
        val now = at("2027-03-14T09:00:30")
        val snoozed = before.snoozeTask(original.id, date, 0, now)
        val saved = snoozed.saveTask(original.id, draft.copy(reminders = listOf(TaskReminder(20))), now + 1000)
        assertNull(saved.tasks.single().reminders.single().snoozedUntil)
        assertTrue(taskAlarmPlans(saved, now + 1000, zone).isEmpty())
    }
}
