package com.example.myapplication.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.R
import com.example.myapplication.ui.theme.BookCloths
import com.example.myapplication.ui.theme.BookGold
import com.example.myapplication.ui.theme.bookshelf

const val BOOK_STAGES = 4

/** Larger text would not fit on a spine. The shelf shows the whole name below the books. */
const val MAX_BOOK_FONT_SCALE = 1.3f

/** Titles longer than this need two lines on a vertical spine. */
const val LONG_BOOK_TITLE = 14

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

/** A book standing on the shelf. Its width and height come from [modifier]. */
@Composable
fun VerticalBook(
    position: Int,
    title: String,
    stage: Int,
    marker: BookMarker,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cloth = bookCloth(position)
    val markerColor = markerColor(marker)
    val selectionColor = MaterialTheme.colorScheme.onBackground
    val density = LocalDensity.current

    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_BOOK_FONT_SCALE))
    ) {
        Column(
            modifier = modifier
                .drawBehind {

                    if (markerColor != null) {
                        this.drawMarker(
                            markerColor, Offset(this.size.width - 16.dp.toPx(), -11.dp.toPx()), Size(9.dp.toPx(), 12.dp.toPx())
                        )
                    }

                    this.drawSideShadow()
                    this.drawCloth(cloth, Brush.horizontalGradient(*spineLight))
                    this.drawBand(6.dp.toPx())

                    if (selected) {
                        this.drawRoundRect(
                            selectionColor, cornerRadius = CornerRadius(4.dp.toPx()), style = Stroke(2.dp.toPx())
                        )
                    }

                }
                .selectable(selected = selected, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(top = 16.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clearAndSetSemantics {}
                    .readDownwards(),
                color = BookGold,
                fontSize = if (title.length > LONG_BOOK_TITLE) 13.sp else 15.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = if (title.length > LONG_BOOK_TITLE) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 7.dp).heightIn(min = 1.dp)) {
                    this.drawLine(
                        BookGold.copy(alpha = 0.5f), Offset.Zero, Offset(this.size.width, 0f), strokeWidth = 1.dp.toPx()
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {

                    for (position in BOOK_STAGES downTo 1) {
                        StageDot(filled = position <= stage, modifier = Modifier.size(6.dp))
                    }

                }
            }
        }
    }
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

/** Two gold lines across the top of the spine. */
private fun DrawScope.drawBand(top: Float) {
    val inset = 7.dp.toPx()

    for (y in listOf(top, top + 3.dp.toPx())) {
        this.drawLine(
            BookGold.copy(alpha = 0.5f), Offset(inset, y), Offset(this.size.width - inset, y), strokeWidth = 1.dp.toPx()
        )
    }

}

/** What a standing book casts to its right, on the back of the shelf. The overlap makes a soft edge. */
private fun DrawScope.drawSideShadow() {

    for (step in 1..4) {
        val offset = (step * 2).dp.toPx()
        this.drawRoundRect(
            Color.Black.copy(alpha = 0.07f),
            Offset(offset, offset),
            Size(this.size.width, this.size.height - offset),
            CornerRadius(4.dp.toPx())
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

internal fun DrawScope.drawCloth(color: Color, light: Brush) {
    val corner = CornerRadius(4.dp.toPx())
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
