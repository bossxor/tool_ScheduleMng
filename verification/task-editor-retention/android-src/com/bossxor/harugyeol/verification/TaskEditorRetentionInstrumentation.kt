package com.bossxor.harugyeol.verification

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import com.bossxor.harugyeol.habit.GoalMode
import com.bossxor.harugyeol.habit.Habit
import com.bossxor.harugyeol.habit.HabitGoal
import com.bossxor.harugyeol.habit.MeasureType
import java.time.LocalDate
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.ViewModelProvider
import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.AppStore
import com.bossxor.harugyeol.HarugyeolApp
import com.bossxor.harugyeol.MainActivity
import com.bossxor.harugyeol.TaskEditorViewModel
import com.bossxor.harugyeol.task.Task
import com.bossxor.harugyeol.task.TaskDraft
import com.bossxor.harugyeol.task.TaskEditorOwner
import com.bossxor.harugyeol.task.commitEditorTask
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/** Exercises real Android Activities in a debug-only package with no egress. */
class TaskEditorRetentionInstrumentation : Instrumentation() {
    private var scenario = ""
    private val resumed = AtomicReference<MainActivity?>(null)
    private val rotating = AtomicReference<MainActivity?>(null)
    private val configurationDestroyed = AtomicBoolean(false)
    private val releaseWrite = CountDownLatch(1)
    private val releaseAcknowledgement = CompletableDeferred<Unit>()

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        scenario = arguments?.getString("scenario").orEmpty()
        start()
    }

    override fun onStart() {
        val result = Bundle()
        var gate: Thread? = null
        val app = targetContext.applicationContext as HarugyeolApp
        val lifecycle = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, state: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}
            override fun onActivityResumed(activity: Activity) {
                if (activity is MainActivity) resumed.set(activity)
            }
            override fun onActivityDestroyed(activity: Activity) {
                if (activity === rotating.get() && activity.isChangingConfigurations) configurationDestroyed.set(true)
            }
        }
        try {
            check(targetContext.packageName == "com.bossxor.harugyeol.editorretentionverification")
            check(scenario in listOf("idle", "pending", "persisted", "new", "old-habit", "old-habit-control", "route-save", "route-fail-close", "route-fail-retry"))
            val isNew = scenario == "new"
            val original = Task("synthetic-rotation", "synthetic stored title", createdAt = 1, updatedAt = 1)
            val draftTitle = "synthetic entered title"
            val routed = scenario.startsWith("route-")
            val fromHabit = scenario == "old-habit" || scenario == "old-habit-control"
            val nextTask = Task("synthetic-next", "synthetic other task", createdAt = 1, updatedAt = 1)
            val today = LocalDate.now()
            val habit = Habit("synthetic-quantity", "synthetic quantity habit", measureType = MeasureType.QUANTITY,
                unit = "unit", startDate = today, createdAt = 1, updatedAt = 1,
                goals = listOf(HabitGoal(today, GoalMode.DAILY, targetAmount = 100)))
            val originalTasks = if (isNew) emptyList() else if (routed) listOf(original, nextTask) else listOf(original)
            val file = File(app.filesDir, "data.json")
            runBlocking { app.store.update { AppData(tasks = originalTasks, habits = if (routed || fromHabit) listOf(habit) else emptyList()) } }
            val before = file.readBytes()

            app.registerActivityLifecycleCallbacks(lifecycle)
            val start = Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (fromHabit) start.putExtra("habitId", habit.id).putExtra("date", today.toString())
            else if (!isNew && scenario != "idle") start.putExtra("taskId", original.id)
            val first = startActivitySync(start) as MainActivity
            check(first.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT)
            if (fromHabit) {
                waitUntil("quantity habit launch entered the real record form") {
                    text(habit.name) != null && text("${habit.unit} 총량") != null
                }
                click("←")
                waitUntil("quantity form dismissed; habits home and tabs are interactive") {
                    text("오늘 할 습관") != null && text("설정") != null && text("${habit.unit} 총량") == null
                }
                waitForIdleSync()
            }
            if (isNew || fromHabit || scenario == "idle") {
                click("할 일")
                waitUntil("task list ready before editing") { text("분류") != null && text("휴지통") != null && text("오늘 할 습관") == null }
                waitForIdleSync()
                if (scenario == "idle") {
                    click("받은함")
                    click(original.title)
                } else click("＋")
            }
            val formTitle = if (isNew || fromHabit) "할 일 추가" else "할 일 편집"
            waitUntil("real editor is visible") { text(formTitle) != null }
            fillTitle(if (isNew || fromHabit) "" else original.title, draftTitle)
            runOnMainSync { first.window.insetsController?.hide(WindowInsets.Type.ime()) }
            val editOwner = owner(first)
            val editor = requireNotNull(editOwner.session.value)
            val requestId = editor.requestId

            when (scenario) {
                "pending", "new", "route-save", "route-fail-close", "route-fail-retry" -> {
                    val held = CountDownLatch(1)
                    gate = thread(isDaemon = true, name = "retention-write-barrier") {
                        runBlocking {
                            app.store.withCurrentData {
                                held.countDown()
                                check(releaseWrite.await(100, TimeUnit.SECONDS))
                            }
                        }
                    }
                    check(held.await(5, TimeUnit.SECONDS)) { "Unable to hold actual store lock" }
                    click("저장")
                    waitUntil("busy before write") { text("저장 중…") != null }
                    check(file.readBytes().contentEquals(before))
                    if (routed) {
                        val date = today.toString()
                        val taskRoute = Intent(first, MainActivity::class.java).putExtra("taskId", nextTask.id)
                        val habitRoute = Intent(first, MainActivity::class.java).putExtra("habitId", habit.id).putExtra("date", date)
                        val newestIsTask = scenario == "route-save"
                        val routes = if (newestIsTask) listOf(habitRoute, taskRoute) else listOf(taskRoute, habitRoute)
                        for (route in routes) {
                            runOnMainSync { first.startActivity(route.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
                            waitUntil("genuine new intent reached same Activity") {
                                first.intent.getStringExtra("taskId") == route.getStringExtra("taskId") &&
                                  first.intent.getStringExtra("habitId") == route.getStringExtra("habitId")
                            }
                            waitForIdleSync()
                            check(resumed.get() === first && editOwner.session.value === editor)
                        }
                    }
                }
                "persisted" -> {
                    // Same retained owner and real store boundary as production; the fixture
                    // supplies a normal writer which holds its return after the durable write.
                    val calls = AtomicInteger()
                    val durable = CompletableDeferred<Unit>()
                    runOnMainSync {
                        check(editOwner.submit(editor, TaskDraft(draftTitle, "", 0, null), 12345L) { request ->
                            check(calls.incrementAndGet() == 1)
                            withContext(Dispatchers.IO) { app.store.commitEditorTask(request) }
                            durable.complete(Unit)
                            releaseAcknowledgement.await()
                        })
                    }
                    waitUntil("real disk commit before returning writer acknowledgement") { durable.isCompleted }
                    check(AppStore.open(file).state.value.tasks.single().let {
                        it.id == original.id && it.title == draftTitle && it.updatedAt == 12345L
                    })
                    waitUntil("editor still awaits acknowledgement") { text("저장 중…") != null }
                }
            }

            val second = rotate(first, landscape = true)
            check(owner(second) === editOwner)
            if (scenario == "old-habit-control") {
                // A RED means a real edit existed first and the specific stale quantity route replaced it.
                waitUntil("known baseline bug reopened the original habit record after rotation") {
                    editable(draftTitle) == null && editOwner.session.value == null &&
                        text(habit.name) != null && text("${habit.unit} 총량") != null
                }
                check(file.readBytes().contentEquals(before))
                result.putString("boundary", "CONTROL_DIRTY_TASK_REPLACED_BY_OLD_HABIT_ROUTE")
            } else {
                check(editOwner.session.value === editor && editor.requestId == requestId)
                waitUntil("retained draft visible in new landscape editor") { text(formTitle) != null && editable(draftTitle) != null }

                if (scenario == "idle" || fromHabit) {
                    check(file.readBytes().contentEquals(before))
                    check(text("저장") != null)
                    if (fromHabit) {
                        // The old launch extra remains on the Activity, but must not replace this dirty form.
                        rotate(second, landscape = false)
                        waitUntil("old habit not replayed across repeated recreation") { editable(draftTitle) != null && text(formTitle) != null }
                        check(editOwner.session.value === editor && text("${habit.unit} 총량") == null)
                    }
                    result.putString("boundary", if (fromHabit) "OLD_HABIT_LAUNCH_NOT_REPLAYED_OVER_DIRTY_FORM" else "IDLE_RAW_DRAFT_RETAINED_NO_WRITE")
                } else if (routed) {
                    check(text("저장 중…") != null)
                    val fail = scenario != "route-save"
                    val temp = File(file.parentFile, file.name + ".tmp")
                    if (fail) check(temp.mkdir()) { "Unable to create temporary fixture I/O failure" }
                    releaseWrite.countDown()
                    if (fail) {
                        waitUntil("real write error retained with the draft") {
                            text("저장하지 못했어요. 다시 시도해 주세요.") != null && editable(draftTitle) != null
                        }
                        check(file.readBytes().contentEquals(before) && editOwner.session.value === editor)
                        val third = rotate(second, landscape = false)
                        waitUntil("still in error state before explicit close or retry") {
                            text("저장하지 못했어요. 다시 시도해 주세요.") != null && editable(draftTitle) != null
                        }
                        check(owner(third) === editOwner)
                        check(temp.delete())
                        click(if (scenario == "route-fail-close") "←" else "저장")
                        waitUntil("latest habit route delivered only after deliberate resolution") {
                            text(habit.name) != null && text("${habit.unit} 총량") != null && editOwner.session.value == null
                        }
                        if (scenario == "route-fail-close") check(file.readBytes().contentEquals(before))
                        else check(AppStore.open(file).state.value.tasks.single { it.id == original.id }.title == draftTitle)
                        click("←")
                        rotate(third, landscape = true)
                        waitUntil("consumed habit notification not replayed after resolution") {
                            text("설정") != null && text("${habit.unit} 총량") == null && editOwner.session.value == null
                        }
                    } else {
                        waitUntil("latest queued task opened after successful write") {
                            editOwner.session.value?.initial?.id == nextTask.id && editable(nextTask.title) != null
                        }
                        val rows = AppStore.open(file).state.value.tasks
                        check(rows.size == 2 && rows.single { it.id == original.id }.title == draftTitle)
                        check(rows.single { it.id == nextTask.id } == nextTask)
                        click("←")
                        rotate(second, landscape = false)
                        waitUntil("consumed task notification not replayed") {
                            editOwner.session.value == null && text("설정") != null && text(formTitle) == null
                        }
                    }
                    result.putString("boundary", "LATEST_QUEUED_ROUTE_ONLY_AFTER_" + scenario.uppercase())
                } else {
                    check(text("저장 중…") != null)
                    click("저장 중…") // a second activation cannot start a second writer
                    if (scenario == "persisted") {
                        check(AppStore.open(file).state.value.tasks.single().updatedAt == 12345L)
                        releaseAcknowledgement.complete(Unit)
                    } else {
                        check(file.readBytes().contentEquals(before))
                        releaseWrite.countDown()
                    }
                    waitUntil("one confirmed completion is consumed by the new Activity") {
                        editOwner.session.value == null && text(formTitle) == null
                    }
                    val saved = AppStore.open(file).state.value.tasks.single()
                    check(saved.id == if (isNew) requestId else original.id)
                    check(saved.title == draftTitle && (scenario != "persisted" || saved.updatedAt == 12345L))
                    val savedBytes = file.readBytes()
                    if (isNew) {
                        // A separate, deliberate identical creation remains allowed.
                        click("＋")
                        waitUntil("new deliberate editor is visible") { text("할 일 추가") != null }
                        fillTitle("", draftTitle)
                        val secondRequestId = requireNotNull(editOwner.session.value).requestId
                        check(secondRequestId != requestId)
                        click("저장")
                        waitUntil("second deliberate task was saved") { editOwner.session.value == null }
                        val tasks = AppStore.open(file).state.value.tasks
                        check(tasks.map { it.id }.toSet() == setOf(requestId, secondRequestId))
                        check(tasks.size == 2 && tasks.all { it.title == draftTitle })
                        result.putString("boundary", "NEW_ONCE_THROUGH_ROTATION_IDENTICAL_SECOND_INTENT_ALLOWED")
                    } else {
                        val third = rotate(second, landscape = false)
                        waitUntil("old launch intent did not re-open the confirmed editor") {
                            editOwner.session.value == null && text("할 일 편집") == null &&
                                (text("설정") != null || text("습관") != null)
                        }
                        check(file.readBytes().contentEquals(savedBytes))
                        runOnMainSync {
                            third.startActivity(Intent(third, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("taskId", original.id))
                        }
                        waitUntil("fresh explicit task intent opens the editor") { text("할 일 편집") != null && editable(draftTitle) != null }
                        val explicit = requireNotNull(editOwner.session.value)
                        check(explicit.requestId != requestId)
                        click("←")
                        waitUntil("fresh explicit editor closed exactly once") { editOwner.session.value == null && text("할 일 편집") == null }
                        rotate(third, landscape = true)
                        Thread.sleep(350)
                        waitForIdleSync()
                        check(editOwner.session.value == null && text("할 일 편집") == null &&
                            file.readBytes().contentEquals(savedBytes))
                        result.putString("boundary", if (scenario == "persisted")
                            "DURABLE_BEFORE_ACK_RETAINED_AND_CONFIRMED_ONCE" else "BEFORE_WRITE_RETAINED_AND_CONFIRMED_ONCE")
                    }
                }
            }

            result.putString("scenario", scenario)
            result.putString("status", "TASK_EDITOR_RETENTION_PASSED")
        } catch (e: Throwable) {
            result.putString("status", "FAILED: ${e.javaClass.simpleName}: ${e.message}")
            result.putString("evidence", runCatching {
                val labels = mutableListOf<String>(); node { n ->
                    n.text?.toString()?.take(80)?.let { if (it.isNotBlank() && labels.size < 40) labels.add(it) }; false
                }
                "activePkg=${uiAutomation.rootInActiveWindow?.packageName}; labels=${labels.joinToString("|")}"
            }.getOrDefault("window unavailable"))
        } finally {
            releaseWrite.countDown()
            releaseAcknowledgement.complete(Unit)
            gate?.join(5000)
            app.unregisterActivityLifecycleCallbacks(lifecycle)
            resumed.get()?.let { activity -> runOnMainSync { activity.finish() } }
        }
        finish(if (result.getString("status") == "TASK_EDITOR_RETENTION_PASSED") Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
    }

    private fun owner(activity: MainActivity): TaskEditorOwner =
        ViewModelProvider(activity)[TaskEditorViewModel::class.java].editor

    private fun rotate(before: MainActivity, landscape: Boolean): MainActivity {
        rotating.set(before)
        configurationDestroyed.set(false)
        runOnMainSync { before.requestedOrientation = if (landscape)
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        val desired = if (landscape) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
        waitUntil("configuration recreation with a distinct resumed Activity") {
            val second = resumed.get()
            configurationDestroyed.get() && second != null && second !== before &&
                second.resources.configuration.orientation == desired
        }
        waitForIdleSync()
        return requireNotNull(resumed.get())
    }

    private fun fillTitle(previous: String, new: String) {
        val old = node { it.isEditable && it.text?.toString().orEmpty() == previous }
            ?: (if (previous.isEmpty()) node {
                it.isEditable && it.text?.toString() == "할 일 제목"
            } ?: node { it.isEditable } else null)
            ?: error("Title field not found")
        check(old.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, new)
        }))
        waitUntil("edited title shown") { editable(new) != null }
    }

    private fun editable(value: String) = node { it.isEditable && it.text?.toString() == value }
    private fun text(value: String) = node { it.text?.toString() == value }

    private fun node(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val nodes = ArrayDeque<AccessibilityNodeInfo>()
        nodes.add(uiAutomation.rootInActiveWindow ?: return null)
        while (nodes.isNotEmpty()) {
            val current = nodes.removeFirst()
            if (predicate(current)) return current
            for (child in 0 until current.childCount) current.getChild(child)?.let(nodes::add)
        }
        return null
    }

    private fun click(value: String) {
        // The accessibility tree may be replaced after a real navigation or rotation.
        // Retry only ACTION_CLICK=false (which did not enqueue an activation) on a fresh node.
        waitUntil("clickable, active button $value") {
            var current = text(value)
            while (current != null && !current.isClickable) current = current.parent
            current?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        }
    }

    private fun waitUntil(description: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 25000
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Timed out: $description" }
            Thread.sleep(70)
        }
    }
}
