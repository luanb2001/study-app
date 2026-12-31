package com.example.myapplication.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository

@Composable
fun AppNavigation(
    navController: NavHostController,
    studyRepository: StudyRepository,
    dataScopeId: String,
    activePomodoro: PomodoroSessionState?,
    themeMode: AppThemeMode,
    onPomodoroRunningChange: (Boolean) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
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
        studyGraph(
            navController, studyRepository, dataScopeId, activePomodoro,
            canGenerateFlashcards = remoteFlashcardGenerator != null
        )
        subjectGraph(navController, studyRepository, canStartStudy = activePomodoro == null)
        flashcardGraph(
            navController, studyRepository, dataScopeId, demoFlashcardGenerator, remoteFlashcardGenerator
        )
        profileGraph(
            navController = navController,
            studyRepository = studyRepository,
            themeMode = themeMode,
            accountEmail = accountEmail,
            trialDaysRemaining = trialDaysRemaining,
            onThemeModeChange = onThemeModeChange,
            language = language,
            onLanguageChange = onLanguageChange,
            onSignOut = onSignOut,
            onDeleteAccount = onDeleteAccount,
            onCreateAccount = onCreateAccount,
            notionPageSourceProvider = remoteFlashcardGenerator as? NotionPageSourceProvider
        )
    }

}

internal fun StudyRepository.hasFlashcards(subject: String): Boolean =
    this.flashcards().any { studySubjectKey(it.subject) == studySubjectKey(subject) }
