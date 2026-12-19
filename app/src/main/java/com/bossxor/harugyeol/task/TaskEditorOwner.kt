package com.bossxor.harugyeol.task

import com.bossxor.harugyeol.AppStore
import com.bossxor.harugyeol.habit.HabitInputException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

internal data class TaskEditorDraft(
    val title: String,
    val note: String,
    val priority: Int,
    val due: LocalDate?,
    val time: String?,
    val unit: RepeatUnit?,
    val interval: String,
    val weekdays: List<Int>,
    val until: LocalDate?,
    val reminders: List<Int>,
    val listId: String,
    val tagIds: List<String>,
    val checklist: List<ChecklistItem>,
    val checklistText: String = "",
)

internal sealed interface TaskEditorSave {
    data class Editing(val error: String? = null) : TaskEditorSave
    data object Saving : TaskEditorSave
    data class Completed(val hasReminders: Boolean) : TaskEditorSave
}

internal class TaskEditorSession(
    val requestId: String,
    val initial: Task?,
    val date: LocalDate?,
    today: LocalDate,
) {
    private val raw = MutableStateFlow(
        TaskEditorDraft(
            title = initial?.title.orEmpty(),
            note = initial?.note.orEmpty(),
            priority = initial?.priority ?: 0,
            due = initial?.dueDate ?: date,
            time = initial?.dueTime,
            unit = initial?.recurrence?.unit,
            interval = (initial?.recurrence?.interval ?: 1).toString(),
            weekdays = initial?.recurrence?.weekdays
                ?: listOf((initial?.dueDate ?: date ?: today).dayOfWeek.value),
            until = initial?.recurrence?.untilDate,
            reminders = initial?.reminders?.map { it.minutesBefore }.orEmpty(),
            listId = initial?.listId ?: INBOX_ID,
            tagIds = initial?.tagIds.orEmpty(),
            checklist = initial?.checklist.orEmpty(),
        ),
    )
    val draft = raw.asStateFlow()
    private val status = MutableStateFlow<TaskEditorSave>(TaskEditorSave.Editing())
    val save = status.asStateFlow()

    fun edit(change: TaskEditorDraft.() -> TaskEditorDraft) {
        if (status.value is TaskEditorSave.Editing) raw.value = raw.value.change()
    }

    /** Read the owner's latest input, not the last frame Compose collected. */
    fun snapshotForSave(): TaskDraft = raw.value.run {
        val anchor = if (due == initial?.dueDate) initial?.recurrence?.anchorDate ?: due else due
        val rule = unit?.let {
            RepeatRule(it, interval.toIntOrNull() ?: throw HabitInputException("반복 간격은 정수로 입력해 주세요"),
                anchor ?: throw HabitInputException("반복 시작 날짜를 골라 주세요"),
                if (it == RepeatUnit.WEEK) weekdays else null, until)
        }
        rule?.validate()
        val scheduled = if (rule != null && due != null)
            rule.nextOnOrAfter(due) ?: throw HabitInputException("종료일 안에 반복 날짜가 없어요") else due
        TaskDraft(title, note, priority, scheduled, time, rule, reminders.map { TaskReminder(it) },
            listId, tagIds, checklist)
    }

    fun validationError(message: String?) {
        if (status.value is TaskEditorSave.Editing) status.value = TaskEditorSave.Editing(message)
    }

    internal fun saving() { status.value = TaskEditorSave.Saving }
    internal fun complete(reminders: Boolean) { status.value = TaskEditorSave.Completed(reminders) }
    internal fun fail(message: String?) { status.value = TaskEditorSave.Editing(message) }
}

internal data class TaskEditorRequest(
    val taskId: String?,
    val requestId: String,
    val draft: TaskDraft,
    val now: Long,
)

internal sealed interface EditorRoute {
    data class OpenTask(val id: String) : EditorRoute
    data class RecordHabit(val id: String, val date: LocalDate) : EditorRoute
}

/** Main-thread editor state. Its scope belongs to the ViewModel, not the screen. */
internal class TaskEditorOwner(
    private val scope: CoroutineScope,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val active = MutableStateFlow<TaskEditorSession?>(null)
    val session = active.asStateFlow()

    private var launched = false
    private val pending = MutableStateFlow<EditorRoute?>(null)
    val pendingRoute = pending.asStateFlow()

    fun acceptRoute(route: EditorRoute?, initial: Boolean) {
        if (initial && launched) return
        launched = true
        if (route != null) pending.value = route
    }

    /** Failures return to Editing: only explicit close or acknowledged success releases the route. */
    fun takeRoute(): EditorRoute? {
        if (active.value != null) return null
        return pending.value.also { pending.value = null }
    }

    fun open(initial: Task?, date: LocalDate?, today: LocalDate): TaskEditorSession? {
        val current = active.value
        if (current != null && current.initial?.id == initial?.id && current.date == date) return current
        if (current != null) return null
        return TaskEditorSession(newId(), initial, date, today).also { active.value = it }
    }

    fun close(current: TaskEditorSession): Boolean {
        if (active.value !== current || current.save.value !is TaskEditorSave.Editing) return false
        active.value = null
        return true
    }

    fun submit(
        current: TaskEditorSession, draft: TaskDraft, now: Long,
        write: suspend (TaskEditorRequest) -> Unit,
    ): Boolean {
        if (active.value !== current || current.save.value !is TaskEditorSave.Editing) return false
        current.saving()
        val request = TaskEditorRequest(current.initial?.id, current.requestId, draft, now)
        scope.launch {
            try {
                write(request)
                current.complete(draft.reminders.isNotEmpty())
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                current.fail("저장하지 못했어요. 다시 시도해 주세요.")
            } catch (e: HabitInputException) {
                current.fail(e.message ?: "입력을 확인해 주세요")
            } catch (e: Exception) {
                current.fail(e.message ?: "저장하지 못했어요. 다시 시도해 주세요.")
            }
        }
        return true
    }

    fun consume(current: TaskEditorSession): TaskEditorSave.Completed? {
        if (active.value !== current) return null
        val completion = current.save.value as? TaskEditorSave.Completed ?: return null
        active.value = null
        return completion
    }
}

internal suspend fun AppStore.commitEditorTask(request: TaskEditorRequest) = update {
    it.saveTask(request.taskId, request.draft, request.now, request.requestId)
}
