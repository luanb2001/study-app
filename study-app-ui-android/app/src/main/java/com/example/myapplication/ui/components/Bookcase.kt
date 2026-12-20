package com.example.myapplication.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.bookshelf

/** Thickness of the wood. Each shelf draws its sides, so a long bookcase can be built row by row. */
val BookcaseBoard = 9.dp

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
                val top = if (hasBoardAbove) board else 0f
                val innerWidth = this.size.width - board * 2

                this.drawRect(colors.frame)
                this.drawRect(colors.divider, Offset(board, 0f), Size(innerWidth, top))
                this.drawRect(colors.back, Offset(board, top), Size(innerWidth, this.size.height - top))

                val shadow = 10.dp.toPx()
                this.drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent), startY = top, endY = top + shadow
                    ),
                    Offset(board, top),
                    Size(innerWidth, shadow)
                )

                if (hasBoardAbove) {
                    this.drawRect(Color.White.copy(alpha = 0.22f), Offset(board, 0f), Size(innerWidth, 1.dp.toPx()))
                }

                val base = 8.dp.toPx()
                this.drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f)),
                        startY = this.size.height - base,
                        endY = this.size.height
                    ),
                    Offset(board, this.size.height - base),
                    Size(innerWidth, base)
                )
            }
            .padding(start = BookcaseBoard, end = BookcaseBoard, top = if (hasBoardAbove) BookcaseBoard else 0.dp)
            .then(modifier),
        content = content
    )
}
