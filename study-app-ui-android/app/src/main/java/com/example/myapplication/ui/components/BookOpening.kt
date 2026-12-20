package com.example.myapplication.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.myapplication.ui.theme.BookGold
import com.example.myapplication.ui.theme.bookshelf
import kotlin.math.roundToInt

private const val OPENING_MILLIS = 650

/** Share of the animation in which the book leaves the pile. The cover opens in the rest of it. */
private const val LIFT_END = 0.42f
private const val COVER_WIDTH = 0.5f
private const val COVER_RATIO = 1.4f

private val coverLight = arrayOf(
    0f to Color.Black.copy(alpha = 0.34f),
    0.05f to Color.Black.copy(alpha = 0.06f),
    0.08f to Color.Black.copy(alpha = 0.26f),
    0.12f to Color.Transparent,
    0.5f to Color.White.copy(alpha = 0.05f),
    1f to Color.Black.copy(alpha = 0.14f)
)

/** Knows where each book is on the screen and which one is opening. */
@Stable
class BookOpener {
    private var container: LayoutCoordinates? = null
    private val books = mutableMapOf<String, LayoutCoordinates>()

    internal var openingBook by mutableStateOf<OpeningBook?>(null)
        private set

    fun isOpening(key: String): Boolean = this.openingBook?.key == key

    /** Returns false when the book is not on the screen, so there is nothing to animate. */
    fun open(key: String, position: Int, title: String): Boolean {

        if (this.openingBook != null) return true

        val bounds = this.boundsOf(key) ?: return false
        this.openingBook = OpeningBook(key, position, title, bounds)

        return true
    }

    internal fun close() {
        this.openingBook = null
    }

    internal fun placeContainer(coordinates: LayoutCoordinates) {
        this.container = coordinates
    }

    internal fun placeBook(key: String, coordinates: LayoutCoordinates) {
        this.books[key] = coordinates
    }

    private fun boundsOf(key: String): Rect? {
        val container = this.container?.takeIf { it.isAttached } ?: return null
        val book = this.books[key]?.takeIf { it.isAttached } ?: return null

        return container.localBoundingBoxOf(book, clipBounds = false)
    }
}

internal data class OpeningBook(val key: String, val position: Int, val title: String, val bounds: Rect)

/** Marks a book that [opener] can open. The book leaves its place while it opens. */
fun Modifier.openableBook(opener: BookOpener, key: String): Modifier = this
    .onGloballyPositioned { opener.placeBook(key, it) }
    .graphicsLayer { alpha = if (opener.isOpening(key)) 0f else 1f }

/** Shows [content], and over it the book being opened. [onOpened] receives the key of the book. */
@Composable
fun BookOpeningHost(
    opener: BookOpener,
    onOpened: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    // The page stays while the next screen fades in, and goes away if the user comes back before this one is gone.
    LifecycleResumeEffect(opener) {
        opener.close()
        onPauseOrDispose {}
    }

    BackHandler(enabled = opener.openingBook != null) { opener.close() }

    Box(modifier.fillMaxSize().onGloballyPositioned(opener::placeContainer)) {
        content()

        opener.openingBook?.let { book ->
            BookOpening(book.position, book.title, book.bounds, onOpened = { onOpened(book.key) })
        }

    }
}

/**
 * A book leaves the place [from], in pixels of this component, opens its cover, and its page fills the space.
 * It ends in the colour of the next screen. With system animations off, [onOpened] is called at once.
 */
@Composable
private fun BookOpening(position: Int, title: String, from: Rect, onOpened: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val currentOnOpened by rememberUpdatedState(onOpened)
    val cloth = bookCloth(position)
    val paper = MaterialTheme.bookshelf.back
    val background = MaterialTheme.colorScheme.background

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(OPENING_MILLIS, easing = LinearEasing))
        currentOnOpened()
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures {} }
            .clearAndSetSemantics {}
    ) {
        Box(
            Modifier
                .followBook(from) { progress.value }
                .drawBehind {
                    val opening = openShare(progress.value)

                    if (opening > 0f) {
                        val corner = CornerRadius(4.dp.toPx() * (1 - opening))
                        this.drawRoundRect(lerp(paper, background, opening * opening), cornerRadius = corner)
                    }

                }
        )
        Box(
            modifier = Modifier
                .followBook(from) { progress.value }
                .graphicsLayer {
                    val opening = openShare(progress.value)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    cameraDistance = 48f * density
                    rotationY = -100f * opening
                    alpha = if (rotationY <= -90f) 0f else 1f
                }
                .drawBehind { this.drawCloth(cloth, Brush.horizontalGradient(*coverLight)) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .graphicsLayer { alpha = ((progress.value / LIFT_END - 0.5f) * 2).coerceIn(0f, 1f) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = BookGold,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun liftShare(progress: Float): Float =
    FastOutSlowInEasing.transform((progress / LIFT_END).coerceIn(0f, 1f))

/** Speeds up to the end, so the empty page is not held on the screen. */
private fun openShare(progress: Float): Float =
    FastOutLinearInEasing.transform(((progress - LIFT_END) / (1 - LIFT_END)).coerceIn(0f, 1f))

/** Takes the size and place of the book in each moment: on the pile, closed in the middle, and over everything. */
private fun Modifier.followBook(from: Rect, progress: () -> Float): Modifier = this.layout { measurable, constraints ->
    val space = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
    val coverHeight = minOf(space.width * COVER_WIDTH * COVER_RATIO, space.height * 0.8f)
    val cover = Size(coverHeight / COVER_RATIO, coverHeight)
    val middle = Rect(Offset((space.width - cover.width) / 2, (space.height - cover.height) / 2), cover)
    val bounds = lerp(lerp(from, middle, liftShare(progress())), Rect(Offset.Zero, space), openShare(progress()))
    val placeable = measurable.measure(
        Constraints.fixed(bounds.width.roundToInt().coerceAtLeast(0), bounds.height.roundToInt().coerceAtLeast(0))
    )

    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place(bounds.left.roundToInt(), bounds.top.roundToInt())
    }
}
