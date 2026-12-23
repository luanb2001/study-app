package com.example.myapplication.feature.study.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.NotionAuthorizationStatus
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val AUTHORIZATION_POLL_MILLIS = 3_000L

/** Connecting a Notion account: the browser opens and the app waits for the answer of the authorization. */
internal class NotionAuthorizationFlow(
    private val starting: () -> Boolean,
    private val waitingState: () -> String?,
    private val onStart: () -> Unit,
    private val onStop: () -> Unit
) {
    /** Asking the server where to authorize. */
    val busy: Boolean get() = this.starting()

    /** Waiting for the person to authorize in the browser. */
    val waiting: Boolean get() = this.waitingState() != null

    fun start() = this.onStart()

    fun stop() = this.onStop()
}

/**
 * [onConnected] receives the new connection; [onError] a message resource, or 0 to clear it. Polling pauses while
 * the browser is in front and resumes when the person returns.
 */
@Composable
internal fun rememberNotionAuthorization(
    notionPageSourceProvider: NotionPageSourceProvider,
    onConnected: (String?) -> Unit,
    onError: (Int) -> Unit
): NotionAuthorizationFlow {
    var pendingState by rememberSaveable { mutableStateOf<String?>(null) }
    var starting by rememberSaveable { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val connected by rememberUpdatedState(onConnected)
    val failed by rememberUpdatedState(onError)

    LaunchedEffect(pendingState) {
        val state = pendingState ?: return@LaunchedEffect

        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {

            while (pendingState == state) {
                val result = notionPageSourceProvider.notionAuthorization(state)
                val authorization = result.getOrNull()
                val offline = (result.exceptionOrNull() as? FlashcardGenerationFailure)?.reason ==
                    FlashcardGenerationError.CONNECTION

                if (offline || authorization?.status == NotionAuthorizationStatus.PENDING) {
                    delay(AUTHORIZATION_POLL_MILLIS)
                    continue
                }

                when (authorization?.status) {
                    NotionAuthorizationStatus.CONNECTED -> {
                        failed(0)
                        connected(authorization.connectionId)
                    }

                    NotionAuthorizationStatus.CANCELLED -> failed(R.string.flashcards_notion_cancelled)
                    NotionAuthorizationStatus.EXPIRED -> failed(R.string.flashcards_notion_expired)
                    NotionAuthorizationStatus.FAILED -> failed(R.string.flashcards_notion_connect_failed)
                    else -> failed(notionErrorMessage(result.exceptionOrNull()))
                }

                pendingState = null
            }

        }
    }

    return NotionAuthorizationFlow(
        starting = { starting },
        waitingState = { pendingState },
        onStart = {
            starting = true
            failed(0)
            coroutineScope.launch {
                notionPageSourceProvider.startNotionAuthorization()
                    .onSuccess { authorization ->
                        try {
                            uriHandler.openUri(authorization.url)
                            pendingState = authorization.state
                        } catch (_: RuntimeException) {
                            failed(R.string.flashcards_notion_no_browser)
                        }
                    }
                    .onFailure { failed(notionErrorMessage(it)) }
                starting = false
            }
        },
        onStop = { pendingState = null }
    )
}

internal fun notionErrorMessage(failure: Throwable?): Int =
    when ((failure as? FlashcardGenerationFailure)?.reason) {
        FlashcardGenerationError.CONNECTION -> R.string.flashcards_generation_connection
        FlashcardGenerationError.SESSION -> R.string.flashcards_notion_session
        FlashcardGenerationError.NOTION_RECONNECT -> R.string.flashcards_notion_reconnect
        FlashcardGenerationError.NOTION_MISSING -> R.string.flashcards_notion_missing
        else -> R.string.flashcards_notion_unavailable
    }

/** True when [failure] means there is no network. */
internal fun isNotionOffline(failure: Throwable?): Boolean =
    (failure as? FlashcardGenerationFailure)?.reason == FlashcardGenerationError.CONNECTION
