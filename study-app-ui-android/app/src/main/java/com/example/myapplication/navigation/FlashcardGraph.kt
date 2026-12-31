package com.example.myapplication.navigation

import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.myapplication.feature.study.data.local.FlashcardConsentStore
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.feature.study.domain.studyNotesRequest
import com.example.myapplication.feature.study.ui.FlashcardGenerationScreen
import com.example.myapplication.feature.study.ui.FlashcardReviewEntry
import com.example.myapplication.feature.study.ui.FlashcardSubjectScreen
import com.example.myapplication.feature.study.ui.FlashcardsScreen
import com.example.myapplication.feature.study.ui.GeneratedFlashcardsScreen
import com.example.myapplication.feature.study.ui.StoredFlashcardsScreen
import com.example.myapplication.feature.study.ui.StudyMetadataFlashcardGenerationScreen

internal fun NavGraphBuilder.flashcardGraph(
    navController: NavHostController,
    studyRepository: StudyRepository,
    dataScopeId: String,
    demoFlashcardGenerator: FlashcardGenerator,
    remoteFlashcardGenerator: FlashcardGenerator?
) {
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
}
