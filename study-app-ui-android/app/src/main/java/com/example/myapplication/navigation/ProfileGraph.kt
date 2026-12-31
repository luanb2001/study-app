package com.example.myapplication.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.feature.profile.ui.NotionAccountsScreen
import com.example.myapplication.feature.profile.ui.ProfileScreen
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.repository.StudyRepository

internal fun NavGraphBuilder.profileGraph(
    navController: NavHostController,
    studyRepository: StudyRepository,
    themeMode: AppThemeMode,
    accountEmail: String?,
    trialDaysRemaining: Int?,
    onThemeModeChange: (AppThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onCreateAccount: () -> Unit,
    notionPageSourceProvider: NotionPageSourceProvider?
) {
    composable(Routes.PROFILE) {
        ProfileScreen(
            studyRepository = studyRepository,
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            language = language,
            onLanguageChange = onLanguageChange,
            onSignOut = onSignOut,
            onDeleteAccount = onDeleteAccount,
            accountEmail = accountEmail,
            trialDaysRemaining = trialDaysRemaining,
            onCreateAccount = onCreateAccount,
            notionPageSourceProvider = notionPageSourceProvider,
            onOpenNotionAccounts = { navController.navigate(Routes.NOTION_ACCOUNTS) }
        )
    }

    composable(Routes.NOTION_ACCOUNTS) {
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
}
