package com.example.myapplication

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.work.WorkInfo
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.feature.account.data.AccountDataLink
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.onboarding.ui.OnboardingScreen
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.pomodoro.ui.PomodoroPictureInPictureScreen
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.mock.MockFlashcardGenerator
import com.example.myapplication.feature.study.data.reminder.ReviewReminderScheduler
import com.example.myapplication.feature.study.data.remote.RemoteFlashcardGenerator
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.data.sync.RejectedSyncChange
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.ui.RejectedSyncChangeDialog
import com.example.myapplication.feature.study.ui.SyncConflictDialog
import com.example.myapplication.navigation.AppNavigation
import com.example.myapplication.navigation.Routes
import com.example.myapplication.ui.design.FloatingBarClearance
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LoadedStudies(val database: StudyDatabase, val localStudyRepository: LocalStudyRepository)

private suspend fun resolveSyncChange(context: Context, accountId: String, resolve: () -> Boolean): Boolean =
    withContext(Dispatchers.IO) {
        try {

            if (resolve()) StudySyncWorker.enqueue(context, accountId)

            context.sendBroadcast(Intent(StudySyncWorker.SYNC_COMPLETED_ACTION).setPackage(context.packageName))
            true
        } catch (_: SQLiteException) {
            false
        }
    }

private data class SyncStatus(
    val conflicts: List<PendingSyncConflict>,
    val rejection: RejectedSyncChange?,
    val error: String?
)

@Composable
internal fun StudyWorkspace(
    installationId: String,
    accountSession: AccountSession?,
    accountSessionStore: AccountSessionStore,
    accountDataLink: AccountDataLink,
    isInPictureInPictureMode: Boolean,
    themeMode: AppThemeMode,
    trialDaysRemaining: Int,
    onPomodoroRunningChange: (Boolean) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onCreateAccount: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val context = LocalContext.current
    val accountId = accountSession?.accountId
    val dataScopeId = accountSession?.accountId ?: installationId
    val navController = key(dataScopeId) { rememberNavController() }
    var loadedStudies by remember(context, dataScopeId) { mutableStateOf<LoadedStudies?>(null) }
    var loadFailed by remember(dataScopeId) { mutableStateOf(false) }
    var loadAttempt by remember(dataScopeId) { mutableIntStateOf(0) }

    LaunchedEffect(context, dataScopeId, loadAttempt, accountSession) {

        if (loadedStudies != null) return@LaunchedEffect

        val session = accountSession
        try {
            loadedStudies = withContext(Dispatchers.IO) {
                val database = StudyDatabase.shared(context)

                if (session == null) {
                    database.assignLegacyTrialData(installationId)
                } else {
                    val claimed = accountDataLink.claimForCurrentSession(installationId, session, database)

                    if (!claimed) return@withContext null

                }

                val localStudyRepository = LocalStudyRepository(
                    context.applicationContext,
                    LocalStudyDataStore(context.applicationContext, dataScopeId, database),
                    ReviewScheduleStore(context.applicationContext, dataScopeId, database),
                    authenticatedAccountId = session?.accountId,
                    accountId = dataScopeId
                )
                LoadedStudies(database, localStudyRepository)
            } ?: return@LaunchedEffect

            if (session != null) {
                StudySyncWorker.enqueue(context, dataScopeId)
            }

            ReviewReminderScheduler.scheduleDaily(context)
        } catch (_: SQLiteException) {
            loadFailed = true
        } catch (_: ClassCastException) {
            // The trial Pomodoro preferences can also fail while being claimed.
            loadFailed = true
        }
    }

    val studies = loadedStudies

    var pomodoro by remember(dataScopeId) { mutableStateOf<Result<PomodoroSessionState?>?>(null) }
    var pomodoroAttempt by remember(dataScopeId) { mutableIntStateOf(0) }
    LaunchedEffect(studies, pomodoroAttempt) {

        if (studies == null) return@LaunchedEffect

        try {
            PomodoroSessionStore.observe(context.applicationContext, dataScopeId).collect { sessionState ->
                pomodoro = Result.success(sessionState)
            }
        } catch (invalidPreference: ClassCastException) {
            pomodoro = Result.failure(invalidPreference)
        }
    }

    val pomodoroFailed = pomodoro?.isFailure == true

    if (studies == null || pomodoro == null || pomodoroFailed) {
        val errorMessage = when {
            pomodoroFailed -> R.string.pomodoro_load_error
            loadFailed -> R.string.study_load_error
            else -> null
        }
        LocalDataStatus(R.string.study_loading, errorMessage) {
            if (pomodoroFailed) {
                pomodoro = null
                pomodoroAttempt++
            } else {
                loadFailed = false
                loadAttempt++
            }
        }
        return
    }

    val remoteFlashcardGenerator = remember(accountSessionStore, accountId) {
        accountId?.let { RemoteFlashcardGenerator(it, accountSessionStore) }
    }

    StudyContent(
        navController = navController,
        dataScopeId = dataScopeId,
        accountSession = accountSession,
        studyDatabase = studies.database,
        studyRepository = studies.localStudyRepository,
        activePomodoro = pomodoro?.getOrNull(),
        remoteFlashcardGenerator = remoteFlashcardGenerator,
        isInPictureInPictureMode = isInPictureInPictureMode,
        themeMode = themeMode,
        trialDaysRemaining = trialDaysRemaining,
        onPomodoroRunningChange = onPomodoroRunningChange,
        onThemeModeChange = onThemeModeChange,
        language = language,
        onLanguageChange = onLanguageChange,
        onCreateAccount = onCreateAccount,
        onSignOut = onSignOut,
        onDeleteAccount = onDeleteAccount
    )
}

@Composable
private fun StudyContent(
    navController: NavHostController,
    dataScopeId: String,
    accountSession: AccountSession?,
    studyDatabase: StudyDatabase,
    studyRepository: LocalStudyRepository,
    activePomodoro: PomodoroSessionState?,
    remoteFlashcardGenerator: RemoteFlashcardGenerator?,
    isInPictureInPictureMode: Boolean,
    themeMode: AppThemeMode,
    trialDaysRemaining: Int,
    onPomodoroRunningChange: (Boolean) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onCreateAccount: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val context = LocalContext.current
    var syncConflicts by remember(dataScopeId) { mutableStateOf(emptyList<PendingSyncConflict>()) }
    var showSyncConflict by rememberSaveable(dataScopeId) { mutableStateOf(false) }
    var rejectedChange by remember(dataScopeId) { mutableStateOf<RejectedSyncChange?>(null) }
    var showRejectedChange by rememberSaveable(dataScopeId) { mutableStateOf(false) }
    var syncError by remember(dataScopeId) { mutableStateOf<String?>(null) }
    var syncRefreshFailed by remember(dataScopeId) { mutableStateOf(false) }
    var syncUpdate by remember(dataScopeId) { mutableIntStateOf(0) }
    var hasCompletedOnboarding by remember {
        mutableStateOf(
            context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getBoolean("has_completed_onboarding", false)
        )
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}
    val workInfos = if (accountSession == null) emptyList() else {
        val work = remember(context, dataScopeId) { StudySyncWorker.observeWork(context, dataScopeId) }
        work.collectAsState(initial = emptyList()).value
    }
    val syncRunning = workInfos.any { it.state == WorkInfo.State.RUNNING }
    val workPending = workInfos.any { !it.state.isFinished }

    LaunchedEffect(hasCompletedOnboarding) {

        if (
            hasCompletedOnboarding &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

    }

    DisposableEffect(studyRepository) {
        val syncReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                syncUpdate++
            }
        }
        ContextCompat.registerReceiver(
            context,
            syncReceiver,
            IntentFilter(StudySyncWorker.SYNC_COMPLETED_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(syncReceiver) }
    }

    LaunchedEffect(studyRepository, syncUpdate) {
        val authenticated = accountSession != null
        val refresh = authenticated || syncUpdate > 0
        try {
            val status = withContext(Dispatchers.IO) {

                if (refresh) studyRepository.refreshFromDatabase()

                if (authenticated) {
                    val message = context.getSharedPreferences(
                        StudySyncWorker.SYNC_STATUS_PREFERENCES, Context.MODE_PRIVATE
                    ).getString("${StudySyncWorker.ERROR_KEY}.$dataScopeId", null)
                    SyncStatus(
                        studyDatabase.pendingConflicts(dataScopeId),
                        studyDatabase.rejectedChange(dataScopeId),
                        message
                    )
                } else {
                    SyncStatus(emptyList(), null, null)
                }

            }

            if (status.conflicts.isEmpty()) showSyncConflict = false

            if (status.rejection == null) showRejectedChange = false

            syncConflicts = status.conflicts
            rejectedChange = status.rejection
            syncError = status.error
            syncRefreshFailed = false
        } catch (_: SQLiteException) {
            syncRefreshFailed = true
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    // Leaving a review goes through its own confirmation, so the bar is hidden there.
    val showNavigationBar = !isInPictureInPictureMode &&
        backStackEntry?.destination?.route != Routes.FLASHCARD_REVIEW

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        // Consuming the insets keeps imePadding() in the screens from counting them twice.
        Column(modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {

            SyncNotices(
                hasRejection = rejectedChange != null,
                hasConflict = syncConflicts.isNotEmpty(),
                showProgress = !isInPictureInPictureMode,
                refreshFailed = syncRefreshFailed,
                running = syncRunning,
                workPending = workPending,
                error = syncError,
                pending = studyRepository.pendingChangeCount,
                signedIn = accountSession != null,
                onOpenRejection = { showRejectedChange = true },
                onOpenConflict = { showSyncConflict = true },
                onRetryRefresh = { syncUpdate++ },
                onRetrySync = {
                    syncError = null
                    StudySyncWorker.enqueue(context, dataScopeId)
                }
            )

            Box(modifier = Modifier.weight(1f)) {
                CompositionLocalProvider(
                    LocalFloatingBarClearance provides if (showNavigationBar) FloatingBarClearance else 0.dp
                ) {
                AppNavigation(
                    navController = navController,
                    studyRepository = studyRepository,
                    dataScopeId = dataScopeId,
                    activePomodoro = activePomodoro,
                    demoFlashcardGenerator = remember(context) { MockFlashcardGenerator(context) },
                    remoteFlashcardGenerator = remoteFlashcardGenerator,
                    themeMode = themeMode,
                    onPomodoroRunningChange = onPomodoroRunningChange,
                    onThemeModeChange = onThemeModeChange,
                    language = language,
                    onLanguageChange = onLanguageChange,
                    accountEmail = accountSession?.email,
                    trialDaysRemaining = trialDaysRemaining.takeIf { accountSession == null },
                    onCreateAccount = onCreateAccount,
                    onSignOut = onSignOut,
                    onDeleteAccount = onDeleteAccount,
                    modifier = Modifier.fillMaxSize()
                )
                }

                if (isInPictureInPictureMode) {
                    PomodoroPictureInPictureScreen(activePomodoro, modifier = Modifier.fillMaxSize())
                }

            }
        }
    }

        if (showNavigationBar) {
            BottomNavigation(navController, Modifier.align(Alignment.BottomCenter))
        }

    }

    if (!hasCompletedOnboarding) {
        OnboardingScreen(
            onFinish = {
                context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("has_completed_onboarding", true)
                    .apply()
                hasCompletedOnboarding = true
            }
        )
    }

    rejectedChange?.takeIf { showRejectedChange }?.let { rejection ->
        key(dataScopeId, rejection.change.changeId) {
            RejectedSyncChangeDialog(
                rejection = rejection,
                onResolve = { corrected ->
                    resolveSyncChange(context, dataScopeId) {
                        studyDatabase.resolveRejectedChange(dataScopeId, rejection.change.changeId, corrected)
                    }
                },
                onDismiss = { showRejectedChange = false }
            )
        }
    }

    syncConflicts.firstOrNull()?.takeIf { showSyncConflict }?.let { conflict ->
        key(dataScopeId, conflict.entityType, conflict.entityId, conflict.serverVersion,
            conflict.localOperation, conflict.localPayload?.toString()) {
            SyncConflictDialog(
                conflict = conflict,
                onResolve = { keepServer ->
                    resolveSyncChange(context, dataScopeId) {
                        studyDatabase.resolveConflict(dataScopeId, conflict, keepServer)
                    }
                }
            )
        }
    }
}
