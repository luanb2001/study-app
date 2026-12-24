package com.example.myapplication.feature.study.ui

import androidx.compose.runtime.produceState
import com.example.myapplication.ui.design.PrimaryButton
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardReviewLoader
import com.example.myapplication.feature.study.domain.FlashcardReviewPlanner
import com.example.myapplication.feature.study.domain.FlashcardReviewResult
import com.example.myapplication.feature.study.domain.FlashcardReviewState
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.components.ConfirmActionDialog
import com.example.myapplication.ui.theme.spacing
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.time.Instant

private val cardsSaver = listSaver<List<StoredFlashcard>, Any>(
    // An empty text stands for no short answer, since the saved list holds no nulls.
    save = { cards ->
        cards.flatMap {
            listOf(it.subject, it.question, it.answer, it.id, ArrayList(it.wrongOptions), it.shortAnswer.orEmpty(),
                it.sourcePageId.orEmpty(), it.sourceEditedAt?.toString().orEmpty())
        }
    },
    restore = { values ->
        values.chunked(8).map { card ->
            @Suppress("UNCHECKED_CAST")
            StoredFlashcard(card[0] as String, card[1] as String, card[2] as String, card[3] as String,
                card[4] as List<String>, (card[5] as String).ifEmpty { null },
                (card[6] as String).ifEmpty { null }, (card[7] as String).ifEmpty { null }?.let(Instant::parse))
        }
    }
)

/** Reviews saved and newly generated cards. Finishing it updates the review calendar. */
@Composable
internal fun FlashcardReviewScreen(
    subject: String,
    studyRepository: StudyRepository,
    flashcardGenerator: FlashcardGenerator?,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    // Each part of a review continued by choice is saved as its own session.
    var sessionId by rememberSaveable(subject) { mutableStateOf(UUID.randomUUID().toString()) }
    var part by rememberSaveable(subject) { mutableIntStateOf(1) }
    var shownIds by rememberSaveable(subject) { mutableStateOf(emptyList<String>()) }
    var attempt by rememberSaveable(subject) { mutableIntStateOf(0) }
    var startedAttempt by rememberSaveable(subject) { mutableIntStateOf(-1) }
    var preparing by rememberSaveable(subject) { mutableStateOf(true) }
    var cards by rememberSaveable(subject, stateSaver = cardsSaver) { mutableStateOf(emptyList()) }
    var deletedIds by rememberSaveable(subject) { mutableStateOf(emptyList<String>()) }
    var ratings by rememberSaveable(subject) { mutableStateOf(emptyList<ReviewDifficulty>()) }
    var isAnswerRevealed by rememberSaveable(subject) { mutableStateOf(false) }
    var message by rememberSaveable(subject) { mutableIntStateOf(0) }
    var messagePosition by rememberSaveable(subject) { mutableIntStateOf(0) }
    var deletingId by rememberSaveable(subject) { mutableStateOf<String?>(null) }
    var activeMillis by rememberSaveable(subject) { mutableLongStateOf(0L) }
    var showExitConfirmation by rememberSaveable(subject) { mutableStateOf(false) }
    var savedState by remember(subject) { mutableStateOf<FlashcardReviewState?>(null) }
    var result by remember(subject) { mutableStateOf<FlashcardReviewResult?>(null) }
    var saveAttempt by remember(subject) { mutableIntStateOf(0) }
    var saveFailed by remember(subject) { mutableStateOf(false) }
    val isCompleted = !preparing && cards.isNotEmpty() && ratings.size == cards.size
    val hasUnsavedAnswers = ratings.isNotEmpty() && result == null && (!isCompleted || saveFailed)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")) }
    val cardShownAt = rememberSaveable(subject, cards.getOrNull(ratings.size)?.id) { SystemClock.elapsedRealtime() }
    val requestExit = { if (hasUnsavedAnswers) showExitConfirmation = true else onBack() }

    fun continueWithSavedCards(state: FlashcardReviewState) {
        val available = state.copy(cards = state.cards.filterNot { it.id in deletedIds })
        cards = FlashcardReviewPlanner.fill(available, cards)
        preparing = false
    }

    fun showMessage(resource: Int) {
        message = resource
        messagePosition = ratings.size
    }

    BackHandler(enabled = hasUnsavedAnswers, onBack = requestExit)

    LaunchedEffect(subject, attempt) {

        if (!preparing) return@LaunchedEffect

        // The interrupted request may still be running. Its cards are saved and used by the next review.
        if (startedAttempt == attempt) {
            continueWithSavedCards(studyRepository.flashcardReviewState(subject))
            showMessage(
                if (cards.isEmpty()) R.string.flashcards_generation_interrupted else R.string.flashcards_review_saved_only
            )
            return@LaunchedEffect
        }

        startedAttempt = attempt
        val deck = FlashcardReviewLoader(studyRepository, flashcardGenerator).load(subject) { state, selected ->
            savedState = state
            cards = selected
        }

        // The user already chose to continue without the new questions.
        if (!preparing) return@LaunchedEffect

        cards = deck.cards.filterNot { it.id in deletedIds }
        preparing = false

        if (cards.isEmpty()) {
            showMessage(flashcardGenerationMessage(deck.failure))
        } else if (deck.failure != null) {
            showMessage(R.string.flashcards_review_saved_only)
        }

    }

    LaunchedEffect(isCompleted, saveAttempt) {

        if (!isCompleted || result != null) return@LaunchedEffect

        saveFailed = false
        result = studyRepository.completeFlashcardReview(
            sessionId, subject, cards.map { it.id }.zip(ratings).toMap(),
            FlashcardReviewPlanner.studyMinutes(activeMillis), extraPart = part > 1
        )
        saveFailed = result == null
    }

    // Once a part is saved, up to ten saved cards not shown yet can follow, if the person wants.
    val nextPart by produceState(emptyList<StoredFlashcard>(), result) {
        value = if (result == null) {
            emptyList()
        } else {
            FlashcardReviewPlanner.nextPart(
                studyRepository.flashcardReviewState(subject), (shownIds + cards.map { it.id }).toSet()
            )
        }
    }

    fun continueWithNextPart() {
        shownIds = shownIds + cards.map { it.id }
        cards = nextPart
        ratings = emptyList()
        sessionId = UUID.randomUUID().toString()
        part += 1
        activeMillis = 0L
        isAnswerRevealed = false
        message = 0
        result = null
        saveFailed = false
    }

    if (showExitConfirmation) {
        ExitReviewDialog(onExit = onBack, onDismiss = { showExitConfirmation = false })
    }

    deletingId?.let { id ->
        ConfirmActionDialog(
            R.string.flashcard_delete, R.string.flashcard_delete_confirmation, R.string.delete,
            onConfirm = {
                val deleted = studyRepository.deleteFlashcard(id)

                if (deleted) {
                    deletedIds = deletedIds + id
                    cards = cards.filterNot { it.id == id }
                    isAnswerRevealed = false
                }

                deleted
            },
            onDismiss = {
                deletingId = null

                if (cards.isEmpty() && !preparing) onBack()

            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(MaterialTheme.spacing.large)) {
        FlashcardReviewHeader(
            subject,
            if (part == 1) {
                stringResource(R.string.flashcards_title)
            } else {
                stringResource(R.string.flashcards_review_part_label, part)
            },
            requestExit
        )
        Spacer(Modifier.height(MaterialTheme.spacing.medium))

        if (ratings.size < cards.size) {
            FlashcardSessionContent(
                cards = cards.map { Flashcard(it.question, it.answer, it.wrongOptions, it.shortAnswer) },
                currentCardIndex = ratings.size,
                isAnswerRevealed = isAnswerRevealed,
                onRevealAnswer = { isAnswerRevealed = true },
                onRateCard = { difficulty ->
                    activeMillis += (SystemClock.elapsedRealtime() - cardShownAt)
                        .coerceIn(0L, FlashcardReviewPlanner.MAX_CARD_MILLIS)
                    ratings = ratings + difficulty
                    isAnswerRevealed = false
                },
                modifier = Modifier.weight(1f),
                notice = when {
                    preparing -> stringResource(R.string.flashcards_preparing_more)
                    message != 0 && messagePosition == ratings.size -> stringResource(message)
                    else -> null
                },
                onDeleteCard = { deletingId = cards[ratings.size].id },
                choiceSeed = sessionId.hashCode()
            )
        } else {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                val completed = result

                when {
                    completed != null -> CompletedReviewContent(
                        completed.schedule, dateFormatter, onFinish, completed.nextCardCount,
                        nextPartSize = nextPart.size,
                        onContinue = ::continueWithNextPart.takeIf { nextPart.isNotEmpty() }
                    )

                    saveFailed -> RetryMessage(R.string.study_change_save_error) { saveAttempt += 1 }

                    isCompleted -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))

                    message != 0 -> RetryMessage(message) {
                        message = 0
                        preparing = true
                        attempt += 1
                    }

                    else -> PreparingContent(
                        onContinue = savedState
                            ?.takeIf { state -> state.cards.any { it.id !in deletedIds } }
                            ?.let { state -> { continueWithSavedCards(state) } }
                    )
                }
            }
        }

    }
}

/** [onContinue] is offered when saved cards can replace the questions still being generated. */
@Composable
private fun PreparingContent(onContinue: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(Modifier.height(MaterialTheme.spacing.medium))
        Text(stringResource(R.string.flashcards_generating), color = MaterialTheme.colorScheme.onBackground)

        if (onContinue != null) {
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            FilledTonalButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.flashcards_continue_without_new))
            }
        }

    }
}

@Composable
private fun ExitReviewDialog(onExit: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.flashcards_exit_title)) },
        text = { Text(stringResource(R.string.flashcards_exit_message)) },
        confirmButton = {
            TextButton(onClick = onExit) { Text(stringResource(R.string.flashcards_exit_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.flashcards_exit_dismiss)) }
        }
    )
}

@Composable
private fun RetryMessage(message: Int, onRetry: () -> Unit) {
    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
    Spacer(Modifier.height(MaterialTheme.spacing.medium))
    PrimaryButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.flashcards_retry))
    }
}
