package com.example.myapplication.feature.study.ui

import com.example.myapplication.ui.design.PrimaryButton
import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardPlannedGeneration
import com.example.myapplication.feature.study.domain.PlannedFlashcards
import com.example.myapplication.ui.theme.spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

@Composable
internal fun FlashcardGenerationContent(
    request: FlashcardGenerationRequest,
    flashcardGenerator: FlashcardGenerator,
    restartOnRecreation: Boolean = true,
    /** Told how a planned generation went, including the parts that could not be made. */
    onPlanned: (PlannedFlashcards) -> Unit = {},
    content: @Composable (List<Flashcard>) -> Unit
) {
    var attempt by rememberSaveable(request, flashcardGenerator) { mutableIntStateOf(0) }
    var startedAttempt by rememberSaveable(request, flashcardGenerator) { mutableIntStateOf(-1) }
    var lastMessage by rememberSaveable(request, flashcardGenerator) { mutableIntStateOf(0) }
    var retryAtMillis by rememberSaveable(request, flashcardGenerator) { mutableLongStateOf(0L) }
    var generation by remember(request, flashcardGenerator, attempt) {
        mutableStateOf<Result<List<Flashcard>>?>(null)
    }
    // The call running in a generation made in parts, as (part, part count).
    var progress by remember(request, flashcardGenerator, attempt) { mutableStateOf<Pair<Int, Int>?>(null) }
    val restoredMessage = remember(request, flashcardGenerator, attempt) {
        if (!restartOnRecreation && startedAttempt == attempt) {
            lastMessage.takeUnless { it == 0 } ?: R.string.flashcards_generation_interrupted
        } else {
            null
        }
    }
    LaunchedEffect(request, flashcardGenerator, attempt) {

        if (restoredMessage != null) return@LaunchedEffect

        startedAttempt = attempt
        lastMessage = 0
        retryAtMillis = 0L
        val planned = FlashcardPlannedGeneration.generate(flashcardGenerator, request) { part, partCount ->
            progress = part to partCount
        }
        this.ensureActive()
        planned.getOrNull()?.let(onPlanned)
        val result = planned.map { it.cards }
        val failure = result.exceptionOrNull() as? FlashcardGenerationFailure
        retryAtMillis = failure?.retryAtMillis ?: 0L
        lastMessage = when {
            result.isFailure -> flashcardGenerationMessage(failure)
            result.getOrNull().isNullOrEmpty() -> R.string.flashcards_generation_empty
            else -> 0
        }
        generation = result
    }

    val result = generation
    val cards = result?.getOrNull()

    when {
        result == null && restoredMessage == null -> Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            val running = progress
            Text(
                if (running == null) {
                    stringResource(R.string.flashcards_generating)
                } else {
                    stringResource(R.string.flashcards_generating_part, running.first, running.second)
                }
            )
        }

        cards.isNullOrEmpty() -> {
            val message = restoredMessage ?: lastMessage
            var waiting by remember(retryAtMillis) {
                mutableStateOf(SystemClock.elapsedRealtime() < retryAtMillis)
            }
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            LaunchedEffect(retryAtMillis, lifecycle) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    delay((retryAtMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                    waiting = false
                }
            }
            Text(
                text = stringResource(message),
                color = if (message == R.string.flashcards_generation_empty) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
            PrimaryButton(onClick = { attempt += 1 }, enabled = !waiting, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.flashcards_retry))
            }
        }

        else -> content(cards)
    }

}

internal fun flashcardGenerationMessage(failure: Throwable?): Int =
    when ((failure as? FlashcardGenerationFailure)?.reason) {
        FlashcardGenerationError.CONNECTION -> R.string.flashcards_generation_connection
        FlashcardGenerationError.QUOTA -> R.string.flashcards_generation_quota
        FlashcardGenerationError.SESSION -> R.string.flashcards_generation_session
        FlashcardGenerationError.NOTION_RECONNECT -> R.string.flashcards_notion_reconnect
        FlashcardGenerationError.NOTION_MISSING -> R.string.flashcards_notion_missing
        else -> R.string.flashcards_generation_error
    }
