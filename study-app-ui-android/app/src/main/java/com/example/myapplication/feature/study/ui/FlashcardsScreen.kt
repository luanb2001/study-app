package com.example.myapplication.feature.study.ui

import androidx.compose.ui.res.pluralStringResource
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.PrimaryButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardChoiceBuilder
import com.example.myapplication.feature.study.domain.studyNotesRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.ui.theme.spacing
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun FlashcardsScreen(
    subject: String,
    studies: List<StudyEntry>,
    flashcardGenerator: FlashcardGenerator,
    onBack: () -> Unit,
    onComplete: ((ReviewDifficulty) -> ReviewSchedule)?,
    onFinish: () -> Unit
) {
    val request = remember(subject, studies) {
        studyNotesRequest(subject, studies)
    }
    var currentCardIndex by rememberSaveable(subject) { mutableIntStateOf(0) }
    var isAnswerRevealed by rememberSaveable(subject) { mutableStateOf(false) }
    var weakestDifficulty by rememberSaveable(subject) {
        mutableStateOf(ReviewDifficulty.EASY)
    }
    var isCompleted by remember(subject) { mutableStateOf(false) }
    var completedSchedule by remember(subject) { mutableStateOf<ReviewSchedule?>(null) }
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))
    }
    Column(modifier = Modifier.fillMaxSize().padding(MaterialTheme.spacing.large)) {
        FlashcardReviewHeader(
            subject = subject,
            label = stringResource(if (onComplete == null) R.string.flashcards_demo_title else R.string.flashcards_title),
            onBack = onBack
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        if (isCompleted) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CompletedReviewContent(completedSchedule, dateFormatter, onFinish)
            }
        } else {
            FlashcardGenerationContent(request, flashcardGenerator) { cards ->
                val selectedCardIndex = currentCardIndex.coerceAtMost(cards.lastIndex)
                FlashcardSessionContent(
                    cards = cards,
                    currentCardIndex = selectedCardIndex,
                    isAnswerRevealed = isAnswerRevealed,
                    onRevealAnswer = { isAnswerRevealed = true },
                    onRateCard = { difficulty ->
                        val weakest = weakestDifficulty.moreDifficultThan(difficulty)

                        if (selectedCardIndex == cards.lastIndex) {
                            completedSchedule = onComplete?.invoke(weakest)
                            isCompleted = true
                        } else {
                            weakestDifficulty = weakest
                            currentCardIndex = selectedCardIndex + 1
                            isAnswerRevealed = false
                        }

                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

    }
}

@Composable
internal fun CompletedReviewContent(
    schedule: ReviewSchedule?,
    dateFormatter: DateTimeFormatter,
    onFinish: () -> Unit,
    nextCardCount: Int? = null,
    nextPartSize: Int = 0,
    /** Offered when saved cards not shown yet can follow; finishing then reads "stop for today". */
    onContinue: (() -> Unit)? = null
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.large),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(
                    if (schedule == null) R.string.flashcards_demo_completed else R.string.flashcards_completed_title
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (schedule != null) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                Text(
                    text = stringResource(
                        R.string.flashcards_next_review,
                        schedule.dueDate.format(dateFormatter)
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (nextCardCount != null) {
                Text(
                    text = stringResource(R.string.flashcards_next_count, nextCardCount),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

            if (onContinue != null) {
                PrimaryButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                    Text(pluralStringResource(R.plurals.flashcards_continue_part, nextPartSize, nextPartSize))
                }
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                FilledTonalButton(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.flashcards_stop_for_today))
                }
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                Text(
                    text = stringResource(R.string.flashcards_stop_for_today_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                PrimaryButton(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (schedule == null) R.string.flashcards_demo_exit else R.string.flashcards_finish))
                }
            }

        }
    }
}

@Composable
internal fun FlashcardReviewHeader(subject: String, label: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundIconButton(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = stringResource(R.string.back),
            onClick = onBack
        )
        Column {
            Text(
                text = subject,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Only the card scrolls. The actions stay in the same place for every question. */
@Composable
internal fun FlashcardSessionContent(
    cards: List<Flashcard>,
    currentCardIndex: Int,
    isAnswerRevealed: Boolean,
    onRevealAnswer: () -> Unit,
    onRateCard: (ReviewDifficulty) -> Unit,
    modifier: Modifier = Modifier,
    notice: String? = null,
    onDeleteCard: (() -> Unit)? = null,
    choiceSeed: Int = 0
) {
    val currentCard = cards[currentCardIndex]
    val scrollState = key(currentCardIndex, currentCard) { rememberScrollState() }
    // Built once per question: options that arrive while it is on screen are used from the next question on.
    val choices = remember(currentCardIndex, currentCard.question, choiceSeed) {
        FlashcardChoiceBuilder.build(currentCard, choiceSeed)
    }
    // The text, not the position, so a pick survives choices rebuilt after the screen is recreated.
    var savedChoice by rememberSaveable(currentCardIndex, currentCard.question) { mutableStateOf<String?>(null) }
    val selectedChoice = savedChoice?.takeIf { choices?.options?.contains(it) == true }
    Column(modifier = modifier) {
        Text(
            text = stringResource(
                R.string.flashcard_progress,
                currentCardIndex + 1,
                cards.size
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
        LinearProgressIndicator(
            progress = { currentCardIndex.toFloat() / cards.size },
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
        Column(modifier = Modifier.weight(1f).verticalScroll(scrollState).padding(bottom = LocalFloatingBarClearance.current)) {

            if (notice != null) {
                Text(
                    text = notice,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
            }

            FlashcardCard(card = currentCard, isAnswerRevealed = isAnswerRevealed && choices == null)

            if (choices != null) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                FlashcardChoiceList(choices, selectedChoice, confirmed = isAnswerRevealed) { savedChoice = it }
            }

            if (isAnswerRevealed) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))

                if (choices != null) {
                    FlashcardChoiceFeedback(
                        choices, selectedChoice,
                        fullAnswer = currentCard.answer.trim().takeIf { it != choices.options[choices.correctIndex] }
                    )
                } else {
                    Text(
                        text = stringResource(R.string.flashcard_difficulty_help),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (onDeleteCard != null) {
                    TextButton(
                        onClick = onDeleteCard,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text(stringResource(R.string.flashcard_delete))
                    }
                }
            }

        }
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        if (choices != null) {
            FlashcardChoiceActions(choices, selectedChoice, isAnswerRevealed, onRevealAnswer, onRateCard)
        } else if (isAnswerRevealed) {
            FlashcardDifficultyOptions(onRateCard)
        } else {
            PrimaryButton(onClick = onRevealAnswer, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.reveal_flashcard_answer))
            }
        }

    }
}

@Composable
private fun FlashcardCard(card: Flashcard, isAnswerRevealed: Boolean) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.large)
        ) {
            Text(
                text = stringResource(R.string.flashcard_question_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
            Text(
                text = card.question,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (isAnswerRevealed) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
                Text(
                    text = stringResource(R.string.flashcard_answer_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                Text(
                    text = card.answer,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

        }
    }
}

@Composable
private fun FlashcardDifficultyOptions(
    onRateCard: (ReviewDifficulty) -> Unit
) {
    Text(
        text = stringResource(R.string.flashcard_difficulty_prompt),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground
    )
    Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DifficultyButton(
            label = stringResource(R.string.flashcard_again),
            modifier = Modifier.weight(1f),
            onClick = { onRateCard(ReviewDifficulty.AGAIN) }
        )
        DifficultyButton(
            label = stringResource(R.string.flashcard_hard),
            modifier = Modifier.weight(1f),
            onClick = { onRateCard(ReviewDifficulty.HARD) }
        )
        DifficultyButton(
            label = stringResource(R.string.flashcard_easy),
            modifier = Modifier.weight(1f),
            onClick = { onRateCard(ReviewDifficulty.EASY) }
        )
    }
}

@Composable
private fun DifficultyButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

private fun ReviewDifficulty.moreDifficultThan(
    other: ReviewDifficulty
): ReviewDifficulty =
    if (this.ordinal < other.ordinal) this else other
