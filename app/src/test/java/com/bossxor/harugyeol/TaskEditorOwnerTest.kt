package com.bossxor.harugyeol

import com.bossxor.harugyeol.task.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate

class TaskEditorOwnerTest {
    @get:Rule val temporary = TemporaryFolder()
    private val today = LocalDate.of(2027, 4, 15)
    private val task = Task("existing", "stored", createdAt = 1, updatedAt = 1)
    private val existingDraft = TaskDraft("changed", "", 0, null)

    @Test fun `reconnecting the same editor keeps raw unsubmitted values`() = runBlocking {
        val owner = TaskEditorOwner(this)
        val session = owner.open(task, null, today)!!
        session.edit { copy(title = "draft", interval = "-", checklistText = "not yet added") }
        val reattached = owner.open(task.copy(title = "latest persisted title"), null, today)
        assertSame(session, reattached)
        assertEquals("draft", reattached!!.draft.value.title)
        assertEquals("-", reattached.draft.value.interval)
        assertEquals("not yet added", reattached.draft.value.checklistText)
        assertTrue(reattached.save.value is TaskEditorSave.Editing)
    }

    @Test fun `pre-write recreation does not restart save and post-commit reattachment consumes once`() = runBlocking {
        val file = temporary.newFile().also { it.delete() }
        val store = AppStore.open(file)
        store.update { it.copy(tasks = listOf(task)) }
        val owner = TaskEditorOwner(this)
        val session = owner.open(task, null, today)!!
        session.edit { copy(title = existingDraft.title) }
        val preWrite = CompletableDeferred<Unit>()
        val durable = CompletableDeferred<Unit>()
        val acknowledge = CompletableDeferred<Unit>()
        var calls = 0

        val save: suspend (TaskEditorRequest) -> Unit = { request ->
            calls++
            preWrite.await()
            store.commitEditorTask(request)
            durable.complete(Unit)
            acknowledge.await()
        }
        assertTrue(owner.submit(session, existingDraft, 2, save))
        yield()
        assertEquals(1, calls)
        assertEquals("stored", AppStore.open(file).state.value.tasks.single().title)
        assertSame(session, owner.open(task, null, today))
        assertFalse(owner.submit(session, existingDraft, 2, save))
        assertFalse(owner.close(session))
        assertNull(owner.consume(session))

        preWrite.complete(Unit)
        durable.await()
        assertEquals("changed", AppStore.open(file).state.value.tasks.single().title)
        assertEquals(2L, AppStore.open(file).state.value.tasks.single().updatedAt)
        assertSame(session, owner.open(store.state.value.tasks.single(), null, today))
        assertTrue(session.save.value is TaskEditorSave.Saving)
        assertFalse(owner.submit(session, existingDraft, 2, save))

        acknowledge.complete(Unit)
        yield()
        assertEquals(1, calls)
        assertNotNull(owner.consume(session))
        assertNull(owner.consume(session))
        assertNull(owner.session.value)
    }

    @Test fun `write failure keeps raw fields and a new task retry stays one stable durable id`() = runBlocking {
        val file = temporary.newFile().also { it.delete() }
        val store = AppStore.open(file)
        val identifiers = listOf("created-once", "created-again").iterator()
        val owner = TaskEditorOwner(this) { identifiers.next() }
        val session = owner.open(null, today, today)!!
        session.edit { copy(title = "new", checklistText = "raw item") }
        val draft = TaskDraft("new", "", 0, today)
        var accepted: TaskEditorRequest? = null

        assertTrue(owner.submit(session, draft, 1) { throw java.io.IOException("synthetic full disk") })
        yield()
        assertTrue(session.save.value is TaskEditorSave.Editing)
        assertEquals("저장하지 못했어요. 다시 시도해 주세요.", (session.save.value as TaskEditorSave.Editing).error)
        assertEquals("raw item", session.draft.value.checklistText)
        assertTrue(owner.submit(session, draft, 2) { request ->
            accepted = request
            store.commitEditorTask(request)
        })
        yield()
        val request = requireNotNull(accepted)
        assertEquals("created-once", AppStore.open(file).state.value.tasks.single().id)
        store.update { it.editTask("created-once", "independent later edit", "", 0, today, 3) }
        store.commitEditorTask(request)
        val reopened = AppStore.open(file).state.value.tasks.single()
        assertEquals("created-once", reopened.id)
        assertEquals("independent later edit", reopened.title)
        assertNotNull(owner.consume(session))
        assertNull(owner.consume(session))

        val deliberateSecond = owner.open(null, today, today)!!
        assertTrue(owner.submit(deliberateSecond, draft, 4, store::commitEditorTask))
        yield()
        assertEquals(setOf("created-once", "created-again"), AppStore.open(file).state.value.tasks.map { it.id }.toSet())
        assertEquals("new", AppStore.open(file).state.value.tasks.single { it.id == "created-again" }.title)
        assertNotNull(owner.consume(deliberateSecond))
    }
}
