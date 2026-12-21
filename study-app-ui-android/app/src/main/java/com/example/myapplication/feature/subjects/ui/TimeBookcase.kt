package com.example.myapplication.feature.subjects.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.ShelfBlock
import com.example.myapplication.feature.study.domain.ShelfBook
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.ui.reviewMarker
import com.example.myapplication.ui.components.BlockDivider
import com.example.myapplication.ui.components.BlockLabel
import com.example.myapplication.ui.components.BlockShelf
import com.example.myapplication.ui.components.BookMarker
import com.example.myapplication.ui.components.BookOpener
import com.example.myapplication.ui.components.BookRibbon
import com.example.myapplication.ui.components.BookcaseBoard
import com.example.myapplication.ui.components.BookcaseRow
import com.example.myapplication.ui.components.VerticalBook
import com.example.myapplication.ui.components.openableBook
import com.example.myapplication.ui.theme.spacing
import java.time.LocalDate

private val BlockPadding = 4.dp

/** A bookcase ready to be shown: its blocks, the sizes of its books and where they fit. */
internal class Bookcase(val blocks: List<ShelfBlock>, val view: ShelfView, val arrangement: ShelfArrangement) {
    val rowCount = (this.blocks.size + this.view.columns - 1) / this.view.columns

    companion object {
        fun of(blocks: List<ShelfBlock>, view: ShelfView, width: Dp): Bookcase {
            val inner = width - BookcaseBoard * 2 - BlockDivider * (view.columns - 1)
            val blockWidth = inner / view.columns - BlockPadding * 2

            return Bookcase(blocks, view, ShelfLayout.arrange(blocks.map { it.books }, view, blockWidth.value))
        }
    }
}

/** The same subject can be in many blocks, so a book is found by its subject and by the start of its block. */
internal fun bookId(block: ShelfBlock, book: ShelfBook): String = "${block.start}/${book.key}"

@Composable
internal fun BookcaseTitle(title: String) {
    Text(
        text = title,
        modifier = Modifier
            .padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.small)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground
    )
}

/** Explains the ribbons. It is empty when there is nothing to review. */
@Composable
internal fun RibbonLegend(blocks: List<ShelfBlock>, today: LocalDate) {
    val markers = blocks.flatMap { it.books }.distinctBy { it.key }.map { reviewMarker(it.review, today) }
    val due = markers.count { it == BookMarker.DUE }
    val overdue = markers.count { it == BookMarker.OVERDUE }

    if (due + overdue == 0) return

    FlowRow(
        modifier = Modifier.padding(bottom = MaterialTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        if (due > 0) {
            RibbonText(BookMarker.DUE, pluralStringResource(R.plurals.shelf_due_today, due, due))
        }

        if (overdue > 0) {
            RibbonText(BookMarker.OVERDUE, pluralStringResource(R.plurals.shelf_overdue, overdue, overdue))
        }

    }
}

@Composable
private fun RibbonText(marker: BookMarker, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookRibbon(marker)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

/** One row of months. Any point of a month with books calls [onOpenMonth], with the place to zoom from. */
@Composable
internal fun MonthRow(bookcase: Bookcase, row: Int, onOpenMonth: (ShelfBlock, Offset) -> Unit) {
    val columns = bookcase.view.columns
    val isLast = row == bookcase.rowCount - 1

    BookcaseRow(isLast) {

        for (column in 0 until columns) {
            val index = row * columns + column
            val block = bookcase.blocks[index]
            val origin = Offset((column + 0.5f) / columns, (row + 0.5f) / bookcase.rowCount)

            Column(Modifier.weight(1f).monthAction(block) { onOpenMonth(block, origin) }) {
                BlockRows(bookcase, index) { book, size ->
                    VerticalBook(
                        position = book.position,
                        title = book.subject,
                        fontSize = size.fontSize.dp,
                        maxLines = size.maxLines,
                        marker = BookMarker.NONE,
                        selected = false,
                        modifier = Modifier.width(size.width.dp).height(size.height.dp)
                    )
                }
                BlockLabel(blockLabel(block), isLast, Modifier.clearAndSetSemantics {})
            }
        }

    }
}

@Composable
private fun Modifier.monthAction(block: ShelfBlock, onOpen: () -> Unit): Modifier {
    val description = blockDescription(block)
    val action = if (block.books.isEmpty()) {
        Modifier
    } else {
        Modifier.clickable(onClickLabel = stringResource(R.string.shelf_open_month), onClick = onOpen)
    }

    return this.then(action).semantics(mergeDescendants = true) { contentDescription = description }
}

/** One row of weeks, with books that can be chosen. The ribbon goes only on the newest book of each subject. */
@Composable
internal fun WeekRow(
    bookcase: Bookcase,
    row: Int,
    selectedId: String?,
    today: LocalDate,
    opener: BookOpener,
    onSelect: (String) -> Unit
) {
    val columns = bookcase.view.columns
    val isLast = row == bookcase.rowCount - 1
    val pending = StudyShelf.pendingReviews(bookcase.blocks, today)

    BookcaseRow(isLast) {

        for (column in 0 until columns) {
            val index = row * columns + column
            val block = bookcase.blocks[index]
            val description = blockDescription(block)

            Column(Modifier.weight(1f)) {
                BlockRows(bookcase, index) { book, size ->
                    val id = bookId(block, book)
                    val bookDescription = "${book.subject}. ${bookSummary(book, today)}"

                    VerticalBook(
                        position = book.position,
                        title = book.subject,
                        fontSize = size.fontSize.dp,
                        maxLines = size.maxLines,
                        marker = if (pending[book.key] == block) reviewMarker(book.review, today) else BookMarker.NONE,
                        selected = id == selectedId,
                        modifier = Modifier
                            .openableBook(opener, id)
                            .width(size.width.dp)
                            .height(size.height.dp)
                            .selectable(selected = id == selectedId, onClick = { onSelect(id) })
                            .semantics { contentDescription = bookDescription }
                    )
                }
                BlockLabel(blockLabel(block), isLast, Modifier.semantics { contentDescription = description })
            }
        }

    }
}

/** The shelves of one block. Books fill the first one, and the others stay empty when there is nothing left. */
@Composable
private fun ColumnScope.BlockRows(
    bookcase: Bookcase,
    index: Int,
    book: @Composable (ShelfBook, BookSize) -> Unit
) {
    val arrangement = bookcase.arrangement
    val rows = arrangement.blocks[index]

    repeat(arrangement.rowCount) { row ->
        BlockShelf(hasBoardAbove = row > 0, height = arrangement.rowHeight.dp) {
            BookRow(rows.getOrNull(row).orEmpty(), bookcase, book)
        }
    }

}

@Composable
private fun BoxScope.BookRow(
    books: List<ShelfBook>,
    bookcase: Bookcase,
    book: @Composable (ShelfBook, BookSize) -> Unit
) {
    Row(
        modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = BlockPadding),
        horizontalArrangement = Arrangement.spacedBy(ShelfLayout.BOOK_GAP.dp),
        verticalAlignment = Alignment.Bottom
    ) {

        books.forEach { book(it, ShelfLayout.size(it, bookcase.view, bookcase.arrangement.scale)) }

    }
}
