package com.example.myapplication.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.R
import com.example.myapplication.ui.theme.BookCloths
import com.example.myapplication.ui.theme.BookGold
import com.example.myapplication.ui.theme.bookshelf

const val BOOK_STAGES = 4

/** Larger text would not fit on a spine. The shelf shows the whole name of the chosen book. */
const val MAX_BOOK_FONT_SCALE = 1.3f

/** Corner radius as a share of the width, so a small book does not look round. */
private const val SPINE_CORNER = 0.065f

private val TallBook = 118.dp

/** Light over a spine, from one edge to the other. The middle stays below 7% white to keep the title readable. */
private val spineLight = arrayOf(
    0f to Color.Black.copy(alpha = 0.34f),
    0.1f to Color.Black.copy(alpha = 0.08f),
    0.3f to Color.White.copy(alpha = 0.06f),
    0.62f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.36f)
)

enum class BookMarker { NONE, DUE, OVERDUE }

/** Books in sequence always have different colours. */
internal fun bookCloth(position: Int): Color = BookCloths[position % BookCloths.size]

/**
 * A book standing on the shelf. Its width and height come from [modifier], and the details follow them, so the same
 * book also works far away. The [fontSize] is chosen to fit the spine and does not change with the system font.
 */
@Composable
fun VerticalBook(
    position: Int,
    title: String,
    fontSize: Dp,
    maxLines: Int,
    marker: BookMarker,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val cloth = bookCloth(position)
    val markerColor = markerColor(marker)
    val selectionColor = MaterialTheme.colorScheme.onBackground
    val textSize = with(LocalDensity.current) { fontSize.toSp() }

    Box(
        modifier = modifier
            .drawBehind {
                val isTall = this.size.height >= TallBook.toPx()
                val corner = CornerRadius(minOf(4.dp.toPx(), this.size.width * SPINE_CORNER))

                this.drawSideShadow(corner)
                this.drawCloth(cloth, Brush.horizontalGradient(*spineLight), corner)
                this.drawBand((if (isTall) 6.dp else 4.dp).toPx())

                if (selected) {
                    this.drawRoundRect(selectionColor, cornerRadius = corner, style = Stroke(2.dp.toPx()))
                }

                if (markerColor != null) {
                    this.drawRibbon(
                        markerColor,
                        Offset(this.size.width - 14.dp.toPx(), -10.dp.toPx()),
                        Size(9.dp.toPx(), 23.dp.toPx())
                    )
                }

            }
            .spinePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Text(
            text = title,
            modifier = Modifier.clearAndSetSemantics {}.readDownwards(),
            color = BookGold,
            fontSize = textSize,
            lineHeight = textSize * 1.15f,
            fontWeight = FontWeight.SemiBold,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The ribbon that marks a book, to explain it next to a text. */
@Composable
fun BookRibbon(marker: BookMarker, modifier: Modifier = Modifier) {
    val color = markerColor(marker) ?: return

    Canvas(modifier.size(width = 9.dp, height = 18.dp)) { this.drawRibbon(color, Offset.Zero, this.size) }
}

/** A book lying on the pile of reviews. */
@Composable
fun HorizontalBook(
    position: Int,
    title: String,
    status: String,
    stage: Int,
    marker: BookMarker,
    onClickLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cloth = bookCloth(position)
    val markerColor = markerColor(marker)
    val stageDescription = stringResource(R.string.book_stage, stage, BOOK_STAGES)

    Row(
        modifier = modifier
            .heightIn(min = 60.dp)
            .drawBehind {

                if (markerColor != null) {
                    this.drawMarker(
                        markerColor,
                        Offset(this.size.width - 1.dp.toPx(), (this.size.height - 13.dp.toPx()) / 2),
                        Size(12.dp.toPx(), 13.dp.toPx())
                    )
                }

                this.drawContactShadow()
                this.drawCloth(cloth, Brush.verticalGradient(*spineLight))
            }
            .clickable(enabled = enabled, onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
                color = BookGold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = status, style = MaterialTheme.typography.bodySmall, color = BookGold)
        }
        Spacer(Modifier.width(10.dp))
        Row(
            modifier = Modifier.semantics { contentDescription = stageDescription },
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {

            for (position in 1..BOOK_STAGES) {
                StageDot(filled = position <= stage, modifier = Modifier.size(6.dp))
            }

        }
    }
}

@Composable
private fun StageDot(filled: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        if (filled) {
            this.drawCircle(BookGold)
        } else {
            this.drawCircle(
                BookGold.copy(alpha = 0.7f),
                radius = this.size.minDimension / 2 - 0.5.dp.toPx(),
                style = Stroke(1.dp.toPx())
            )
        }
    }
}

@Composable
private fun markerColor(marker: BookMarker): Color? = when (marker) {
    BookMarker.NONE -> null
    BookMarker.DUE -> MaterialTheme.bookshelf.marker
    BookMarker.OVERDUE -> MaterialTheme.colorScheme.tertiary
}

private fun DrawScope.drawMarker(color: Color, topLeft: Offset, size: Size) =
    this.drawRoundRect(color, topLeft, size, CornerRadius(2.dp.toPx()))

/** A ribbon with a notch at its end. */
private fun DrawScope.drawRibbon(color: Color, topLeft: Offset, size: Size) {
    val ribbon = Path().apply {
        moveTo(topLeft.x, topLeft.y)
        lineTo(topLeft.x + size.width, topLeft.y)
        lineTo(topLeft.x + size.width, topLeft.y + size.height)
        lineTo(topLeft.x + size.width / 2, topLeft.y + size.height * 0.78f)
        lineTo(topLeft.x, topLeft.y + size.height)
        close()
    }
    this.drawPath(ribbon, color)
}

/** Two gold lines across the top of the spine. */
private fun DrawScope.drawBand(top: Float) {
    val inset = minOf(6.dp.toPx(), this.size.width * 0.12f)

    for (y in listOf(top, top + 3.dp.toPx())) {
        this.drawLine(
            BookGold.copy(alpha = 0.5f), Offset(inset, y), Offset(this.size.width - inset, y), strokeWidth = 1.dp.toPx()
        )
    }

}

/** What a standing book casts to its right, on the back of the shelf. The overlap makes a soft edge. */
private fun DrawScope.drawSideShadow(corner: CornerRadius) {
    val reach = minOf(2.dp.toPx(), this.size.width * 0.05f)

    for (step in 1..4) {
        val offset = step * reach
        this.drawRoundRect(
            Color.Black.copy(alpha = 0.07f),
            Offset(offset, offset),
            Size(this.size.width, this.size.height - offset),
            corner
        )
    }

}

/** Darkens the gap below a lying book. */
private fun DrawScope.drawContactShadow() = this.drawRoundRect(
    Color.Black.copy(alpha = 0.28f),
    Offset(3.dp.toPx(), 4.dp.toPx()),
    Size(this.size.width - 2.dp.toPx(), this.size.height - 2.dp.toPx()),
    CornerRadius(4.dp.toPx())
)

internal fun DrawScope.drawCloth(color: Color, light: Brush, corner: CornerRadius = CornerRadius(4.dp.toPx())) {
    this.drawRoundRect(color, cornerRadius = corner)
    val thread = 1.dp.toPx()
    val step = 3.dp.toPx()
    var y = step

    while (y < this.size.height - thread) {
        this.drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(this.size.width, y), thread)
        y += step
    }

    var x = step

    while (x < this.size.width - thread) {
        this.drawLine(Color.Black.copy(alpha = 0.1f), Offset(x, 0f), Offset(x, this.size.height), thread)
        x += step
    }

    this.drawRoundRect(light, cornerRadius = corner)
}

/** Keeps the title below the band. A lower book has less space around it. */
private fun Modifier.spinePadding(): Modifier = this.layout { measurable, constraints ->
    val isTall = constraints.maxHeight >= TallBook.roundToPx()
    val top = (if (isTall) 14.dp else 10.dp).roundToPx()
    val bottom = (if (isTall) 9.dp else 4.dp).roundToPx()
    val placeable = measurable.measure(
        Constraints.fixed(constraints.maxWidth, (constraints.maxHeight - top - bottom).coerceAtLeast(0))
    )

    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, top) }
}

/** Turns the text a quarter clockwise, and measures it with the available height as its line width. */
private fun Modifier.readDownwards(): Modifier = this.layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxWidth = constraints.maxHeight, maxHeight = constraints.maxWidth))

    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2
        ) { rotationZ = 90f }
    }
}
