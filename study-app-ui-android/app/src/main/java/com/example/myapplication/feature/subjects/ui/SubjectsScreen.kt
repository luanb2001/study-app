package com.example.myapplication.feature.subjects.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.ShelfBook
import com.example.myapplication.feature.study.domain.ShelfPeriod
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.feature.study.ui.reviewMarker
import com.example.myapplication.feature.study.ui.reviewStatusLabel
import com.example.myapplication.feature.study.ui.studyTimeLabel
import com.example.myapplication.ui.components.BookMarker
import com.example.myapplication.ui.components.BookOpener
import com.example.myapplication.ui.components.BookOpeningHost
import com.example.myapplication.ui.components.BookcaseBoard
import com.example.myapplication.ui.components.BookcaseEdge
import com.example.myapplication.ui.components.Bookshelf
import com.example.myapplication.ui.components.EmptyState
import com.example.myapplication.ui.components.LONG_BOOK_TITLE
import com.example.myapplication.ui.components.MAX_BOOK_FONT_SCALE
import com.example.myapplication.ui.components.TextLink
import com.example.myapplication.ui.components.VerticalBook
import com.example.myapplication.ui.components.openableBook
import com.example.myapplication.ui.theme.spacing
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val MIN_SHELVES = 2
private const val BOOK_GAP = 2
private const val LEANING_SPACE = 44
private const val SHELF_HEIGHT = 240
private const val BOOK_HEIGHT = 174
private const val LONG_TITLE_WIDTH = 46.0
private const val FULL_TITLE = 10
private const val TALL_BOOK = 30
private val ShelfPadding = 7.dp
private val bookHeightVariations = listOf(8, 38, 0, 22, 32, 14, 4, 27, 36, 10, 18, 2)

private val periods = listOf(
    Triple(null, R.string.shelf_show_all, R.string.shelf_in_total),
    Triple(ShelfPeriod.WEEK, R.string.shelf_period_week, R.string.shelf_in_week),
    Triple(ShelfPeriod.MONTH, R.string.shelf_period_month, R.string.shelf_in_month),
    Triple(ShelfPeriod.THREE_MONTHS, R.string.shelf_period_three_months, R.string.shelf_in_three_months),
    Triple(ShelfPeriod.SIX_MONTHS, R.string.shelf_period_six_months, R.string.shelf_in_six_months),
    Triple(ShelfPeriod.YEAR, R.string.shelf_period_year, R.string.shelf_in_year)
)

@Composable
fun SubjectsScreen(
    studyRepository: StudyRepository,
    modifier: Modifier = Modifier,
    onOpenFlashcards: () -> Unit,
    onOpenSubject: (String) -> Unit,
    onRegisterStudy: () -> Unit
) {
    var period by rememberSaveable { mutableStateOf<ShelfPeriod?>(null) }
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    val today = LocalDate.now()
    val studies = studyRepository.all()
    val reviews = studyRepository.reviewSchedules()

    searchQuery?.let { query ->
        SubjectSearch(
            books = StudyShelf.books(studies, reviews, period = null, today),
            query = query,
            today = today,
            onQueryChange = { searchQuery = it },
            onClose = { searchQuery = null },
            onOpenSubject = onOpenSubject,
            modifier = modifier
        )
        return
    }

    val books = StudyShelf.books(studies, reviews, period, today)
    val selected = books.firstOrNull { it.key == selectedKey } ?: books.firstOrNull()

    val opener = remember { BookOpener() }

    BookOpeningHost(
        opener = opener,
        onOpened = { key -> books.firstOrNull { it.key == key }?.let { onOpenSubject(it.subject) } },
        modifier = modifier
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = MaterialTheme.spacing.large)) {
            BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                val bookScale = LocalDensity.current.fontScale.coerceIn(1f, MAX_BOOK_FONT_SCALE)
                val availableWidth = (maxWidth - BookcaseBoard * 2 - ShelfPadding * 2).value.toInt()
                val widths = books.map { (bookWidth(it) * bookScale).roundToInt() }
                val rows = StudyShelf.rows(widths, availableWidth, BOOK_GAP)

                LazyColumn(Modifier.fillMaxWidth()) {
                    item {
                        ShelfHeader(
                            count = books.size,
                            period = period,
                            onPeriodChange = { period = it },
                            onSearch = { searchQuery = "" },
                            onOpenFlashcards = onOpenFlashcards,
                            onRegisterStudy = onRegisterStudy
                        )
                    }

                    if (books.isEmpty()) {
                        item { EmptyState(if (period == null) R.string.subjects_empty else R.string.shelf_period_empty) }
                    }

                    item { BookcaseEdge(top = true) }

                    items(maxOf(rows.size, MIN_SHELVES)) { index ->
                        Bookshelf(
                            hasBoardAbove = index > 0,
                            modifier = Modifier.height((SHELF_HEIGHT * bookScale).dp).padding(horizontal = ShelfPadding)
                        ) {

                            rows.getOrNull(index)?.let { row ->
                                BookRow(
                                    books = books.slice(row),
                                    widths = widths.slice(row),
                                    freeWidth = availableWidth - widths.slice(row).sumOf { it + BOOK_GAP },
                                    bookScale = bookScale,
                                    selected = selected,
                                    today = today,
                                    opener = opener,
                                    onSelect = { selectedKey = it.key },
                                    modifier = Modifier.align(Alignment.BottomStart)
                                )
                            }

                        }
                    }

                    item { BookcaseEdge(top = false) }
                }
            }

            if (selected != null) {
                SelectedBook(
                    book = selected,
                    today = today,
                    onOpen = {

                        if (!opener.open(selected.key, selected.position, selected.subject)) {
                            onOpenSubject(selected.subject)
                        }

                    }
                )
            }

        }
    }
}

/** More study time makes a thicker book, up to a limit. */
private fun bookWidth(book: ShelfBook): Double {
    val width = 34 + minOf(30.0, sqrt(book.studyMinutes.toDouble()))

    return if (book.subject.length > LONG_BOOK_TITLE) maxOf(width, LONG_TITLE_WIDTH) else width
}

@Composable
private fun ShelfHeader(
    count: Int,
    period: ShelfPeriod?,
    onPeriodChange: (ShelfPeriod?) -> Unit,
    onSearch: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onRegisterStudy: () -> Unit
) {
    val periodLabel = periods.first { it.first == period }.third

    Column(Modifier.padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.small)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.shelf_title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = pluralStringResource(R.plurals.shelf_count, count, count, stringResource(periodLabel)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HeaderAction(Icons.Outlined.Style, R.string.flashcards_title, onOpenFlashcards)
            HeaderAction(Icons.Default.Search, R.string.shelf_search, onSearch)
            HeaderAction(Icons.Default.Add, R.string.register_study, onRegisterStudy)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = MaterialTheme.spacing.extraSmall)
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            periods.forEach { (option, label, _) ->
                PeriodOption(label, selected = period == option, onClick = { onPeriodChange(option) })
            }

        }
    }
}

@Composable
private fun HeaderAction(
    icon: ImageVector,
    @StringRes label: Int,
    onClick: () -> Unit
) {
    // The offset lines the last icon up with the page margin.
    IconButton(onClick = onClick, modifier = Modifier.offset(x = 12.dp)) {
        Icon(icon, contentDescription = stringResource(label), tint = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun PeriodOption(@StringRes label: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(label),
            modifier = Modifier
                .background(if (selected) colors.primary else Color.Transparent, MaterialTheme.shapes.extraLarge)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onPrimary else colors.onSurfaceVariant
        )
    }
}

@Composable
private fun BookRow(
    books: List<ShelfBook>,
    widths: List<Int>,
    freeWidth: Int,
    bookScale: Float,
    selected: ShelfBook?,
    today: LocalDate,
    opener: BookOpener,
    onSelect: (ShelfBook) -> Unit,
    modifier: Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BOOK_GAP.dp),
        verticalAlignment = Alignment.Bottom
    ) {

        books.forEachIndexed { index, book ->
            val leans = index > 1 && index == books.lastIndex && freeWidth >= LEANING_SPACE
            VerticalBook(
                position = book.position,
                title = book.subject,
                stage = StudyShelf.stage(book.review),
                marker = reviewMarker(book.review, today),
                description = "${book.subject}. ${bookSummary(book, today)}",
                selected = book.key == selected?.key,
                onClick = { onSelect(book) },
                modifier = Modifier
                    .openableBook(opener, book.key)
                    .leaning(leans)
                    .width(widths[index].dp)
                    .height(bookHeight(book, bookScale))
            )
        }

    }
}

/** The variation is only for looks, but a name that fills the spine gets a taller book. */
private fun bookHeight(book: ShelfBook, bookScale: Float): Dp {
    val variation = bookHeightVariations[Math.floorMod(book.key.hashCode(), bookHeightVariations.size)]
    val minimum = if (book.subject.length > FULL_TITLE) TALL_BOOK else 0

    return ((BOOK_HEIGHT + maxOf(variation, minimum)) * bookScale).dp
}

private fun Modifier.leaning(leans: Boolean): Modifier = if (!leans) this else this
    .padding(start = 22.dp)
    .graphicsLayer {
        rotationZ = -7f
        transformOrigin = TransformOrigin(0f, 1f)
    }

@Composable
private fun bookSummary(book: ShelfBook, today: LocalDate): String = stringResource(
    R.string.shelf_book_summary, studyTimeLabel(book.studyMinutes), reviewStatusLabel(book.review, today)
)

@Composable
private fun SelectedBook(book: ShelfBook, today: LocalDate, onOpen: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookText(book, today, Modifier.weight(1f))
        TextLink(
            label = R.string.shelf_open,
            onClick = onOpen,
            modifier = Modifier.padding(start = MaterialTheme.spacing.medium),
            description = stringResource(R.string.open_subject, book.subject)
        )
    }
}

@Composable
private fun BookText(book: ShelfBook, today: LocalDate, modifier: Modifier = Modifier) {
    val isOverdue = reviewMarker(book.review, today) == BookMarker.OVERDUE

    Column(modifier) {
        Text(
            text = book.subject,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = bookSummary(book, today),
            style = MaterialTheme.typography.bodyMedium,
            color = if (isOverdue) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SubjectSearch(
    books: List<ShelfBook>,
    query: String,
    today: LocalDate,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onOpenSubject: (String) -> Unit,
    modifier: Modifier
) {
    val matches = books
        .filter { it.subject.contains(query.trim(), ignoreCase = true) }
        .sortedBy { it.key }

    BackHandler(onBack = onClose)

    Column(modifier.fillMaxSize().padding(horizontal = MaterialTheme.spacing.large)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.medium),
            placeholder = { Text(stringResource(R.string.subject_search_hint)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.shelf_close_search))
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium
        )
        LazyColumn(Modifier.weight(1f)) {

            if (matches.isEmpty()) {
                item { EmptyState(R.string.shelf_search_empty) }
            }

            items(matches, key = { it.key }) { book ->
                BookText(
                    book,
                    today,
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            onClickLabel = stringResource(R.string.open_subject, book.subject),
                            onClick = { onOpenSubject(book.subject) }
                        )
                        .padding(vertical = MaterialTheme.spacing.medium)
                )
                HorizontalDivider()
            }
        }
    }
}
