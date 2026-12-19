package com.bossxor.harugyeol.verification

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import com.bossxor.harugyeol.AppData
import com.bossxor.harugyeol.AppStore
import com.bossxor.harugyeol.HarugyeolApp
import com.bossxor.harugyeol.MainActivity
import com.bossxor.harugyeol.task.Task
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/** Observe only the isolated app: an idle form, or a save held before the disk write. */
class TaskDraftRecreationInstrumentation : Instrumentation() {
    private var scenario = ""

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        scenario = arguments?.getString("scenario").orEmpty()
        start()
    }

    override fun onStart() {
        val result = Bundle()
        val release = CountDownLatch(1)
        var gate: Thread? = null
        val observed = AtomicReference<MainActivity?>(null)
        val originalActivity = AtomicReference<MainActivity?>(null)
        val destroyedForConfig = AtomicBoolean(false)
        val app = targetContext.applicationContext as HarugyeolApp
        val lifecycle = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityResumed(activity: Activity) {
                if (activity is MainActivity) observed.set(activity)
            }
            override fun onActivityDestroyed(activity: Activity) {
                if (activity === originalActivity.get() && activity.isChangingConfigurations)
                    destroyedForConfig.set(true)
            }
        }
        try {
            check(targetContext.packageName == "com.bossxor.harugyeol.draftrotationverification")
            check(scenario in listOf("idle", "pending"))
            val original = Task("synthetic-rotation", "synthetic stored title", createdAt = 1, updatedAt = 1)
            val draft = "synthetic unsaved title"
            val storage = File(app.filesDir, "data.json")
            runBlocking { app.store.update { AppData(tasks = listOf(original)) } }
            val originalBytes = storage.readBytes()

            app.registerActivityLifecycleCallbacks(lifecycle)
            val started = startActivitySync(
                Intent(targetContext, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("taskId", original.id),
            ) as MainActivity
            originalActivity.set(started)
            check(started.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT)
            waitUntil("real task edit opened") { text("할 일 편집") != null }
            val oldTitle = node { it.isEditable && it.text?.toString() == original.title }
                ?: error("Original synthetic title field missing")
            check(oldTitle.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, draft)
            }))
            waitUntil("unsaved draft visible before rotation") {
                node { it.isEditable && it.text?.toString() == draft } != null
            }
            runOnMainSync { started.window.insetsController?.hide(WindowInsets.Type.ime()) }

            if (scenario == "pending") {
                val entered = CountDownLatch(1)
                gate = thread(name = "draft-recreation-store-gate", isDaemon = true) {
                    runBlocking {
                        app.store.withCurrentData {
                            entered.countDown()
                            check(release.await(35, TimeUnit.SECONDS)) { "fixture store gate timed out" }
                        }
                    }
                }
                check(entered.await(5, TimeUnit.SECONDS)) { "fixture could not hold store mutex" }
                clickText("저장")
                waitUntil("save waits on actual store lock before disk write") { text("저장 중…") != null }
                check(storage.readBytes().contentEquals(originalBytes)) { "disk changed before the held write" }
            }

            runOnMainSync { started.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            waitUntil("original activity destroyed for rotation, replacement resumed in landscape") {
                val newActivity = observed.get()
                destroyedForConfig.get() && newActivity != null && newActivity !== started &&
                    newActivity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            }
            waitForIdleSync()
            waitUntil("replacement window visible") {
                (text("할 일 편집") != null && node { it.isEditable } != null) ||
                    text("습관") != null || text("할 일") != null
            }

            Thread.sleep(400)
            waitForIdleSync()
            val after = when {
                node { it.isEditable && it.text?.toString() == draft } != null -> "DRAFT_RETAINED"
                node { it.isEditable && it.text?.toString() == original.title } != null -> "REOPENED_ORIGINAL_DRAFT_LOST"
                text("할 일 편집") == null -> "EDITOR_LEFT_DRAFT_NOT_VISIBLE"
                else -> "EDITOR_PRESENT_DRAFT_NOT_VISIBLE"
            }
            val savingAfter = text("저장 중…") != null
            result.putString("scenario", scenario)
            result.putString("recreation", "old destroyed for config; distinct landscape activity resumed")
            result.putString("draft", after)
            result.putString("saving_after_rotation", savingAfter.toString())

            release.countDown()
            gate?.join(5000)
            check(gate?.isAlive != true) { "fixture store gate did not release" }
            waitForIdleSync()
            // Synthetic lock proves this is the pre-write boundary only, not the
            // narrower case of a durable commit followed by loss of its UI acknowledgement.
            if (scenario == "pending")
                runBlocking { withTimeout(5000) { app.store.withCurrentData { Unit } } }
            val saved = AppStore.open(storage).state.value.tasks.single()
            check(saved.id == original.id) { "Fixture identity changed" }
            val disk = when {
                storage.readBytes().contentEquals(originalBytes) -> "ORIGINAL_BYTES_UNCHANGED"
                saved.title == draft -> "DRAFT_COMMITTED_AFTER_RELEASE"
                else -> "OTHER_STORE_CHANGE"
            }
            result.putString("disk", disk)
            result.putString("boundary", if (scenario == "pending") "ROTATED_BEFORE_DELAYED_WRITE_RELEASED" else "NO_SAVE_TAPPED")
            result.putString("status", "DRAFT_RECREATION_OBSERVED")
        } catch (failure: Throwable) {
            result.putString("status", "FIXTURE_FAILED: ${failure.javaClass.simpleName}: ${failure.message}")
        } finally {
            release.countDown()
            gate?.join(5000)
            app.unregisterActivityLifecycleCallbacks(lifecycle)
            (observed.get() ?: originalActivity.get())?.let { activity -> runOnMainSync { activity.finish() } }
        }
        finish(if (result.getString("status") == "DRAFT_RECREATION_OBSERVED") Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
    }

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

    private fun text(value: String) = node { it.text?.toString() == value }

    private fun clickText(value: String) {
        waitUntil("button $value exists") { text(value) != null }
        var target = text(value)
        while (target != null && !target.isClickable) target = target.parent
        check(requireNotNull(target).performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            "Button $value did not activate"
        }
    }

    private fun waitUntil(description: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 12000
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Timed out: $description" }
            Thread.sleep(70)
        }
    }
}
