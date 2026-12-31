package com.example.myapplication.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.feature.subjects.ui.SubjectDetailScreen
import com.example.myapplication.feature.subjects.ui.SubjectsScreen

internal fun NavGraphBuilder.subjectGraph(
    navController: NavHostController,
    studyRepository: StudyRepository,
    canStartStudy: Boolean
) {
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
            canStartStudy = canStartStudy
        )
    }
}
