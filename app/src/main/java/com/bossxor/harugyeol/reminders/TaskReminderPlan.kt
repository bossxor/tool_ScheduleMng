package com.bossxor.harugyeol.reminders

import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.task.Task
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class TaskAlarmPlan(val key: String, val taskId: String, val date: LocalDate, val minutesBefore: Int, val at: Long)
fun taskAlarmKey(id: String, date: LocalDate, offset: Int) = "task:$id:$date:$offset"

/** 현재 회차만 예약한다. 시간대 변경은 현지 시각을 새 시간대로 다시 계산한다. */
fun taskAlarmPlans(data: AppData, now: Long, zone: ZoneId = ZoneId.systemDefault(), futureOnly: Boolean = true,
    scheduled: Map<String, Long> = emptyMap()): List<TaskAlarmPlan> =
    data.tasks.filter { it.deletedAt == null && it.completedAt == null }.flatMap { task ->
        val date = task.dueDate ?: return@flatMap emptyList()
        val due = date.atTime(LocalTime.parse(task.dueTime ?: data.settings.allDayReminderTime)).atZone(zone).toInstant().toEpochMilli()
        task.reminders.mapNotNull { reminder ->
            val at = reminder.snoozedUntil ?: (due - reminder.minutesBefore * 60_000L)
            val key = taskAlarmKey(task.id, date, reminder.minutesBefore)
            if (futureOnly && at <= now && scheduled[key] != at) null else TaskAlarmPlan(key, task.id, date, reminder.minutesBefore, at)
        }
    }

fun matchesTaskAlarm(data: AppData, key: String, at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): TaskAlarmPlan? =
    taskAlarmPlans(data, now, zone, futureOnly = false).firstOrNull { it.key == key && it.at == at && at <= now }

/** Look up just one current alarm slot. Recurrence forecasts and completed history are not scheduled. */
internal fun currentTaskAlarm(data: AppData, plan: TaskAlarmPlan, zone: ZoneId): TaskAlarmPlan? {
    val task = data.tasks.firstOrNull { it.id == plan.taskId && it.deletedAt == null && it.completedAt == null } ?: return null
    if (task.dueDate != plan.date || plan.key != taskAlarmKey(task.id, plan.date, plan.minutesBefore)) return null
    val reminder = task.reminders.firstOrNull { it.minutesBefore == plan.minutesBefore } ?: return null
    val due = plan.date.atTime(LocalTime.parse(task.dueTime ?: data.settings.allDayReminderTime)).atZone(zone).toInstant().toEpochMilli()
    return plan.copy(at = reminder.snoozedUntil ?: (due - reminder.minutesBefore * 60_000L))
}

internal fun taskForAlarmDelivery(data: AppData, expected: TaskAlarmPlan, zone: ZoneId): Task? =
    if (currentTaskAlarm(data, expected, zone) != expected) null else data.tasks.firstOrNull { task ->
        task.id == expected.taskId && task.reminders.any { it.minutesBefore == expected.minutesBefore && it.snoozedUntil == null }
    }

fun Task.notificationFingerprint(): String = "$dueDate|$dueTime|$title|$note|$completedAt|$deletedAt|$reminders"
