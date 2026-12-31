package com.example.myapplication.navigation

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.myapplication.feature.calendar.ui.CalendarScreen
import com.example.myapplication.feature.home.ui.HomeScreen
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.pomodoro.ui.PomodoroScreen
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.feature.study.ui.RegisterStudiedStudyScreen
import com.example.myapplication.feature.study.ui.ReviewModeScreen
import com.example.myapplication.feature.study.ui.ScheduleStudyScreen
import com.example.myapplication.feature.study.ui.StartStudyScreen
import java.time.LocalDate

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

internal fun NavGraphBuilder.studyGraph(
    navController: NavHostController,
    studyRepository: StudyRepository,
    dataScopeId: String,
    activePomodoro: PomodoroSessionState?,
    remoteFlashcardGenerator: FlashcardGenerator?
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
