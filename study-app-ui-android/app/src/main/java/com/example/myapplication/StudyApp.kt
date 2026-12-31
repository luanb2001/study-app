package com.example.myapplication

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import com.example.myapplication.ui.design.FloatingBarClearance
import com.example.myapplication.ui.design.FloatingNavBar
import com.example.myapplication.ui.design.FloatingNavItem
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.tabularNumbers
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.WorkInfo
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.core.data.remote.StudyHttpClient
import com.example.myapplication.feature.account.data.AccountDataLink
import com.example.myapplication.feature.account.data.AccountDeletion
import com.example.myapplication.feature.account.data.AccountDeletionError
import com.example.myapplication.feature.account.data.local.AccountAccess
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.data.local.TrialPeriodStore
import com.example.myapplication.feature.account.ui.AccountDeletionDialog
import com.example.myapplication.feature.account.ui.AccountScreen
import com.example.myapplication.feature.onboarding.ui.OnboardingScreen
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.data.service.PomodoroNotificationService
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.pomodoro.ui.PomodoroPictureInPictureScreen
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.mock.MockFlashcardGenerator
import com.example.myapplication.feature.study.data.remote.RemoteFlashcardGenerator
import com.example.myapplication.feature.study.data.reminder.ReviewReminderScheduler
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.data.sync.RejectedSyncChange
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.ui.RejectedSyncChangeDialog
import com.example.myapplication.feature.study.ui.SyncConflictDialog
import com.example.myapplication.navigation.AppNavigation
import com.example.myapplication.navigation.Routes
import com.example.myapplication.ui.theme.StudyTheme
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class BottomNavigationDestination(
    val route: String,
    val label: Int,
    val icon: ImageVector
)

private val bottomNavigationDestinations = listOf(
    BottomNavigationDestination(Routes.HOME, R.string.nav_home, Icons.Outlined.Home),
    BottomNavigationDestination(
        Routes.CALENDAR,
        R.string.nav_calendar,
        Icons.Outlined.CalendarMonth
    ),
    BottomNavigationDestination(
        Routes.SUBJECTS,
        R.string.nav_subjects,
        Icons.AutoMirrored.Outlined.MenuBook
    ),
    BottomNavigationDestination(Routes.PROFILE, R.string.nav_profile, Icons.Outlined.Person)
)

private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000

@Composable
fun StudyApp(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    isInPictureInPictureMode: Boolean = false,
    onPomodoroRunningChange: (Boolean) -> Unit = {},
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {}
) {
    val context = LocalContext.current
    val accountSessionStore = remember(context) { AccountSessionStore(context) }
    val accountDataLink = remember(context, accountSessionStore) { AccountDataLink(context, accountSessionStore) }
    val accountDeletion = remember(context) { AccountDeletion(context) }
    var accessAttempt by remember(context) { mutableIntStateOf(0) }
    var access by remember(context, accessAttempt) { mutableStateOf<Result<AppAccess>?>(null) }

    LaunchedEffect(context, accessAttempt) {
        try {
            val (installationId, deadline) = withContext(Dispatchers.IO) {
                val id = DeviceIdentityStore(context).installationId()
                val trial = TrialPeriodStore(context)
                val deadline = trial.deadlineMillis()
                trial.scheduleExpiry(context, id)
                accountSessionStore.schedulePendingRevocations()
                id to deadline
            }
            accountSessionStore.observeAccess().collect { account ->
                access = Result.success(AppAccess(installationId, deadline, account))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            access = Result.failure(failure)
        }
    }

    val current = access?.getOrNull()

    if (current == null) {
        LocalDataStatus(
            loadingMessage = R.string.account_loading,
            errorMessage = R.string.account_load_error.takeIf { access?.isFailure == true },
            onRetry = { accessAttempt++ }
        )
        return
    }

    val installationId = current.installationId
    val accountSession = current.account.session
    val loginRequired = current.account.loginRequired
    val accountId = accountSession?.accountId
    var showAccountScreen by key(accountId) { rememberSaveable { mutableStateOf(false) } }
    var trialExpired by remember(accountId, current.trialDeadline) {
        mutableStateOf(accountId == null && System.currentTimeMillis() >= current.trialDeadline)
    }
    var trialDaysRemaining by remember { mutableIntStateOf(0) }

    val scope = rememberCoroutineScope()
    val pendingDeletion = current.account.pendingDeletion
    var cleanupAttempt by remember(pendingDeletion) { mutableIntStateOf(0) }
    var cleanupFailed by remember(pendingDeletion) { mutableStateOf(false) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // The hosted API sleeps when idle: wake it while the user is still reading the screen.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            withContext(Dispatchers.IO) {
                try {
                    StudyHttpClient().wakeServer()
                } catch (_: IOException) {
                    // The request that needs the server reports its own failure.
                }
            }
        }
    }

    LaunchedEffect(lifecycle, accountDeletion, pendingDeletion) {

        if (pendingDeletion == null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                accountDeletion.recoverConfirmation()
            }
        }

    }

    if (pendingDeletion != null) {
        LaunchedEffect(pendingDeletion, cleanupAttempt) {
            try {
                accountDeletion.finishPending()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                cleanupFailed = true
            }
        }
        LocalDataStatus(
            loadingMessage = R.string.account_delete_cleaning,
            errorMessage = R.string.account_delete_cleanup_error.takeIf { cleanupFailed },
            onRetry = {
                cleanupFailed = false
                cleanupAttempt++
            }
        )
        return
    }

    if (current.account.deletionCompleted) {
        fun acknowledge() {
            scope.launch(Dispatchers.IO) { accountSessionStore.acknowledgeDeletion() }
        }
        AlertDialog(
            onDismissRequest = ::acknowledge,
            title = { Text(stringResource(R.string.account_delete_completed)) },
            text = { Text(stringResource(R.string.account_delete_completed_details)) },
            confirmButton = {
                TextButton(onClick = ::acknowledge) { Text(stringResource(R.string.account_delete_done)) }
            }
        )
    }

    var showDeletion by remember(accountId) { mutableStateOf(false) }
    var deleting by remember(accountId) { mutableStateOf(false) }
    var deletionError by remember(accountId) { mutableStateOf<Int?>(null) }

    if (showDeletion && accountSession != null) {
        AccountDeletionDialog(
            email = accountSession.email,
            submitting = deleting,
            error = deletionError,
            onClearError = { deletionError = null },
            onDismiss = { showDeletion = false },
            onConfirm = { password ->

                if (!deleting) {
                    deleting = true
                    deletionError = null
                    scope.launch {
                        try {
                            val result = accountDeletion.request(accountSession.accountId, password)
                            deletionError = when (result) {
                                AccountDeletionError.PASSWORD -> R.string.account_delete_wrong_password
                                AccountDeletionError.SESSION -> R.string.account_delete_session_error
                                AccountDeletionError.RATE_LIMIT -> R.string.account_rate_limited
                                AccountDeletionError.REMOTE -> R.string.account_delete_remote_error
                                AccountDeletionError.CONNECTION -> R.string.account_delete_connection_error
                                null -> null
                            }

                            if (result == null) showDeletion = false

                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            deletionError = R.string.account_delete_cleanup_error
                        } finally {
                            deleting = false
                        }
                    }
                }

            }
        )
    }

    var signingOut by remember(accountId) { mutableStateOf(false) }
    var signOutFailed by key(accountId) { rememberSaveable { mutableStateOf(false) } }

    fun signOut() {
        val expected = accountSession ?: return

        if (signingOut) return

        signingOut = true
        signOutFailed = false
        scope.launch {
            try {
                val cleared = withContext(Dispatchers.IO) {
                    accountSessionStore.ifCurrent(expected) {
                        accountSessionStore.clear()
                        PomodoroNotificationService.stop(context)
                    } != null
                }
                signOutFailed = !cleared
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                signOutFailed = true
            } finally {
                signingOut = false
            }
        }
    }

    if (signingOut || signOutFailed) {
        AlertDialog(
            onDismissRequest = { if (!signingOut) signOutFailed = false },
            text = {
                Text(stringResource(if (signingOut) R.string.account_signing_out else R.string.account_sign_out_error))
            },
            confirmButton = {
                if (signOutFailed) {
                    TextButton(onClick = ::signOut) { Text(stringResource(R.string.try_again)) }
                }
            },
            dismissButton = {
                if (signOutFailed) {
                    TextButton(onClick = { signOutFailed = false }) { Text(stringResource(R.string.cancel)) }
                }
            }
        )
    }

    LaunchedEffect(installationId, accountId, current.trialDeadline) {

        if (accountSession == null) {
            var remainingMillis: Long

            do {
                remainingMillis = (current.trialDeadline - System.currentTimeMillis()).coerceAtLeast(0L)
                trialDaysRemaining = ((remainingMillis + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).toInt()

                if (remainingMillis > 0L) {
                    kotlinx.coroutines.delay(minOf(remainingMillis, MILLIS_PER_DAY))
                }
            } while (remainingMillis > 0L)

            PomodoroNotificationService.pauseAndStop(context, installationId)
            trialExpired = true

        }

    }

    if (accountSession == null && (trialExpired || loginRequired || showAccountScreen)) {
        AccountScreen(
            installationId = installationId,
            trialExpired = trialExpired,
            loginRequired = loginRequired,
            onCancel = if (trialExpired || loginRequired) null else {
                {
                    showAccountScreen = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    } else {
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
                    val database = StudyDatabase(context.applicationContext)

                    if (session == null) {
                        database.assignLegacyTrialData(installationId)
                    } else {
                        val claimed = accountDataLink.claimForCurrentSession(installationId, session, database)

                        if (!claimed) {
                            database.close()
                            return@withContext null
                        }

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

        val activePomodoro = pomodoro?.getOrNull()
        val studyDatabase = studies.database
        val studyRepository = studies.localStudyRepository
        val remoteFlashcardGenerator = remember(accountSessionStore, accountId) {
            accountId?.let { RemoteFlashcardGenerator(it, accountSessionStore) }
        }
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
                if (rejectedChange != null) {
                    SyncNotice(
                        text = stringResource(R.string.sync_rejected_banner),
                        isError = true,
                        onClick = { showRejectedChange = true }
                    )
                }

                if (syncConflicts.isNotEmpty() && rejectedChange == null) {
                    SyncNotice(
                        text = stringResource(R.string.sync_error_label, stringResource(R.string.sync_error_conflict)),
                        isError = true,
                        onClick = { showSyncConflict = true }
                    )
                }

                val pending = studyRepository.pendingChangeCount

                if (!isInPictureInPictureMode && rejectedChange == null && syncConflicts.isEmpty()) {
                    val message = when {
                        syncRefreshFailed -> stringResource(R.string.sync_status_load_error)
                        syncRunning -> stringResource(R.string.sync_running)
                        syncError == StudySyncWorker.AUTH_REQUIRED_STATUS ->
                            stringResource(R.string.sync_error_auth_required)
                        syncError == StudySyncWorker.RETRY_STATUS ->
                            stringResource(R.string.sync_error_auto_retry)
                        syncError != null && syncError != StudySyncWorker.CONFLICT_STATUS ->
                            stringResource(R.string.sync_error_label, syncError.orEmpty())
                        pending > 0 && accountSession == null ->
                            pluralStringResource(R.plurals.sync_pending_trial, pending, pending)
                        pending > 0 -> pluralStringResource(R.plurals.sync_pending, pending, pending)
                        else -> null
                    }
                    val canRetrySync = !workPending && syncError != null &&
                        syncError != StudySyncWorker.CONFLICT_STATUS &&
                        syncError != StudySyncWorker.AUTH_REQUIRED_STATUS &&
                        syncError != StudySyncWorker.RETRY_STATUS && accountSession != null

                    if (message != null) {
                        SyncNotice(
                            text = message,
                            isError = syncRefreshFailed || (syncError != null && syncError != StudySyncWorker.RETRY_STATUS),
                            pendingCount = pending.takeIf { it > 0 && !syncRefreshFailed && syncError == null },
                            retryLabel = stringResource(R.string.try_again).takeIf { syncRefreshFailed || canRetrySync },
                            onRetry = {
                                if (syncRefreshFailed) {
                                    syncUpdate++
                                } else if (syncError != null) {
                                    syncError = null
                                    StudySyncWorker.enqueue(context, dataScopeId)
                                }
                            }
                        )
                    }

                }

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
                        onCreateAccount = { showAccountScreen = true },
                        onSignOut = ::signOut,
                        onDeleteAccount = {
                            deletionError = null
                            showDeletion = true
                        },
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

}

private data class AppAccess(val installationId: String, val trialDeadline: Long, val account: AccountAccess)

@Composable
private fun LocalDataStatus(loadingMessage: Int, errorMessage: Int?, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (errorMessage == null) {
            CircularProgressIndicator()
            Text(stringResource(loadingMessage))
        } else {
            Text(stringResource(errorMessage))
            PrimaryButton(stringResource(R.string.try_again), onClick = onRetry)
        }
    }
}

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
fun BottomNavigation(navController: NavHostController, modifier: Modifier = Modifier) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var selectedRootRoute by rememberSaveable(navController) {
        mutableStateOf(Routes.HOME)
    }

    LaunchedEffect(currentRoute) {
        when (currentRoute) {
            Routes.HOME, Routes.CALENDAR, Routes.SUBJECTS, Routes.PROFILE -> {
                selectedRootRoute = currentRoute.orEmpty()
            }
            Routes.SUBJECT_DETAIL -> {
                selectedRootRoute = Routes.SUBJECTS
            }
        }
    }

    val selectedRoute = when (currentRoute) {
        Routes.HOME, Routes.CALENDAR, Routes.SUBJECTS, Routes.PROFILE -> currentRoute
        Routes.SUBJECT_DETAIL -> Routes.SUBJECTS
        else -> selectedRootRoute
    }
    val items = bottomNavigationDestinations.map { destination ->
        FloatingNavItem(destination.route, stringResource(destination.label), destination.icon)
    }

    FloatingNavBar(
        items = items,
        selectedKey = selectedRoute,
        modifier = modifier,
        onSelect = { item ->

            // Tapping the open tab again leaves its inner screens, like the Pomodoro or a subject.
            if (item.key == selectedRoute) {
                val returned = currentRoute != item.key && navController.popBackStack(item.key, inclusive = false)

                if (returned || currentRoute == item.key) return@FloatingNavBar
            }

            navController.navigate(item.key) {
                popUpTo(navController.graph.startDestinationId) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    )
}

/**
 * Aviso de sincronização no topo: cartão em tom suave com o número de alterações
 * pendentes num selo sobre o ícone, ou no fundo de atrasada quando algo falhou.
 */
@Composable
private fun SyncNotice(
    text: String,
    isError: Boolean,
    pendingCount: Int? = null,
    onClick: (() -> Unit)? = null,
    retryLabel: String? = null,
    onRetry: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val container = if (isError) colors.errorContainer else colors.primaryContainer
    val content = if (isError) colors.error else colors.onPrimaryContainer
    val clickable = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .clip(MaterialTheme.shapes.small)
            .background(container)
            .then(clickable)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BadgedBox(
            badge = {

                if (pendingCount != null) {
                    Badge(containerColor = colors.primary, contentColor = colors.onPrimary) {
                        Text(pendingCount.toString(), style = StudyTextStyles.tag.tabularNumbers)
                    }
                }

            }
        ) {
            Icon(
                imageVector = if (isError) Icons.Outlined.CloudOff else Icons.Outlined.CloudUpload,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(text, modifier = Modifier.weight(1f), style = StudyTextStyles.secondary, color = content)

        if (retryLabel != null) {
            QuietButton(retryLabel, onClick = onRetry, contentColor = content)
        }

    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
    StudyTheme {
        StudyApp()
    }
}
