package com.bossxor.harugyeol.verification

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.WindowInsets
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.AppStore
import com.bossxor.harugyeol.HarugyeolApp
import com.bossxor.harugyeol.MainActivity
import com.bossxor.harugyeol.task.Task
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** An isolated real-activity probe: only a synthetic task, with a delayed storage failure. */
class TaskSaveBackInstrumentation : Instrumentation() {
    private var expected = ""

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        expected = arguments?.getString("expected").orEmpty()
        start()
    }

    override fun onStart() {
        val result = Bundle()
        val release = CountDownLatch(1)
        var activity: MainActivity? = null
        var gate: Thread? = null
        var createdObstruction: File? = null
        try {
            check(targetContext.packageName == "com.bossxor.harugyeol.savebackverification")
            check(expected == "baseline" || expected == "candidate")
            val app = targetContext.applicationContext as HarugyeolApp
            val original = Task("save-back-fixture", "synthetic original", createdAt = 1, updatedAt = 1)
            val draft = "synthetic draft after Back"
            val storage = File(app.filesDir, "data.json")
            runBlocking { app.store.update { AppData(tasks = listOf(original)) } }
            activity = startActivitySync(
                Intent(targetContext, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("taskId", original.id),
            ) as MainActivity
            val main = activity
            val display = main.resources.configuration
            check(display.screenWidthDp in 300..330 && display.screenHeightDp <= 600) {
                "Expected short portrait fixture, got ${display.screenWidthDp}x${display.screenHeightDp}dp"
            }
            waitUntil("real task editor") { text("할 일 편집") != null }
            val title = node { it.isEditable && it.text?.toString() == original.title }
                ?: error("Synthetic task title field missing")
            check(title.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, draft)
            }))
            waitUntil("typed draft") { node { it.isEditable && it.text?.toString() == draft } != null }

            var keyboardOpen = true
            runOnMainSync {
                main.window.insetsController?.hide(WindowInsets.Type.ime())
            }
            waitUntil("device Back not consumed by IME") {
                runOnMainSync {
                    keyboardOpen = main.window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
                }
                !keyboardOpen
            }

            val entered = CountDownLatch(1)
            gate = thread(name = "verification-store-gate", isDaemon = true) {
                runBlocking {
                    app.store.withCurrentData {
                        entered.countDown()
                        check(release.await(45, TimeUnit.SECONDS)) { "fixture gate timeout" }
                    }
                }
            }
            check(entered.await(5, TimeUnit.SECONDS)) { "fixture could not hold store mutex" }
            val originalBytes = storage.readBytes()
            val obstruction = File(app.filesDir, "data.json.tmp")
            check(obstruction.mkdir()) { "fixture temporary path already occupied" }
            createdObstruction = obstruction

            clickText("저장")
            waitUntil("save suspended on real store lock") { text("저장 중…") != null }
            val toolbar = text("←") ?: error("Task editor toolbar missing")
            if (expected == "candidate") {
                check(!toolbar.isEnabled || !toolbar.isClickable) { "Toolbar still advertises Back while saving" }
            }
            val rect = android.graphics.Rect().also(toolbar::getBoundsInScreen)
            shell("input tap ${rect.centerX()} ${rect.centerY()}")
            waitForIdleSync()
            check(text("할 일 편집") != null) { "Toolbar Back left the pending editor" }

            shell("input keyevent KEYCODE_BACK")
            waitForIdleSync()
            if (expected == "baseline") {
                waitUntil("baseline leaves real editor via system Back") { text("할 일 편집") == null }
                release.countDown()
                gate.join(5000)
                check(!gate.isAlive) { "fixture gate did not release" }
                check(storage.readBytes().contentEquals(originalBytes))
                result.putString("status", "BASELINE_BACK_DISCARDS_EDITOR_DURING_WRITE")
            } else {
                Thread.sleep(600)
                check(text("할 일 편집") != null && text("저장 중…") != null) {
                    "System Back left a pending save"
                }
                check(node { it.isEditable && it.text?.toString() == draft } != null) { "Draft changed while waiting" }
                release.countDown()
                gate.join(5000)
                check(!gate.isAlive) { "fixture gate did not release" }
                waitUntil("Save re-enabled after real disk failure") { text("저장") != null }
                val draftField = node { it.isEditable && it.text?.toString() == draft }
                    ?: error("Disk failure lost draft")
                val errorText = "저장하지 못했어요. 다시 시도해 주세요."
                waitUntil("concise disk failure visible without scrolling") { text(errorText) != null }
                val error = requireNotNull(text(errorText))
                val save = requireNotNull(text("저장"))
                fun bounds(n: AccessibilityNodeInfo) = android.graphics.Rect().also(n::getBoundsInScreen)
                check(bounds(error).top >= bounds(save).bottom &&
                    bounds(error).bottom <= bounds(draftField).top) {
                    "Save failure must be in the initial viewport between toolbar and draft"
                }
                check(generateSequence(error) { it.parent }.any {
                    it.liveRegion == View.ACCESSIBILITY_LIVE_REGION_POLITE
                }) { "Save failure is not exposed as a polite accessibility live region" }
                check(storage.readBytes().contentEquals(originalBytes))
                check(AppStore.open(storage).state.value.tasks.single().title == original.title)
                check(obstruction.delete()) { "fixture could not unblock temporary filename" }
                createdObstruction = null
                clickText("저장")
                waitUntil("retry commits and returns to tasks") {
                    text("할 일 편집") == null && app.store.state.value.tasks.singleOrNull()?.title == draft
                }
                val saved = AppStore.open(storage).state.value.tasks.single()
                check(saved.id == original.id && saved.title == draft)
                result.putString("status", "TASK_BACK_BLOCKED_DRAFT_RETAINED_AND_RETRY_SAVED")
                result.putString("viewport", "${display.screenWidthDp}x${display.screenHeightDp}dp; short live error between Save and draft")
            }
        } catch (failure: Throwable) {
            result.putString("status", "FAILED: ${failure.javaClass.simpleName}: ${failure.message}")
        } finally {
            release.countDown()
            gate?.join(5000)
            createdObstruction?.delete()
            activity?.let { current -> runOnMainSync { current.finish() } }
        }
        val status = result.getString("status").orEmpty()
        finish(if (status.startsWith("FAILED")) Activity.RESULT_CANCELED else Activity.RESULT_OK, result)
    }

    private fun node(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val root = uiAutomation.rootInActiveWindow ?: return null
        val nodes = ArrayDeque<AccessibilityNodeInfo>()
        nodes.add(root)
        while (nodes.isNotEmpty()) {
            val current = nodes.removeFirst()
            if (predicate(current)) return current
            for (child in 0 until current.childCount) current.getChild(child)?.let(nodes::add)
        }
        return null
    }

    private fun text(value: String) = node { it.text?.toString() == value }

    private fun clickText(value: String) {
        waitUntil("button $value exists") { text(value) != null }
        var target = text(value)
        while (target != null && !target.isClickable) target = target.parent
        val action = requireNotNull(target) { "Button $value has no action" }
        check(action.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "Button $value did not activate" }
    }

    private fun waitUntil(description: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 8000
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Timed out: $description" }
            Thread.sleep(70)
        }
    }

    private fun shell(command: String) {
        ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }
}
