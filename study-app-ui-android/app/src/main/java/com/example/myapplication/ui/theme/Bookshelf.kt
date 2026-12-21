package com.example.myapplication.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class BookshelfColors(
    val frame: Color,
    val divider: Color,
    val back: Color,
    val marker: Color,
    val engraving: Color
)

internal val LightBookshelf = BookshelfColors(
    frame = Color(0xFFC8A67C),
    divider = Color(0xFFDCC09C),
    back = Color(0xFFECDFCB),
    marker = Color(0xFF2B3036),
    engraving = Color(0xFF4A3318)
)

internal val DarkBookshelf = BookshelfColors(
    frame = Color(0xFF4A3A2C),
    divider = Color(0xFF5F4C3B),
    back = Color(0xFF1D1814),
    marker = Color(0xFFF3ECD9),
    engraving = Color(0xFFEAD9BB)
)

/** Cover colours are the same in both themes. Each one keeps at least 5:1 contrast with [BookGold]. */
val BookCloths = listOf(
    Color(0xFF34557F),
    Color(0xFF2F5D4C),
    Color(0xFF7A3347),
    Color(0xFF774C17),
    Color(0xFF3F4650)
)
val BookGold = Color(0xFFF1DCAA)

val LocalBookshelfColors = staticCompositionLocalOf { LightBookshelf }

val MaterialTheme.bookshelf: BookshelfColors
    @Composable
    @ReadOnlyComposable
    get() = LocalBookshelfColors.current
