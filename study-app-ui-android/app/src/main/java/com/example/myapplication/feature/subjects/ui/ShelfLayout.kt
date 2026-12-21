package com.example.myapplication.feature.subjects.ui

import com.example.myapplication.feature.study.domain.ShelfBook
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.ui.components.BlockBoard
import kotlin.math.ceil
import kotlin.math.sqrt

/** Sizes of a block and of its books, in dp, for a shelf that is not crowded. */
internal data class ShelfView(
    val columns: Int,
    val shelfHeight: Float,
    val bookHeight: Float,
    val heightVariation: Float,
    val bookWidth: Float,
    val widthVariation: Float,
    val fontSize: Float,
    /** Books get smaller to fit a full block, but not narrower than this. */
    val minBookWidth: Float
) {
    fun scaledBy(scale: Float) = this.copy(
        shelfHeight = this.shelfHeight * scale,
        bookHeight = this.bookHeight * scale,
        heightVariation = this.heightVariation * scale,
        bookWidth = this.bookWidth * scale,
        widthVariation = this.widthVariation * scale,
        fontSize = this.fontSize * scale,
        minBookWidth = this.minBookWidth * scale
    )

    companion object {
        val Week = ShelfView(1, 270f, 190f, 34f, 42f, 20f, 16f, minBookWidth = 42f)
        val Month = ShelfView(2, 250f, 176f, 30f, 36f, 16f, 15f, minBookWidth = 26f)
        val ThreeMonths = ShelfView(1, 196f, 138f, 24f, 34f, 16f, 14f, minBookWidth = 15.5f)
        val SixMonths = ShelfView(2, 184f, 128f, 22f, 32f, 10f, 13f, minBookWidth = 15.5f)
        val Year = ShelfView(3, 111f, 80f, 13f, 27f, 7f, 12f, minBookWidth = 15.5f)
    }
}

/** Width, height and text of one book, in dp. */
internal data class BookSize(val width: Float, val height: Float, val fontSize: Float, val maxLines: Int)

/** The same [scale], number of rows and [rowHeight] for every block. [blocks] has the books of each row. */
internal data class ShelfArrangement(
    val scale: Float,
    val rowCount: Int,
    val rowHeight: Float,
    val blocks: List<List<List<ShelfBook>>>
)

/** Chooses how the books fit in a bookcase. The fullest block decides for all, so they can be compared. */
internal object ShelfLayout {
    const val BOOK_GAP = 2f

    private const val MIN_BOOK_HEIGHT = 46f
    private const val SMALL_SCALE = 0.7f
    private const val LONG_TITLE = 13
    private const val FULL_TITLE = 10
    private const val TWO_LINES_WIDTH = 25f

    /** Share of the height variation of each book. It is only for looks. */
    private val heightShares = listOf(0.1f, 0.9f, 0f, 0.5f, 0.8f, 0.3f, 0.05f, 0.7f, 1f, 0.25f, 0.4f, 0f)

    /** Books get smaller until the fullest block fits the shelf. At the smallest size, the shelf grows. */
    fun arrange(blocks: List<List<ShelfBook>>, view: ShelfView, blockWidth: Float): ShelfArrangement {
        val minScale = maxOf(view.minBookWidth / view.bookWidth, MIN_BOOK_HEIGHT / view.bookHeight)
        var percent = 100

        while (true) {
            val scale = percent / 100f
            val rows = blocks.map { this.split(it, view, scale, blockWidth) }
            val rowCount = maxOf(1, rows.maxOfOrNull { it.size } ?: 1)
            val boards = (rowCount - 1) * BlockBoard.value
            val margin = if (scale > SMALL_SCALE) 14f else 8f
            val rowHeight = ceil((view.bookHeight + view.heightVariation) * scale + margin)
            val fits = rowHeight * rowCount + boards <= view.shelfHeight

            if (fits || (percent - 1) / 100f < minScale) {
                val height = if (fits) (view.shelfHeight - boards) / rowCount else rowHeight

                return ShelfArrangement(scale, rowCount, height, rows)
            }

            percent--
        }
    }

    /** The proportion between width and height does not change with the [scale]. */
    fun size(book: ShelfBook, view: ShelfView, scale: Float): BookSize {
        val length = book.subject.length
        val width = this.width(book, view) * scale
        val share = this.heightShares[Math.floorMod(book.key.hashCode(), this.heightShares.size)]
        val variation = if (length > this.FULL_TITLE) maxOf(share, 0.8f) else share
        val height = (view.bookHeight + view.heightVariation * variation) * scale

        if (length > this.LONG_TITLE && width >= this.TWO_LINES_WIDTH) {
            return BookSize(width, height, minOf(view.fontSize - 2, width * 0.36f).coerceAtLeast(9f), maxLines = 2)
        }

        val smallest = if (length <= this.FULL_TITLE) 7f else 8f
        val fitting = ((height - 18) / (length * 0.6f)).coerceAtLeast(smallest)

        return BookSize(width, height, minOf(view.fontSize, width * 0.5f, fitting), maxLines = 1)
    }

    /** More study time makes a thicker book, up to a limit. A long name needs space for two lines. */
    private fun width(book: ShelfBook, view: ShelfView): Float {
        val thickness = minOf(view.widthVariation, sqrt(book.studyMinutes.toFloat()) * view.widthVariation / 20)
        val minimum = if (book.subject.length > this.LONG_TITLE) view.fontSize * 2.5f else 0f

        return maxOf(view.bookWidth + thickness, minimum)
    }

    private fun split(books: List<ShelfBook>, view: ShelfView, scale: Float, blockWidth: Float): List<List<ShelfBook>> =
        StudyShelf.rows(books.map { this.width(it, view) * scale }, blockWidth, this.BOOK_GAP).map(books::slice)
}
