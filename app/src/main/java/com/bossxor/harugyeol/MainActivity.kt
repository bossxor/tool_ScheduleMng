package com.bossxor.harugyeol

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.bossxor.harugyeol.extra.deleteRoutine
import com.bossxor.harugyeol.extra.endChallenge
import com.bossxor.harugyeol.extra.saveRoutine
import com.bossxor.harugyeol.extra.setDayNote
import com.bossxor.harugyeol.extra.startChallenge
import com.bossxor.harugyeol.ui.ChallengeCard
import com.bossxor.harugyeol.ui.MoodCard
import com.bossxor.harugyeol.ui.ReportScreen
import com.bossxor.harugyeol.ui.RoutineEditScreen
import com.bossxor.harugyeol.ui.RoutineRow
import com.bossxor.harugyeol.ui.RoutineRunScreen
import com.bossxor.harugyeol.backup.Backup
import com.bossxor.harugyeol.backup.BackupException
import com.bossxor.harugyeol.habit.saveHabitMetadata
import com.bossxor.harugyeol.habit.dayState
import com.bossxor.harugyeol.habit.counts
import com.bossxor.harugyeol.habit.isDone
import com.bossxor.harugyeol.habit.HabitInputException
import com.bossxor.harugyeol.habit.addAmount
import com.bossxor.harugyeol.habit.addHabit
import com.bossxor.harugyeol.habit.archiveHabit
import com.bossxor.harugyeol.habit.cancelPendingGoal
import com.bossxor.harugyeol.habit.deleteHabit
import com.bossxor.harugyeol.habit.discardTimer
import com.bossxor.harugyeol.habit.editHabit
import com.bossxor.harugyeol.habit.moveHabit
import com.bossxor.harugyeol.habit.pauseTimer
import com.bossxor.harugyeol.habit.recoverTimer
import com.bossxor.harugyeol.habit.resumeTimer
import com.bossxor.harugyeol.habit.saveTimer
import com.bossxor.harugyeol.habit.setSkipped
import com.bossxor.harugyeol.habit.setTotal
import com.bossxor.harugyeol.habit.startTimer
import com.bossxor.harugyeol.habit.unarchiveHabit
import com.bossxor.harugyeol.reminders.Notifier
import com.bossxor.harugyeol.reminders.ReminderScheduler
import com.bossxor.harugyeol.task.saveTaskList
import com.bossxor.harugyeol.task.deleteTaskList
import com.bossxor.harugyeol.task.saveTaskTag
import com.bossxor.harugyeol.task.deleteTaskTag
import com.bossxor.harugyeol.task.Task
import com.bossxor.harugyeol.task.EditorRoute
import com.bossxor.harugyeol.task.TaskEditorSave
import com.bossxor.harugyeol.task.commitEditorTask
import com.bossxor.harugyeol.task.undoTaskCompletion
import com.bossxor.harugyeol.task.addTask
import com.bossxor.harugyeol.task.deleteTask
import com.bossxor.harugyeol.task.editTask
import com.bossxor.harugyeol.task.emptyTrash
import com.bossxor.harugyeol.task.restoreTask
import com.bossxor.harugyeol.task.setTaskDone
import com.bossxor.harugyeol.task.trashTask
import com.bossxor.harugyeol.ui.OrganizationScreen
import com.bossxor.harugyeol.ui.AboutScreen
import com.bossxor.harugyeol.ui.StickerCollectionScreen
import com.bossxor.harugyeol.ui.HabitRecordScreen
import com.bossxor.harugyeol.ui.ResolveTimerButtons
import com.bossxor.harugyeol.ui.ArchiveScreen
import com.bossxor.harugyeol.ui.CalendarScreen
import com.bossxor.harugyeol.ui.DetailActions
import com.bossxor.harugyeol.ui.HabitActions
import com.bossxor.harugyeol.ui.HabitDetailScreen
import com.bossxor.harugyeol.ui.HabitFormScreen
import com.bossxor.harugyeol.ui.HabitPalettes
import com.bossxor.harugyeol.ui.HabitsScreen
import com.bossxor.harugyeol.ui.HaruTheme
import com.bossxor.harugyeol.ui.HaruType
import com.bossxor.harugyeol.ui.LocalHaru
import com.bossxor.harugyeol.ui.PillButton
import com.bossxor.harugyeol.ui.PopCard
import com.bossxor.harugyeol.ui.tintBg
import com.bossxor.harugyeol.ui.accent
import com.bossxor.harugyeol.ui.SettingsActions
import com.bossxor.harugyeol.ui.SettingsScreen
import com.bossxor.harugyeol.ui.TaskFormScreen
import com.bossxor.harugyeol.ui.TasksScreen
import com.bossxor.harugyeol.ui.TimerActions
import com.bossxor.harugyeol.ui.TimerScreen
import com.bossxor.harugyeol.ui.TrashScreen
import com.bossxor.harugyeol.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

sealed interface Screen {
    data object Habits : Screen
    data object Tasks : Screen
    data object Calendar : Screen
    data object Settings : Screen
    data object AddHabit : Screen
    data class Detail(val id: String, val date: LocalDate? = null) : Screen
    data class EditHabit(val id: String) : Screen
    data class Timer(val id: String) : Screen
    data object Archive : Screen
    data class TaskForm(val id: String?, val date: LocalDate?) : Screen
    data object Organization : Screen
    data object About : Screen
    data object Stickers : Screen
    data class RecordHabit(val id: String, val date: LocalDate) : Screen
    data object Trash : Screen
    data object Report : Screen
    data class RoutineEdit(val id: String?) : Screen
    data class RoutineRun(val id: String) : Screen
}

private val tabs = listOf("습관", "할 일", "캘린더", "리포트", "설정")

class MainActivity : ComponentActivity() {
    private val taskEditorModel: TaskEditorViewModel by viewModels()
    private val today = mutableStateOf(LocalDate.now())
    private val notificationsAllowed = mutableStateOf(true)
    private val pendingRestore = mutableStateOf<AppData?>(null)
    private val recoveryBusy = mutableStateOf(false)
    private var updateRunning = false
    private var waitingInstallPermission = false
    private val updateStatus = mutableStateOf("")
    private val banner = mutableStateOf("")
    private lateinit var store: AppStore
    private val dateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { refreshToday() }
    }

    private fun refreshToday(): LocalDate = LocalDate.now().also { today.value = it }

    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { notificationsAllowed.value = it }

    private val createBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) writeBackup(uri)
    }

    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readBackup(uri)
    }

    private fun refreshPermission() {
        notificationsAllowed.value =
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestNotifications() = notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)

    private fun bootCount() = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun writeBackup(uri: Uri) {
        lifecycleScope.launch {
            try {
                // 실행 중인 타이머는 현재 측정량의 일시정지 상태로 담는다
                val data = store.state.value.pauseTimer(SystemClock.elapsedRealtime(), bootCount())
                val text = Backup.encode(data)
                withContext(Dispatchers.IO) { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }
                toast("백업을 저장했어요")
            } catch (e: Exception) {
                toast("백업을 저장하지 못했어요")
            }
        }
    }

    private fun readBackup(uri: Uri) {
        lifecycleScope.launch {
            try {
                pendingRestore.value = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)!!.use { Backup.read(it) }
                }
            } catch (e: BackupException) {
                toast(e.message ?: "복원할 수 없어요")
            } catch (e: Exception) {
                toast("파일을 읽을 수 없어요")
            }
        }
    }

    /** 새 릴리스를 확인하고, 있으면 받아서 설치한다. 실패는 조용히 넘기되 직접 확인하면 이유를 보여준다. */
    private suspend fun installDirectFallback(apk: File) {
        val data = store.state.value.pauseTimer(SystemClock.elapsedRealtime(), bootCount())
        withContext(Dispatchers.IO) {
            store.createSnapshot()
            Updater.saveBackupToDownloads(this@MainActivity, "harugyeol-backup-before-update.json", Backup.encode(data))
            Updater.installDirectly(this@MainActivity, apk, "Harugyeol-update.apk")
        }
    }

    private fun checkForUpdate(manual: Boolean) {
        if (updateRunning || !::store.isInitialized) return
        updateRunning = true
        lifecycleScope.launch {
            try {
                if (manual) updateStatus.value = "확인하는 중이에요…"
                val release = withContext(Dispatchers.IO) { Updater.fetchLatest() }
                if (release == null || !Updater.isNewer(release.tag, BuildConfig.VERSION_NAME)) {
                    updateStatus.value = if (manual) if (release == null) "공개된 업데이트가 없어요" else "최신 버전이에요" else ""
                    return@launch
                }
                val apk = File(cacheDir, "update.apk")
                val reuse = withContext(Dispatchers.IO) { Updater.reusableApk(this@MainActivity, release, apk) }
                if (!reuse) {
                    banner.value = "새 버전 ${release.version}을 받는 중이에요"
                    withContext(Dispatchers.IO) {
                        Updater.download(release.apkUrl, apk, expectedSize = release.size) { p ->
                            lifecycleScope.launch { banner.value = "새 버전 ${release.version}을 받는 중이에요 ($p%)" }
                        }
                    }
                }
                withContext(Dispatchers.IO) { Updater.verify(this@MainActivity, apk, release.version); store.createSnapshot() }
                if (!Updater.canInstall(this@MainActivity)) {
                    banner.value = ""
                    updateStatus.value = "설치 허용 후 앱으로 돌아오면 이어서 설치해요"
                    waitingInstallPermission = true
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                    return@launch
                }
                banner.value = "새 버전 ${release.version}을 설치하는 중이에요"
                try { withContext(Dispatchers.IO) { Updater.install(this@MainActivity, apk) } }
                catch (_: Exception) { installDirectFallback(apk) }
            } catch (e: Exception) {
                banner.value = ""
                updateStatus.value = e.message ?: "업데이트를 확인하지 못했어요. 다음 실행에서 다시 시도해요"
            } finally { updateRunning = false }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = try {
            (application as HarugyeolApp).store
        } catch (e: StoreException) {
            setContent { HaruTheme {
                com.bossxor.harugyeol.ui.ErrorScreen(
                    e.message ?: "", onRestore = { openBackup.launch(arrayOf("application/json", "text/plain")) },
                    onSnapshot = { lifecycleScope.launch {
                        try { pendingRestore.value = withContext(Dispatchers.IO) { AppStore.readSnapshot(File(filesDir, "data.json")) } }
                        catch (error: Exception) { toast(error.message ?: "스냅샷을 읽을 수 없어요") }
                    } }, candidate = pendingRestore.value, busy = recoveryBusy.value,
                    onCancel = { pendingRestore.value = null },
                    onConfirm = { val candidate = pendingRestore.value; if (candidate != null && !recoveryBusy.value) lifecycleScope.launch {
                        recoveryBusy.value = true
                        try {
                            withContext(Dispatchers.IO) { AppStore.recover(File(filesDir, "data.json"), candidate) }
                            (application as HarugyeolApp).observeStore()
                            pendingRestore.value = null
                            recreate()
                        } catch (error: Exception) { toast(error.message ?: "복구하지 못했어요. 원본은 유지돼요") }
                        finally { recoveryBusy.value = false }
                    } },
                )
            } }
            return
        }
        taskEditorModel.editor.acceptRoute(intent.editorRoute(), initial = true)
        refreshPermission()
        if (savedInstanceState == null) checkForUpdate(manual = false)

        setContent {
            val data by store.state.collectAsState()
            HaruTheme(theme = data.settings.theme) {
                val c = LocalHaru.current
                androidx.compose.runtime.SideEffect {
                    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !c.dark
                        isAppearanceLightNavigationBars = !c.dark
                    }
                    window.isNavigationBarContrastEnforced = false
                }
                val scope = rememberCoroutineScope()
                val taskEditor = taskEditorModel.editor
                val activeEditor by taskEditor.session.collectAsState()
                val activeEditorSave = activeEditor?.save?.collectAsState()?.value
                val pendingRoute by taskEditor.pendingRoute.collectAsState()
                fun retainedScreen() = taskEditor.session.value?.let { Screen.TaskForm(it.initial?.id, it.date) }
                // Restore an open record screen as UI state, not by re-playing a consumed notification.
                val screenSaver = remember { listSaver<Screen, String>(
                    save = { current -> when (current) {
                        is Screen.RecordHabit -> listOf("record", current.id, current.date.toString())
                        Screen.Tasks, is Screen.TaskForm -> listOf("tasks")
                        else -> emptyList()
                    } },
                    restore = { value -> retainedScreen() ?: when (value.firstOrNull()) {
                        "record" -> Screen.RecordHabit(value[1], LocalDate.parse(value[2]))
                        "tasks" -> Screen.Tasks
                        else -> Screen.Habits
                    } },
                ) }
                var screen by rememberSaveable(stateSaver = screenSaver) {
                    mutableStateOf<Screen>(retainedScreen() ?: Screen.Habits)
                }
                fun openTaskEditor(id: String?, date: LocalDate?) {
                    val task = id?.let { key -> store.state.value.tasks.firstOrNull { it.id == key && it.deletedAt == null } }
                    if (id != null && task == null) return
                    val opened = taskEditor.open(task, date, today.value) ?: return
                    screen = Screen.TaskForm(opened.initial?.id, opened.date)
                }
                var calendarDate by remember { mutableStateOf<LocalDate?>(null) }
                var timerTarget by remember { mutableStateOf<String?>(null) }
                var returnRoutine by rememberSaveable { mutableStateOf<String?>(null) }
                var snapshotConfirm by remember { mutableStateOf(false) }
                var restoreBusy by remember { mutableStateOf(false) }
                var celebration by remember { mutableStateOf(false) }
                LaunchedEffect(pendingRoute, activeEditor) {
                    if (pendingRoute == null || activeEditor != null) return@LaunchedEffect
                    while (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
                    }
                    when (val route = taskEditor.takeRoute()) {
                        is EditorRoute.OpenTask -> openTaskEditor(route.id, null)
                        is EditorRoute.RecordHabit -> screen = Screen.RecordHabit(route.id, route.date)
                        null -> Unit
                    }
                }
                suspend fun resolveTimer(discard: Boolean) {
                    withContext(Dispatchers.IO) { store.update { current ->
                        val timer = current.timer ?: return@update current
                        if (discard) current.discardTimer(timer.sessionId)
                        else current.saveTimer(timer.sessionId, SystemClock.elapsedRealtime(), bootCount(), System.currentTimeMillis())
                    } }
                }
                LaunchedEffect(data.habits, today.value) {
                    val states = data.habits.filter { it.archivedAt == null }.map { it.dayState(today.value) }.filter { it.counts }
                    if (states.isNotEmpty() && states.all { it.isDone } && data.settings.lastCelebrationDate != today.value.toString()) {
                        var first = false
                        try {
                            store.update { current ->
                                val live = current.habits.filter { it.archivedAt == null }.map { it.dayState(today.value) }.filter { it.counts }
                                if (live.isNotEmpty() && live.all { it.isDone } && current.settings.lastCelebrationDate != today.value.toString()) {
                                    first = true; current.copy(settings = current.settings.copy(lastCelebrationDate = today.value.toString()))
                                } else current
                            }
                            if (first) { celebration = true; if (data.settings.celebrationHaptics) window.decorView.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM) }
                        } catch (_: Exception) {}
                    }
                }
                var lastCompletion by remember { mutableStateOf<Pair<Task, Task>?>(null) }
                fun toggleTask(id: String, done: Boolean) {
                    val expectedDate = data.tasks.firstOrNull { it.id == id }?.dueDate
                    scope.launch {
                        try {
                            var undo: Pair<Task, Task>? = null
                            store.update { current ->
                                val before = current.tasks.firstOrNull { it.id == id }
                                val next = current.setTaskDone(id, done, System.currentTimeMillis(), expectedDate, refreshToday())
                                val after = next.tasks.firstOrNull { it.id == id }
                                if (done && before != null && after != null && before != after) undo = before to after
                                next
                            }
                            lastCompletion = undo
                        } catch (e: Exception) { toast(e.message ?: "저장하지 못했어요") }
                    }
                }

                // 저장소 변경은 입력 검증 실패를 안내하고 상태는 바꾸지 않는다.
                fun change(f: (AppData) -> AppData) {
                    scope.launch {
                        try {
                            refreshToday()
                            store.update(f)
                        } catch (e: HabitInputException) {
                            toast(e.message ?: "입력을 확인해 주세요")
                        } catch (e: BackupException) {
                            toast(e.message ?: "기록 용량을 확인해 주세요")
                        } catch (e: Exception) {
                            toast("저장하지 못했어요. 다시 시도해 주세요")
                        }
                    }
                }
                fun nowMs() = System.currentTimeMillis()

                LaunchedEffect(Unit) { change { it.recoverTimer(bootCount()) } }


                val actions = HabitActions(
                    addAmount = { id, d -> change { it.addAmount(id, today.value, d, today.value, nowMs()) } },
                    setTotal = { id, a -> change { it.setTotal(id, today.value, a, today.value, nowMs()) } },
                    setSkipped = { id, s -> change { it.setSkipped(id, today.value, s, today.value, nowMs()) } },
                    move = { id, up -> change { it.moveHabit(id, up) } },
                )
                val detailActions = DetailActions(
                    setTotalAt = { id, date, a -> change { it.setTotal(id, date, a, today.value, nowMs()) } },
                    setSkippedAt = { id, date, s -> change { it.setSkipped(id, date, s, today.value, nowMs()) } },
                )
                fun timerActions(id: String) = TimerActions(
                    start = { change { it.startTimer(id, today.value, SystemClock.elapsedRealtime(), bootCount()) } },
                    pause = { change { it.pauseTimer(SystemClock.elapsedRealtime(), bootCount()) } },
                    resume = { change { it.resumeTimer(SystemClock.elapsedRealtime(), bootCount()) } },
                    save = { sid -> change { it.saveTimer(sid, SystemClock.elapsedRealtime(), bootCount(), nowMs()) } },
                    discard = { sid -> change { it.discardTimer(sid) } },
                    checkpoint = { (application as HarugyeolApp).preserveTimerCheckpoint() },
                )
                val settingsActions = SettingsActions(
                    setTheme = { theme -> change { it.copy(settings = it.settings.copy(theme = theme)) } },
                    setHaptics = { enabled -> change { it.copy(settings = it.settings.copy(celebrationHaptics = enabled)) } },
                    about = { screen = Screen.About },
                    addWidget = {
                        val manager = android.appwidget.AppWidgetManager.getInstance(this@MainActivity)
                        if (manager.isRequestPinAppWidgetSupported) manager.requestPinAppWidget(android.content.ComponentName(this@MainActivity, com.bossxor.harugyeol.widget.TodayWidget::class.java), null, null)
                        else toast("홈 화면을 길게 눌러 하루결 위젯을 추가해 주세요")
                    },
                    setAllDayTime = { time -> change { it.copy(settings = it.settings.copy(allDayReminderTime = time)) } },
                    setSummary = { enabled, time ->
                        change { it.copy(settings = it.settings.copy(dailySummary = DailySummary(enabled, time))) }
                    },
                    requestNotifications = { requestNotifications() },
                    backup = {
                        createBackup.launch("harugyeol-backup-${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.json")
                    },
                    restore = { openBackup.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    restoreSnapshot = {
                        snapshotConfirm = true
                    },
                    checkUpdate = { checkForUpdate(manual = true) },
                )

                val tabStates = rememberSaveableStateHolder()
                val isTab = screen is Screen.Habits || screen is Screen.Tasks || screen is Screen.Calendar || screen is Screen.Report || screen is Screen.Settings
                BackHandler(enabled = screen != Screen.Habits) {
                    screen = when (val s = screen) {
                        is Screen.Detail -> if (s.date != null) Screen.Calendar else Screen.Habits
                        is Screen.EditHabit -> Screen.Detail(s.id)
                        is Screen.Trash -> Screen.Tasks
                        is Screen.TaskForm -> {
                            val current = taskEditor.session.value
                            if (current == null || taskEditor.close(current)) Screen.Tasks else s
                        }
                        Screen.Organization -> Screen.Tasks
                        Screen.About -> Screen.Settings
                        is Screen.Timer -> returnRoutine?.let { Screen.RoutineRun(it) } ?: Screen.Habits
                        is Screen.RoutineEdit -> s.id?.let { Screen.RoutineRun(it) } ?: Screen.Habits
                        else -> Screen.Habits
                    }
                }

                Column(
                    Modifier.fillMaxSize().background(c.bg).windowInsetsPadding(WindowInsets.systemBars),
                ) {
                    if (celebration) PillButton("오늘 목표를 모두 달성했어요 ✓", c.achievedBg, c.achievedText, Modifier.padding(8.dp)) { celebration = false }
                    lastCompletion?.let { (before, after) ->
                        PillButton("완료 되돌리기", c.surface, c.text, Modifier.padding(8.dp)) {
                            change { it.undoTaskCompletion(before, after) }
                            lastCompletion = null
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        when (val s = screen) {
                            Screen.Habits -> HabitsScreen(
                                data, today.value, actions,
                                onAdd = { screen = Screen.AddHabit },
                                onOpen = { screen = Screen.Detail(it) },
                                onTimer = { id -> returnRoutine = null; if (data.timer != null && data.timer?.habitId != id) timerTarget = id else screen = Screen.Timer(id) },
                                onArchive = { screen = Screen.Archive },
                                onStickers = { screen = Screen.Stickers },
                                onDate = { calendarDate = it; screen = Screen.Calendar },
                                banner = banner.value,
                                extras = { RoutineRow(data, onRun = { screen = Screen.RoutineRun(it) }, onNew = { screen = Screen.RoutineEdit(null) }) },
                                footer = { MoodCard(data, today.value) { mood, text -> change { it.setDayNote(today.value, mood, text, today.value) } } },
                            )

                            Screen.Report -> ReportScreen(data, today.value) { screen = Screen.Detail(it) }

                            is Screen.RoutineEdit -> RoutineEditScreen(
                                data, data.routines.firstOrNull { it.id == s.id },
                                onBack = { screen = s.id?.let { Screen.RoutineRun(it) } ?: Screen.Habits },
                                onSave = { name, ids -> scope.launch {
                                    try { store.update { it.saveRoutine(s.id, name, ids) }; screen = Screen.Habits }
                                    catch (e: Exception) { toast(e.message ?: "저장하지 못했어요") }
                                } },
                                onDelete = { change { d -> d.deleteRoutine(s.id.orEmpty()) }; screen = Screen.Habits },
                            )

                            is Screen.RoutineRun -> {
                                val routine = data.routines.firstOrNull { it.id == s.id }
                                if (routine == null) LaunchedEffect(s.id) { screen = Screen.Habits }
                                else RoutineRunScreen(
                                    data, routine, today.value,
                                    onBack = { screen = Screen.Habits },
                                    onEdit = { screen = Screen.RoutineEdit(routine.id) },
                                    onCheck = { id -> actions.setTotal(id, 1) },
                                    onPlusOne = { id -> actions.addAmount(id, 100) },
                                    onTimer = { id -> returnRoutine = routine.id; if (data.timer != null && data.timer?.habitId != id) timerTarget = id else screen = Screen.Timer(id) },
                                )
                            }

                            Screen.Tasks -> tabStates.SaveableStateProvider("tasks") { TasksScreen(
                                data, today.value,
                                onAdd = { openTaskEditor(null, null) },
                                onOpen = { openTaskEditor(it, null) },
                                onToggle = { id, done -> toggleTask(id, done) },
                                onTrash = { screen = Screen.Trash },
                                onManage = { screen = Screen.Organization },
                            ) }

                            Screen.Calendar -> tabStates.SaveableStateProvider("calendar") { CalendarScreen(
                                data, today.value,
                                initialDate = calendarDate, onDateConsumed = { calendarDate = null },
                                onHabit = { id, date -> screen = Screen.Detail(id, date) },
                                onAddOn = { openTaskEditor(null, it) },
                                onOpen = { openTaskEditor(it, null) },
                                onToggle = { id, done -> toggleTask(id, done) },
                            ) }

                            Screen.Settings -> SettingsScreen(
                                data, notificationsAllowed.value, store.snapshotTime(),
                                BuildConfig.VERSION_NAME, updateStatus.value, settingsActions,
                            )

                            Screen.AddHabit -> HabitFormScreen(
                                initial = null, today = today.value,
                                onClose = { screen = Screen.Habits },
                                onCancelPending = {},
                                onSave = { n ->
                                    val t = refreshToday()
                                    val now = nowMs()
                                    try {
                                        withContext(Dispatchers.IO) {
                                            store.update {
                                                it.addHabit(n.name, n.colorIndex, n.type, n.unit, n.mode, n.weekdays, n.targetDays, n.targetAmount, n.startDate, t, now)
                                                    .let { d ->
                                                        val last = d.habits.last()
                                                        d.editHabit(last.id, last.name, last.colorIndex, n.mode, n.weekdays, n.targetDays, n.targetAmount, n.reminders, t, now).saveHabitMetadata(last.id, n.note, n.iconKey)
                                                    }
                                            }
                                        }
                                        if (n.reminders.isNotEmpty() && !notificationsAllowed.value) requestNotifications()
                                        screen = Screen.Habits
                                        null
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        e.message ?: "저장하지 못했어요. 다시 시도해 주세요"
                                    }
                                },
                            )

                            is Screen.Detail -> {
                                val h = data.habits.firstOrNull { it.id == s.id }
                                if (h == null) screen = Screen.Habits else HabitDetailScreen(
                                    h, today.value, detailActions, initialDate = s.date,
                                    extra = { data.habits.firstOrNull { it.id == s.id }?.let { habit ->
                                        ChallengeCard(data, habit, today.value,
                                            onStart = { days -> change { it.startChallenge(habit.id, days, today.value) } },
                                            onEnd = { change { it.endChallenge(habit.id) } })
                                    } },
                                    onDelete = {
                                        try {
                                            withContext(Dispatchers.IO) { store.update { it.deleteHabit(h.id) } }
                                            screen = Screen.Habits
                                            null
                                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                        catch (e: Exception) { e.message ?: "삭제하지 못했어요. 다시 시도해 주세요" }
                                    },
                                    onBack = { screen = if (s.date != null) Screen.Calendar else Screen.Habits },
                                    onEdit = { screen = Screen.EditHabit(h.id) },
                                    onArchive = { change { it.archiveHabit(h.id, nowMs()) }; screen = Screen.Habits },
                                    onCancelPending = { change { it.cancelPendingGoal(h.id, today.value, nowMs()) } },
                                )
                            }

                            is Screen.EditHabit -> {
                                val h = data.habits.firstOrNull { it.id == s.id }
                                if (h == null) screen = Screen.Habits else HabitFormScreen(
                                    initial = h, today = today.value,
                                    onClose = { screen = Screen.Detail(h.id) },
                                    onCancelPending = { change { it.cancelPendingGoal(h.id, today.value, nowMs()) } },
                                    onSave = { n ->
                                        val t = refreshToday()
                                        val now = nowMs()
                                        try {
                                            withContext(Dispatchers.IO) {
                                                store.update { it.editHabit(h.id, n.name, n.colorIndex, n.mode, n.weekdays, n.targetDays, n.targetAmount, n.reminders, t, now).saveHabitMetadata(h.id, n.note, n.iconKey) }
                                            }
                                            if (n.reminders.isNotEmpty() && !notificationsAllowed.value) requestNotifications()
                                            screen = Screen.Detail(h.id)
                                            null
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            e.message ?: "저장하지 못했어요. 다시 시도해 주세요"
                                        }
                                    },
                                )
                            }

                            is Screen.Timer -> {
                                val h = data.habits.firstOrNull { it.id == s.id }
                                if (h == null) screen = Screen.Habits else TimerScreen(
                                    h, data, today.value, bootCount(), timerActions(h.id),
                                    onBack = { screen = Screen.Habits },
                                )
                            }

                            Screen.Archive -> ArchiveScreen(
                                habits = data.habits.filter { it.archivedAt != null }.sortedBy { it.sortOrder },
                                onBack = { screen = Screen.Habits },
                                onUnarchive = { id -> change { it.unarchiveHabit(id, nowMs()) } },
                                onDelete = { id -> change { it.deleteHabit(id) } },
                                onOpen = { screen = Screen.Detail(it) },
                            )

                            is Screen.TaskForm -> {
                                val current = activeEditor
                                if (current != null) {
                                    val taskStore = store
                                    LaunchedEffect(current, activeEditorSave) {
                                        if (activeEditorSave !is TaskEditorSave.Completed) return@LaunchedEffect
                                        // Do not consume a committed result on an Activity that is going away.
                                        while (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
                                        }
                                        val completed = taskEditor.consume(current) ?: return@LaunchedEffect
                                        screen = Screen.Tasks
                                        if (completed.hasReminders && !notificationsAllowed.value) {
                                            requestNotifications()
                                        }
                                    }
                                    TaskFormScreen(
                                        editor = current, today = today.value, data = data,
                                        onClose = { if (taskEditor.close(current)) screen = Screen.Tasks },
                                        onTrash = {
                                            if (taskEditor.close(current)) {
                                                current.initial?.let { task -> change { it.trashTask(task.id, nowMs()) } }
                                                screen = Screen.Tasks
                                            }
                                        },
                                        onSave = { draft ->
                                            taskEditor.submit(current, draft, nowMs()) { request ->
                                                withContext(Dispatchers.IO) { taskStore.commitEditorTask(request) }
                                            }
                                        },
                                    )
                                }
                            }

                            Screen.Organization -> OrganizationScreen(data, { screen = Screen.Tasks },
                                saveList = { id, name, color -> try { withContext(Dispatchers.IO) { store.update { it.saveTaskList(id, name, color) } }; null } catch (e: Exception) { e.message ?: "저장하지 못했어요" } },
                                deleteList = { id -> try { withContext(Dispatchers.IO) { store.update { it.deleteTaskList(id) } }; null } catch (e: Exception) { e.message ?: "삭제하지 못했어요" } },
                                saveTag = { id, name, color -> try { withContext(Dispatchers.IO) { store.update { it.saveTaskTag(id, name, color) } }; null } catch (e: Exception) { e.message ?: "저장하지 못했어요" } },
                                deleteTag = { id -> try { withContext(Dispatchers.IO) { store.update { it.deleteTaskTag(id) } }; null } catch (e: Exception) { e.message ?: "삭제하지 못했어요" } },
                            )
                            Screen.About -> AboutScreen(BuildConfig.VERSION_NAME) { screen = Screen.Settings }
                            Screen.Stickers -> StickerCollectionScreen(data, today.value) { screen = Screen.Habits }
                            is Screen.RecordHabit -> {
                                val h = data.habits.firstOrNull { it.id == s.id && it.archivedAt == null && it.measureType != com.bossxor.harugyeol.habit.MeasureType.CHECK }
                                if (h == null) screen = Screen.Habits else HabitRecordScreen(h, s.date, { screen = Screen.Habits }) { amount ->
                                    try { withContext(Dispatchers.IO) { store.update { it.setTotal(h.id, s.date, amount, today.value, nowMs()) } }; Notifier.cancel(this@MainActivity, h.id); null }
                                    catch (e: Exception) { e.message ?: "기록하지 못했어요" }
                                }
                            }
                            Screen.Trash -> TrashScreen(
                                data, onBack = { screen = Screen.Tasks },
                                onRestore = { id -> change { it.restoreTask(id, nowMs()) } },
                                onDelete = { id -> change { it.deleteTask(id) } },
                                onEmpty = { change { it.emptyTrash() } },
                            )
                        }
                    }
                    if (isTab) BottomBar(screen) { screen = it }
                }

                timerTarget?.let { target ->
                    Dialog(onDismissRequest = { timerTarget = null }) {
                        PopCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("다른 습관으로 타이머를 바꿀까요?", style = HaruType.headline, color = c.text)
                                ResolveTimerButtons(data,
                                    onSave = { scope.launch { try { resolveTimer(false); timerTarget = null; screen = Screen.Timer(target) } catch (e: Exception) { toast(e.message ?: "저장하지 못했어요") } } },
                                    onDiscard = { scope.launch { try { resolveTimer(true); timerTarget = null; screen = Screen.Timer(target) } catch (e: Exception) { toast(e.message ?: "변경하지 못했어요") } } },
                                )
                                PillButton("취소", c.surface, c.text) { timerTarget = null }
                            }
                        }
                    }
                }
                if (snapshotConfirm) {
                    Dialog(onDismissRequest = { if (!restoreBusy) snapshotConfirm = false }) {
                        PopCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("스냅샷으로 되돌릴까요?", style = HaruType.headline, color = c.text)
                                Text("현재 데이터는 새 스냅샷으로 보관하고 이전 스냅샷 내용으로 전체 교체해요.", style = HaruType.bodyS, color = c.textSub)
                                ResolveTimerButtons(data,
                                    onSave = { scope.launch { try { resolveTimer(false) } catch (e: Exception) { toast(e.message ?: "저장하지 못했어요") } } },
                                    onDiscard = { scope.launch { try { resolveTimer(true) } catch (e: Exception) { toast(e.message ?: "정리하지 못했어요") } } },
                                )
                                if (data.timer == null) PillButton(if (restoreBusy) "복원 중" else "되돌리기", c.errorBg, c.errorText) {
                                    if (!restoreBusy) {
                                        restoreBusy = true
                                        scope.launch {
                                            try { val restored = withContext(Dispatchers.IO) { store.restoreSnapshot() }; if (restored) { snapshotConfirm = false; toast("스냅샷으로 되돌렸어요") } else toast("유효한 스냅샷이 없어요. 기존 데이터는 그대로예요") }
                                            catch (e: Exception) { toast(e.message ?: "복원하지 못했어요") }
                                            finally { restoreBusy = false }
                                        }
                                    }
                                }
                                PillButton("취소", c.surface, c.text) { if (!restoreBusy) snapshotConfirm = false }
                            }
                        }
                    }
                }
                pendingRestore.value?.let { incoming ->
                    Dialog(onDismissRequest = { if (!restoreBusy) pendingRestore.value = null }) {
                        PopCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("백업으로 바꿀까요?", style = HaruType.headline, color = c.text)
                                ResolveTimerButtons(data,
                                    onSave = { scope.launch { try { resolveTimer(false) } catch (e: Exception) { toast(e.message ?: "저장하지 못했어요") } } },
                                    onDiscard = { scope.launch { try { resolveTimer(true) } catch (e: Exception) { toast(e.message ?: "정리하지 못했어요") } } },
                                )
                                Text(
                                    "지금: 습관 ${data.habits.size}개 · 할 일 ${data.tasks.size}개\n" +
                                        "백업: 습관 ${incoming.habits.size}개 · 할 일 ${incoming.tasks.size}개\n\n" +
                                        "현재 데이터가 모두 백업 내용으로 바뀌어요. 바꾸기 전의 데이터는 스냅샷으로 남겨요." +
                                        if (data.timer != null) "\n실행 중인 타이머를 먼저 정리해야 해요." else "",
                                    style = HaruType.body, color = c.textSub,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    PillButton("취소", c.surface, c.text, Modifier.weight(1f)) { if (!restoreBusy) pendingRestore.value = null }
                                    if (data.timer == null) PillButton(if (restoreBusy) "복원 중" else "교체해서 복원", c.errorBg, c.errorText, Modifier.weight(1f)) {
                                        if (!restoreBusy) {
                                            restoreBusy = true
                                            scope.launch {
                                                try {
                                                    withContext(Dispatchers.IO) { store.replaceAll(incoming) }
                                                    pendingRestore.value = null
                                                    toast("백업으로 복원했어요")
                                                } catch (e: Exception) {
                                                    toast("복원하지 못했어요. 기존 데이터는 그대로예요")
                                                } finally { restoreBusy = false }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun Intent.editorRoute(): EditorRoute? {
        if (!::store.isInitialized) return null
        val data = store.state.value
        getStringExtra("taskId")?.let { id ->
            if (data.tasks.any { it.id == id && it.deletedAt == null }) return EditorRoute.OpenTask(id)
        }
        val id = getStringExtra(Notifier.EXTRA_HABIT) ?: return null
        val date = getStringExtra(Notifier.EXTRA_DATE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        return if (data.habits.any { it.id == id && it.archivedAt == null &&
                    it.measureType != com.bossxor.harugyeol.habit.MeasureType.CHECK }) EditorRoute.RecordHabit(id, date) else null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        taskEditorModel.editor.acceptRoute(intent.editorRoute(), initial = false)
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(dateReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }, Context.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        unregisterReceiver(dateReceiver)
        super.onStop()
    }

    override fun onPause() {
        if (::store.isInitialized) (application as HarugyeolApp).preserveTimerCheckpoint()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        refreshToday()
        refreshPermission()
        if (::store.isInitialized) lifecycleScope.launch(Dispatchers.IO) {
            try { ReminderScheduler.rescheduleAll(this@MainActivity, store.state.value) } catch (_: Exception) {}
        }
        if (waitingInstallPermission && !updateRunning && ::store.isInitialized) {
            waitingInstallPermission = false
            if (Updater.canInstall(this)) checkForUpdate(manual = true)
            else lifecycleScope.launch {
                try { installDirectFallback(File(cacheDir, "update.apk")) }
                catch (e: Exception) { updateStatus.value = e.message ?: "다운로드 폴더에서 설치해 주세요" }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun BottomBar(current: Screen, onSelect: (Screen) -> Unit) {
    val c = LocalHaru.current
    val screens = listOf(Screen.Habits, Screen.Tasks, Screen.Calendar, Screen.Report, Screen.Settings)
    val icons = listOf(R.drawable.ic_nav_habits, R.drawable.ic_nav_tasks, R.drawable.ic_nav_calendar, R.drawable.ic_nav_report, R.drawable.ic_nav_settings)
    val colors = listOf(0, 1, 2, 1, 3)
    Row(Modifier.fillMaxWidth().background(c.surface).border(2.dp, c.outline, RoundedCornerShape(0.dp)).heightIn(min = 72.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        tabs.forEachIndexed { i, label ->
            val active = current == screens[i]
            val p = HabitPalettes[colors[i]]
            Box(Modifier.weight(1f).fillMaxSize().clickable(role = androidx.compose.ui.semantics.Role.Tab, onClickLabel = label) { onSelect(screens[i]) }, contentAlignment = Alignment.Center) {
                Column(Modifier.background(if (active) p.tintBg(c) else Color.Transparent, RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(icons[i]), contentDescription = null,
                        modifier = Modifier.size(22.dp), tint = if (active) p.accent(c) else c.textSub)
                    Text(label, style = HaruType.caption, color = if (active) p.accent(c) else c.textSub, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
