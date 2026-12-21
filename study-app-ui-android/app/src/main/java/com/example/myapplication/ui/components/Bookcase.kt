package com.example.myapplication.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.BookshelfColors
import com.example.myapplication.ui.theme.bookshelf

/** Thickness of the wood. Each shelf draws its sides, so a long bookcase can be built row by row. */
val BookcaseBoard = 9.dp

/** Space between two blocks of a [BookcaseRow]. */
val BlockDivider = 7.dp

/** Thickness of the board between two rows of books in the same block. */
val BlockBoard = 4.dp

private val BookcaseCorner = 10.dp

/** The top or bottom board of the bookcase. */
@Composable
fun BookcaseEdge(top: Boolean) {
    val shape = if (top) {
        RoundedCornerShape(topStart = BookcaseCorner, topEnd = BookcaseCorner)
    } else {
        RoundedCornerShape(bottomStart = BookcaseCorner, bottomEnd = BookcaseCorner)
    }
    Box(Modifier.fillMaxWidth().height(BookcaseBoard).background(MaterialTheme.bookshelf.frame, shape))
}

/** The space between two boards. [hasBoardAbove] adds the board that separates it from the previous shelf. */
@Composable
fun Bookshelf(
    hasBoardAbove: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.bookshelf

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val board = BookcaseBoard.toPx()
                this.drawRect(colors.frame)
                this.drawShelf(colors, board, this.size.width - board * 2, if (hasBoardAbove) board else 0f)
            }
            .padding(start = BookcaseBoard, end = BookcaseBoard, top = if (hasBoardAbove) BookcaseBoard else 0.dp)
            .then(modifier),
        content = content
    )
}

/**
 * A row of blocks of the same width, separated by vertical boards. Each block ends in a [BlockLabel], which is the
 * board the books stand on. The bookcase ends in the row marked as [isLast].
 */
@Composable
fun BookcaseRow(isLast: Boolean, content: @Composable RowScope.() -> Unit) {
    val colors = MaterialTheme.bookshelf
    val shape = if (isLast) {
        RoundedCornerShape(bottomStart = BookcaseCorner, bottomEnd = BookcaseCorner)
    } else {
        RectangleShape
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.frame, shape)
            .padding(horizontal = BookcaseBoard)
            .background(colors.divider, shape),
        horizontalArrangement = Arrangement.spacedBy(BlockDivider),
        content = content
    )
}

/** One row of books inside a block. [hasBoardAbove] adds a thin board to the [height], for a row below another. */
@Composable
fun BlockShelf(hasBoardAbove: Boolean, height: Dp, content: @Composable BoxScope.() -> Unit) {
    val colors = MaterialTheme.bookshelf
    val board = if (hasBoardAbove) BlockBoard else 0.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height + board)
            .drawBehind { this.drawShelf(colors, left = 0f, width = this.size.width, top = board.toPx()) },
        content = content
    )
}

/** The date engraved in the wood below a block. */
@Composable
fun BlockLabel(text: String, isLastRow: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.bookshelf
    val density = LocalDensity.current

    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_BOOK_FONT_SCALE))
    ) {
        Text(
            text = text,
            modifier = modifier
                .fillMaxWidth()
                .background(if (isLastRow) colors.frame else colors.divider)
                .drawBehind { this.drawBoardLight(left = 0f, width = this.size.width) }
                .padding(horizontal = 2.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.engraving,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The back of a shelf, below a board that is [top] pixels thick, with the shadows of the boards around it. */
private fun DrawScope.drawShelf(colors: BookshelfColors, left: Float, width: Float, top: Float) {
    this.drawRect(colors.divider, Offset(left, 0f), Size(width, top))
    this.drawRect(colors.back, Offset(left, top), Size(width, this.size.height - top))

    val shadow = 10.dp.toPx()
    this.drawRect(
        Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent), startY = top, endY = top + shadow
        ),
        Offset(left, top),
        Size(width, shadow)
    )

    if (top > 0f) {
        this.drawBoardLight(left, width)
    }

    val base = 8.dp.toPx()
    this.drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f)),
            startY = this.size.height - base,
            endY = this.size.height
        ),
        Offset(left, this.size.height - base),
        Size(width, base)
    )
}

private fun DrawScope.drawBoardLight(left: Float, width: Float) =
    this.drawRect(Color.White.copy(alpha = 0.22f), Offset(left, 0f), Size(width, 1.dp.toPx()))
