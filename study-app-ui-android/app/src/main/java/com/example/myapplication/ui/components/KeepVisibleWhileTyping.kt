package com.example.myapplication.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private const val KEYBOARD_SETTLE_MILLIS = 120L
private val SPACE_BELOW_FIELD = 32.dp

/**
 * Scrolls the field back into view once the keyboard finishes opening. Without it,
 * a field near the end of a form stays under the keyboard: the form only shrinks
 * after the field already asked to be shown.
 *
 * The screen must scroll and apply `imePadding()`.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.keepVisibleWhileTyping(): Modifier = composed {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val belowField = with(density) { SPACE_BELOW_FIELD.toPx() }

    LaunchedEffect(focused) {

        if (!focused) return@LaunchedEffect

        snapshotFlow { keyboard.getBottom(density) }.collectLatest { keyboardHeight ->

            if (keyboardHeight > 0) {
                delay(KEYBOARD_SETTLE_MILLIS)
                // Leaves room below the field for its supporting text.
                bringIntoViewRequester.bringIntoView(
                    Rect(0f, 0f, fieldSize.width.toFloat(), fieldSize.height + belowField)
                )
            }

        }
    }

    this
        .onSizeChanged { fieldSize = it }
        .bringIntoViewRequester(bringIntoViewRequester)
        .onFocusEvent { state -> focused = state.isFocused }
}
