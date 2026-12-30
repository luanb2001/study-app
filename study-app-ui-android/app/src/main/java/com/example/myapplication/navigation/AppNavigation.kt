package com.example.myapplication.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.compose.runtime.LaunchedEffect
import com.example.myapplication.R
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.feature.calendar.ui.CalendarScreen
import com.example.myapplication.feature.home.ui.HomeScreen
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.pomodoro.ui.PomodoroScreen
import com.example.myapplication.feature.profile.ui.ProfileScreen
import com.example.myapplication.feature.study.data.local.FlashcardConsentStore
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.studyNotesRequest
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.feature.study.ui.FlashcardGenerationScreen
import com.example.myapplication.feature.study.ui.FlashcardsScreen
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.ui.FlashcardReviewEntry
import com.example.myapplication.feature.study.ui.GeneratedFlashcardsScreen
import com.example.myapplication.feature.study.ui.RegisterStudiedStudyScreen
import com.example.myapplication.feature.study.ui.ReviewModeScreen
import com.example.myapplication.feature.study.ui.ScheduleStudyScreen
import com.example.myapplication.feature.study.ui.StartStudyScreen
import com.example.myapplication.feature.study.ui.StudyMetadataFlashcardGenerationScreen
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.subjects.ui.SubjectDetailScreen
import com.example.myapplication.feature.study.ui.StoredFlashcardsScreen
import com.example.myapplication.feature.study.ui.FlashcardSubjectScreen
import com.example.myapplication.feature.profile.ui.NotionAccountsScreen
import com.example.myapplication.feature.subjects.ui.SubjectsScreen
import java.time.LocalDate

object Routes {
    const val HOME = "home"
    const val CALENDAR = "calendar"
    const val FLASHCARDS = "stored_flashcards"
    const val SUBJECTS = "subjects"
    const val PROFILE = "profile"
    const val NOTION_ACCOUNTS = "notion_accounts"
    const val START_STUDY = "start_study"
    const val REGISTER_STUDY = "register_study"
    const val SCHEDULE_STUDY = "schedule_study"
    const val SUBJECT_ARGUMENT = "subject"
    const val DURATION_ARGUMENT = "duration"
    const val BREAK_DURATION_ARGUMENT = "breakDuration"
    const val SESSIONS_ARGUMENT = "sessions"
    const val IS_REVIEW_ARGUMENT = "isReview"
    const val SCHEDULED_STUDY_ID_ARGUMENT = "scheduledStudyId"
    const val SUBJECT_DETAIL_PREFIX = "subject/"
    const val REVIEW_MODE_PREFIX = "review_mode/"
    const val POMODORO_PREFIX = "pomodoro/"
    const val FLASHCARD_REVIEW_PREFIX = "flashcard_review"
    const val GENERATED_FLASHCARDS_PREFIX = "generated_flashcards"
    const val FLASHCARD_STUDY_GENERATION_PREFIX = "flashcard_study_generation"
    const val SUBJECT_DETAIL = "$SUBJECT_DETAIL_PREFIX{$SUBJECT_ARGUMENT}"
    const val REVIEW_MODE = "$REVIEW_MODE_PREFIX{$SUBJECT_ARGUMENT}"
    const val FLASHCARD_REVIEW = "$FLASHCARD_REVIEW_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val GENERATED_FLASHCARDS = "$GENERATED_FLASHCARDS_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val FLASHCARD_STUDY_GENERATION =
        "$FLASHCARD_STUDY_GENERATION_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val FLASHCARD_GENERATION_PREFIX = "flashcard_generation"
    const val FLASHCARD_GENERATION = "$FLASHCARD_GENERATION_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val FLASHCARD_SUBJECT_PREFIX = "flashcard_subject"
    const val FLASHCARD_SUBJECT = "$FLASHCARD_SUBJECT_PREFIX?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val REGISTER_STUDY_WITH_SUBJECT = "$REGISTER_STUDY?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val SCHEDULE_STUDY_WITH_SUBJECT = "$SCHEDULE_STUDY?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val START_STUDY_WITH_SUBJECT = "$START_STUDY?$SUBJECT_ARGUMENT={$SUBJECT_ARGUMENT}"
    const val POMODORO =
        "$POMODORO_PREFIX{$SUBJECT_ARGUMENT}?$DURATION_ARGUMENT={$DURATION_ARGUMENT}" +
            "&$BREAK_DURATION_ARGUMENT={$BREAK_DURATION_ARGUMENT}" +
            "&$SESSIONS_ARGUMENT={$SESSIONS_ARGUMENT}" +
            "&$IS_REVIEW_ARGUMENT={$IS_REVIEW_ARGUMENT}" +
            "&$SCHEDULED_STUDY_ID_ARGUMENT={$SCHEDULED_STUDY_ID_ARGUMENT}"

    fun subjectDetail(subject: String): String =
        "$SUBJECT_DETAIL_PREFIX${Uri.encode(subject)}"

    fun reviewMode(subject: String): String =
        "$REVIEW_MODE_PREFIX${Uri.encode(subject)}"

    fun registerStudy(subject: String): String =
        "$REGISTER_STUDY?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun scheduleStudy(subject: String): String =
        "$SCHEDULE_STUDY?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun startStudy(subject: String): String =
        "$START_STUDY?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun flashcardReview(subject: String): String =
        "$FLASHCARD_REVIEW_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun generatedFlashcards(subject: String): String =
        "$GENERATED_FLASHCARDS_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun flashcardStudyGeneration(subject: String): String =
        "$FLASHCARD_STUDY_GENERATION_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun flashcardGeneration(subject: String): String =
        "$FLASHCARD_GENERATION_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"

    fun flashcardSubject(subject: String): String =
        "$FLASHCARD_SUBJECT_PREFIX?$SUBJECT_ARGUMENT=${Uri.encode(subject)}"
}

@Composable
fun AppNavigation(
    navController: NavHostController,
    studyRepository: StudyRepository,
    dataScopeId: String,
    activePomodoro: PomodoroSessionState?,
    themeMode: AppThemeMode,
    onPomodoroRunningChange: (Boolean) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    accountEmail: String? = null,
    trialDaysRemaining: Int? = null,
    onCreateAccount: () -> Unit = {},
    modifier: Modifier = Modifier,
    demoFlashcardGenerator: FlashcardGenerator,
    remoteFlashcardGenerator: FlashcardGenerator? = null
) {
    val isPomodoroRunning = activePomodoro?.let { session ->
        session.isRunning && session.phase != PomodoroPhase.COMPLETED
    } == true
    DisposableEffect(isPomodoroRunning) {
        onPomodoroRunningChange(isPomodoroRunning)
        onDispose { if (isPomodoroRunning) onPomodoroRunningChange(false) }
    }
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
        enterTransition = {
            when (navigationMotion(initialState.destination.route, targetState.destination.route)) {
                NavigationMotion.TAB -> tabEnter(initialState.destination.route, targetState.destination.route)
                NavigationMotion.BOOK -> fadeIn(tween(BOOK_FADE_MILLIS))
                NavigationMotion.PUSH -> slideInHorizontally(tween(PUSH_MILLIS)) { it / 5 } + fadeIn(tween(PUSH_MILLIS))
            }
        },
        exitTransition = {
            when (navigationMotion(initialState.destination.route, targetState.destination.route)) {
                NavigationMotion.TAB -> tabExit(initialState.destination.route, targetState.destination.route)
                NavigationMotion.BOOK -> fadeOut(tween(BOOK_FADE_MILLIS))
                NavigationMotion.PUSH -> slideOutHorizontally(tween(PUSH_MILLIS)) { -it / 10 } + fadeOut(tween(PUSH_MILLIS))
            }
        },
        popEnterTransition = {
            when (navigationMotion(initialState.destination.route, targetState.destination.route)) {
                NavigationMotion.TAB -> tabEnter(initialState.destination.route, targetState.destination.route)
                NavigationMotion.BOOK -> fadeIn(tween(BOOK_FADE_MILLIS))
                NavigationMotion.PUSH -> slideInHorizontally(tween(PUSH_MILLIS)) { -it / 10 } +
                    fadeIn(tween(PUSH_MILLIS), initialAlpha = BACK_START_ALPHA)
            }
        },
        popExitTransition = {
            when (navigationMotion(initialState.destination.route, targetState.destination.route)) {
                NavigationMotion.TAB -> tabExit(initialState.destination.route, targetState.destination.route)
                NavigationMotion.BOOK -> fadeOut(tween(BOOK_FADE_MILLIS))
                NavigationMotion.PUSH -> slideOutHorizontally(tween(PUSH_MILLIS)) { it }
            }
        },
        predictivePopEnterTransition = {
            when (navigationMotion(initialState.destination.route, targetState.destination.route)) {
                NavigationMotion.TAB -> tabEnter(initialState.destination.route, targetState.destination.route)
                NavigationMotion.BOOK -> fadeIn(tween(BOOK_FADE_MILLIS))
                NavigationMotion.PUSH -> slideInHorizontally(tween(PUSH_MILLIS)) { -it / 10 } +
                    fadeIn(tween(PUSH_MILLIS), initialAlpha = BACK_START_ALPHA)
            }
        },
        predictivePopExitTransition = {
            when (navigationMotion(initialState.destination.route, targetState.destination.route)) {
                NavigationMotion.TAB -> tabExit(initialState.destination.route, targetState.destination.route)
                NavigationMotion.BOOK -> fadeOut(tween(BOOK_FADE_MILLIS))
                NavigationMotion.PUSH -> slideOutHorizontally(tween(PUSH_MILLIS)) { it }
            }
        }
    ) {
        composable(Routes.HOME) { backStackEntry ->
            HomeScreen(
                activePomodoro = activePomodoro,
                studyRepository = studyRepository,
                onStartStudy = {
                    navController.navigate(Routes.START_STUDY)
                },
                onScheduleStudy = {
                    navController.navigate(Routes.SCHEDULE_STUDY)
                },
                onStartReview = { selectedSubject ->

                    // The user may have left Home while the book was opening.
                    if (navController.currentBackStackEntry == backStackEntry) {
                        navController.navigate(Routes.reviewMode(selectedSubject))
                    }

                },
                onStartScheduledStudy = { study ->
                    navigateToPomodoro(
                        navController,
                        activePomodoro,
                        newPomodoroRoute(
                            subject = study.subject,
                            studyMinutes = study.studyMinutes,
                            breakMinutes = study.breakMinutes,
                            sessionCount = study.sessionCount,
                            scheduledStudyId = study.id
                        )
                    )
                },
                onContinuePomodoro = { session ->
                    navigateToPomodoro(navController, session, session.pomodoroRoute())
                }
            )
        }

        composable(Routes.CALENDAR) {
            CalendarScreen(
                studyRepository = studyRepository,
                onDeleteStudy = studyRepository::deleteStudy,
                onCancelScheduledStudy = studyRepository::cancelScheduledStudy,
                onRescheduleReview = studyRepository::rescheduleReview,
                onScheduleStudy = {
                    navController.navigate(Routes.SCHEDULE_STUDY)
                }
            )
        }

        composable(
            route = Routes.REVIEW_MODE,
            arguments = listOf(navArgument(Routes.SUBJECT_ARGUMENT) {
                type = NavType.StringType
            })
        ) { backStackEntry ->
            val subject = backStackEntry.arguments
                ?.getString(Routes.SUBJECT_ARGUMENT)
                .orEmpty()
            ReviewModeScreen(
                subject = subject,
                canGenerateFlashcards = remoteFlashcardGenerator != null,
                hasSavedFlashcards = studyRepository.hasFlashcards(subject),
                onBack = { navController.popBackStack() },
                onStartFlashcards = {
                    navController.navigate(Routes.flashcardReview(subject))
                },
                onStartPomodoro = {
                    navigateToPomodoro(
                        navController,
                        activePomodoro,
                        newPomodoroRoute(
                            subject = subject,
                            studyMinutes = 25,
                            sessionCount = 4,
                            isReview = true
                        )
                    )
                }
            )
        }

        composable(
            route = Routes.FLASHCARD_REVIEW,
            arguments = listOf(navArgument(Routes.SUBJECT_ARGUMENT) {
                type = NavType.StringType
            })
        ) { backStackEntry ->
            val subject = backStackEntry.arguments
                ?.getString(Routes.SUBJECT_ARGUMENT)
                .orEmpty()
            val onFinish: () -> Unit = {

                // Opened from Flashcards or a subject's screen, the review goes back there.
                if (navController.previousBackStackEntry?.destination?.route in
                    setOf(Routes.FLASHCARDS, Routes.FLASHCARD_SUBJECT)
                ) {
                    navController.popBackStack()
                } else {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                }

            }

            // Deleting the last card during the review must not turn it into the demonstration.
            val isDemo = rememberSaveable(subject) {
                remoteFlashcardGenerator == null && !studyRepository.hasFlashcards(subject)
            }
            val context = LocalContext.current
            val flashcardConsentStore = remember(context, dataScopeId) { FlashcardConsentStore(context, dataScopeId) }

            if (isDemo) {
                FlashcardsScreen(
                    subject = subject,
                    studies = studyRepository.forSubject(subject),
                    flashcardGenerator = demoFlashcardGenerator,
                    onBack = { navController.popBackStack() },
                    onComplete = null,
                    onFinish = onFinish
                )
            } else {
                FlashcardReviewEntry(
                    subject = subject,
                    studyRepository = studyRepository,
                    flashcardGenerator = remoteFlashcardGenerator,
                    hasSavedFlashcards = studyRepository.hasFlashcards(subject),
                    isConsentGranted = flashcardConsentStore::isGranted,
                    onConsentGranted = flashcardConsentStore::grant,
                    onBack = { navController.popBackStack() },
                    onFinish = onFinish
                )
            }

        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                studyRepository = studyRepository,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onSignOut = onSignOut,
                onDeleteAccount = onDeleteAccount,
                accountEmail = accountEmail,
                trialDaysRemaining = trialDaysRemaining,
                onCreateAccount = onCreateAccount,
                notionPageSourceProvider = remoteFlashcardGenerator as? NotionPageSourceProvider,
                onOpenNotionAccounts = { navController.navigate(Routes.NOTION_ACCOUNTS) }
            )
        }

        composable(Routes.NOTION_ACCOUNTS) {
            val notionPageSourceProvider = remoteFlashcardGenerator as? NotionPageSourceProvider

            if (notionPageSourceProvider == null) {
                // Signed out while the screen was open: there are no accounts to show.
                LaunchedEffect(Unit) { navController.popBackStack() }
            } else {
                NotionAccountsScreen(
                    notionPageSourceProvider = notionPageSourceProvider,
                    notionSources = studyRepository.subjectNotionSources(),
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(Routes.FLASHCARDS) {
            StoredFlashcardsScreen(
                studyRepository,
                onBack = { navController.popBackStack() },
                onOpenSubject = { subject ->
                    navController.navigate(Routes.flashcardSubject(subject))
                },
                onReviewSubject = { subject ->
                    navController.navigate(Routes.flashcardReview(subject))
                },
                onGenerateExamples = { subject ->
                    navController.navigate(Routes.generatedFlashcards(subject))
                },
                onGenerateFromText = remoteFlashcardGenerator?.let {
                    { navController.navigate(Routes.flashcardGeneration("")) }
                }
            )
        }

        composable(
            route = Routes.FLASHCARD_SUBJECT,
            arguments = listOf(navArgument(Routes.SUBJECT_ARGUMENT) {
                type = NavType.StringType
            })
        ) { backStackEntry ->
            val subject = backStackEntry.arguments
                ?.getString(Routes.SUBJECT_ARGUMENT)
                .orEmpty()
            FlashcardSubjectScreen(
                subject = subject,
                studyRepository = studyRepository,
                notionPageSourceProvider = remoteFlashcardGenerator as? NotionPageSourceProvider,
                onBack = { navController.popBackStack() },
                flashcardGenerator = remoteFlashcardGenerator,
                onReview = { navController.navigate(Routes.flashcardReview(subject)) },
                onGenerateFromStudies = remoteFlashcardGenerator?.let {
                    { navController.navigate(Routes.flashcardStudyGeneration(subject)) }
                },
                onGenerateFromText = remoteFlashcardGenerator?.let {
                    { navController.navigate(Routes.flashcardGeneration(subject)) }
                },
                onGenerateExamples = { navController.navigate(Routes.generatedFlashcards(subject)) }
            )
        }

        if (remoteFlashcardGenerator != null) {
            composable(
                route = Routes.FLASHCARD_STUDY_GENERATION,
                arguments = listOf(navArgument(Routes.SUBJECT_ARGUMENT) {
                    type = NavType.StringType
                })
            ) { backStackEntry ->
                val subject = backStackEntry.arguments
                    ?.getString(Routes.SUBJECT_ARGUMENT)
                    .orEmpty()
                StudyMetadataFlashcardGenerationScreen(
                    subject = subject,
                    studies = studyRepository.forSubject(subject),
                    flashcardGenerator = remoteFlashcardGenerator,
                    notionPageSourceProvider = remoteFlashcardGenerator as? NotionPageSourceProvider,
                    onSave = studyRepository::saveGeneratedFlashcards,
                    onNotionSourceChosen = { connectionId, pages ->
                        studyRepository.replaceNotionPages(subject, connectionId, pages)
                    },
                    onClose = { navController.popBackStack() },
                    notionSources = studyRepository.subjectNotionSources()
                        .filter { studySubjectKey(it.subject) == studySubjectKey(subject) }
                )
            }

            composable(
                route = Routes.FLASHCARD_GENERATION,
                arguments = listOf(navArgument(Routes.SUBJECT_ARGUMENT) {
                    type = NavType.StringType
                    defaultValue = ""
                })
            ) { backStackEntry ->
                FlashcardGenerationScreen(
                    flashcardGenerator = remoteFlashcardGenerator,
                    onSave = studyRepository::saveGeneratedFlashcards,
                    onClose = { navController.popBackStack() },
                    initialSubject = backStackEntry.arguments?.getString(Routes.SUBJECT_ARGUMENT).orEmpty()
                )
            }
        }

        composable(
            route = Routes.GENERATED_FLASHCARDS,
            arguments = listOf(navArgument(Routes.SUBJECT_ARGUMENT) {
                type = NavType.StringType
            })
        ) { backStackEntry ->
            val subject = backStackEntry.arguments
                ?.getString(Routes.SUBJECT_ARGUMENT)
                .orEmpty()
            GeneratedFlashcardsScreen(
                request = studyNotesRequest(subject, studyRepository.forSubject(subject)),
                flashcardGenerator = demoFlashcardGenerator,
                onSave = studyRepository::saveGeneratedFlashcards,
                onClose = { navController.popBackStack() }
            )
        }

        composable(Routes.SUBJECTS) { backStackEntry ->
            SubjectsScreen(
                studyRepository = studyRepository,
                onOpenFlashcards = { navController.navigate(Routes.FLASHCARDS) },
                onOpenSubject = { subject ->

                    // The user may have left the shelf while the book was opening.
                    if (navController.currentBackStackEntry == backStackEntry) {
                        navController.navigate(Routes.subjectDetail(subject))
                    }

                },
                onRegisterStudy = {
                    navController.navigate(Routes.REGISTER_STUDY)
                }
            )
        }

        composable(
            route = Routes.SUBJECT_DETAIL,
            arguments = listOf(navArgument(Routes.SUBJECT_ARGUMENT) {
                type = NavType.StringType
            })
        ) { backStackEntry ->
            val subject = backStackEntry.arguments
                ?.getString(Routes.SUBJECT_ARGUMENT)
                .orEmpty()
            SubjectDetailScreen(
                subject = subject,
                studyRepository = studyRepository,
                onBack = { navController.popBackStack() },
                onStartStudy = {
                    navController.navigate(Routes.startStudy(subject))
                },
                onRegisterStudy = {
                    navController.navigate(Routes.registerStudy(subject))
                },
                onDeleteStudy = studyRepository::deleteStudy,
                onScheduleStudy = {
                    navController.navigate(Routes.scheduleStudy(subject))
                },
                canStartStudy = activePomodoro == null
            )
        }

        composable(
            route = Routes.REGISTER_STUDY_WITH_SUBJECT,
            arguments = listOf(
                navArgument(Routes.SUBJECT_ARGUMENT) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            RegisterStudiedStudyScreen(
                initialSubject = backStackEntry.arguments
                    ?.getString(Routes.SUBJECT_ARGUMENT)
                    .orEmpty(),
                onBack = { navController.popBackStack() },
                onRegisterStudy = studyRepository::recordManualStudy,
                onRegistered = {
                    if (navController.currentBackStackEntry == backStackEntry) {
                        navController.popBackStack()
                    }
                }
            )
        }

        composable(
            route = Routes.SCHEDULE_STUDY_WITH_SUBJECT,
            arguments = listOf(
                navArgument(Routes.SUBJECT_ARGUMENT) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            ScheduleStudyScreen(
                studyRepository = studyRepository,
                initialSubject = backStackEntry.arguments
                    ?.getString(Routes.SUBJECT_ARGUMENT)
                    .orEmpty(),
                onBack = { navController.popBackStack() },
                onSchedule = studyRepository::schedule,
                onScheduled = {
                    if (navController.currentBackStackEntry == backStackEntry) {
                        navController.popBackStack()
                    }
                }
            )
        }

        composable(
            route = Routes.START_STUDY_WITH_SUBJECT,
            arguments = listOf(
                navArgument(Routes.SUBJECT_ARGUMENT) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            StartStudyScreen(
                initialSubject = backStackEntry.arguments
                    ?.getString(Routes.SUBJECT_ARGUMENT)
                    .orEmpty(),
                studyRepository = studyRepository,
                flashcardGenerator = remoteFlashcardGenerator,
                notionPageSourceProvider = remoteFlashcardGenerator as? NotionPageSourceProvider,
                onBack = { navController.popBackStack() },
                onStartFlashcards = { subject -> navController.navigate(Routes.flashcardReview(subject)) },
                onStartStudy = { subject, durationMinutes, breakMinutes, sessions ->
                    navigateToPomodoro(
                        navController,
                        activePomodoro,
                        newPomodoroRoute(
                            subject = subject,
                            studyMinutes = durationMinutes,
                            breakMinutes = breakMinutes,
                            sessionCount = sessions
                        )
                    )
                },
                canStartStudy = activePomodoro == null
            )
        }

        composable(
            route = Routes.POMODORO,
            arguments = listOf(
                navArgument(Routes.SUBJECT_ARGUMENT) { type = NavType.StringType },
                navArgument(Routes.DURATION_ARGUMENT) {
                    type = NavType.IntType
                    defaultValue = 25
                },
                navArgument(Routes.BREAK_DURATION_ARGUMENT) {
                    type = NavType.IntType
                    defaultValue = 5
                },
                navArgument(Routes.SESSIONS_ARGUMENT) {
                    type = NavType.IntType
                    defaultValue = 4
                },
                navArgument(Routes.IS_REVIEW_ARGUMENT) {
                    type = NavType.BoolType
                    defaultValue = false
                },
                navArgument(Routes.SCHEDULED_STUDY_ID_ARGUMENT) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val subject = backStackEntry.arguments
                ?.getString(Routes.SUBJECT_ARGUMENT)
                .orEmpty()
            val isReview = backStackEntry.arguments
                ?.getBoolean(Routes.IS_REVIEW_ARGUMENT)
                ?: false
            val scheduledStudyId =
                backStackEntry.arguments
                    ?.getString(Routes.SCHEDULED_STUDY_ID_ARGUMENT)
                    .orEmpty()
            PomodoroScreen(
                ownerId = dataScopeId,
                observedSession = activePomodoro,
                subject = activePomodoro?.subject ?: subject,
                initialStudyMinutes = backStackEntry.arguments
                    ?.getInt(Routes.DURATION_ARGUMENT)
                    ?: 25,
                initialBreakMinutes = backStackEntry.arguments
                    ?.getInt(Routes.BREAK_DURATION_ARGUMENT)
                    ?: 5,
                initialSessionCount = backStackEntry.arguments
                    ?.getInt(Routes.SESSIONS_ARGUMENT)
                    ?: 4,
                isReview = isReview,
                scheduledStudyId = scheduledStudyId,
                onSaveStudy = { session, summary ->
                    studyRepository.completePomodoro(
                        StudyEntry(
                            date = LocalDate.now(),
                            subject = session.subject,
                            description = summary,
                            durationMinutes = session.completedStudyMinutes,
                            sessionCount = session.completedSessionCount,
                            id = session.studyEntryId
                        ),
                        isReview = session.isReview,
                        scheduledStudyId = session.scheduledStudyId
                    )
                },
                onFinished = finish@{
                    if (navController.currentBackStackEntry != backStackEntry) return@finish

                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
    }

}

private fun StudyRepository.hasFlashcards(subject: String): Boolean =
    this.flashcards().any { studySubjectKey(it.subject) == studySubjectKey(subject) }

private const val TAB_SLIDE_MILLIS = 250
private const val TAB_FADE_MILLIS = 180
private const val BOOK_FADE_MILLIS = 180
private const val PUSH_MILLIS = 260
private const val BACK_START_ALPHA = 0.6f

/**
 * How one screen replaces another. Tabs slide sideways, in the order of the bottom bar: a tab to
 * the right comes in from the right, one to the left from the left. A book
 * that opens already covers the screen, so the next one only fades in. Any other
 * screen comes from the right and goes back to it: on back, the whole page slides off to
 * the right, following the finger during the back gesture, and uncovers the previous one.
 */
private enum class NavigationMotion { TAB, BOOK, PUSH }

/** Place of the tab a route belongs to in the bottom bar; a subject's detail belongs to Subjects. */
private fun tabPosition(route: String?): Int? = when (route) {
    Routes.HOME -> 0
    Routes.CALENDAR -> 1
    Routes.SUBJECTS, Routes.SUBJECT_DETAIL -> 2
    Routes.PROFILE -> 3
    else -> null
}

/** 1 when [targetRoute] is in a tab to the right of [initialRoute] in the bottom bar, -1 when it is to the left. */
private fun tabDirection(initialRoute: String?, targetRoute: String?): Int =
    if ((tabPosition(targetRoute) ?: 0) > (tabPosition(initialRoute) ?: 0)) 1 else -1

private fun tabEnter(initialRoute: String?, targetRoute: String?): EnterTransition {
    val direction = tabDirection(initialRoute, targetRoute)

    return slideInHorizontally(tween(TAB_SLIDE_MILLIS)) { direction * it } + fadeIn(tween(TAB_FADE_MILLIS))
}

private fun tabExit(initialRoute: String?, targetRoute: String?): ExitTransition {
    val direction = tabDirection(initialRoute, targetRoute)

    return slideOutHorizontally(tween(TAB_SLIDE_MILLIS)) { -direction * it } + fadeOut(tween(TAB_FADE_MILLIS))
}

private val bookRoutes = setOf(Routes.HOME to Routes.REVIEW_MODE, Routes.SUBJECTS to Routes.SUBJECT_DETAIL)

private fun isTabChange(initialRoute: String?, targetRoute: String?): Boolean {
    val initialPosition = tabPosition(initialRoute) ?: return false
    val targetPosition = tabPosition(targetRoute) ?: return false

    return initialPosition != targetPosition
}

private fun navigationMotion(initialRoute: String?, targetRoute: String?): NavigationMotion = when {
    (initialRoute to targetRoute) in bookRoutes || (targetRoute to initialRoute) in bookRoutes -> NavigationMotion.BOOK
    isTabChange(initialRoute, targetRoute) -> NavigationMotion.TAB
    else -> NavigationMotion.PUSH
}

private fun PomodoroSessionState.pomodoroRoute(): String =
    "${Routes.POMODORO_PREFIX}${Uri.encode(subject)}?" +
        "${Routes.DURATION_ARGUMENT}=$studyMinutes" +
        "&${Routes.BREAK_DURATION_ARGUMENT}=$breakMinutes" +
        "&${Routes.SESSIONS_ARGUMENT}=$sessionCount" +
        "&${Routes.IS_REVIEW_ARGUMENT}=$isReview" +
        "&${Routes.SCHEDULED_STUDY_ID_ARGUMENT}=${Uri.encode(scheduledStudyId)}"

private fun newPomodoroRoute(
    subject: String,
    studyMinutes: Int,
    sessionCount: Int,
    breakMinutes: Int? = null,
    isReview: Boolean? = null,
    scheduledStudyId: String? = null
): String = buildString {
    append("${Routes.POMODORO_PREFIX}${Uri.encode(subject)}?")
    append("${Routes.DURATION_ARGUMENT}=$studyMinutes")
    breakMinutes?.let {
        append("&${Routes.BREAK_DURATION_ARGUMENT}=$it")
    }
    append("&${Routes.SESSIONS_ARGUMENT}=$sessionCount")
    isReview?.let { append("&${Routes.IS_REVIEW_ARGUMENT}=$it") }
    scheduledStudyId
        ?.takeIf { it.isNotBlank() }
        ?.let {
            append("&${Routes.SCHEDULED_STUDY_ID_ARGUMENT}=${Uri.encode(it)}")
        }
}

private fun navigateToPomodoro(
    navController: NavHostController,
    currentSession: PomodoroSessionState?,
    requestedRoute: String
) {
    val existingPomodoro = runCatching {
        navController.getBackStackEntry(Routes.POMODORO)
    }.getOrNull()

    if (existingPomodoro != null) {
        navController.popBackStack(existingPomodoro.destination.id, inclusive = false)
    } else {
        navController.navigate(currentSession?.pomodoroRoute() ?: requestedRoute) {
            launchSingleTop = true
        }
    }

}
