package com.example.myapplication.feature.subjects.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.ShelfBlock
import com.example.myapplication.feature.study.domain.ShelfBook
import com.example.myapplication.feature.study.domain.ShelfPeriod
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.feature.study.ui.reviewMarker
import com.example.myapplication.ui.components.BookMarker
import com.example.myapplication.ui.components.BookOpener
import com.example.myapplication.ui.components.BookOpeningHost
import com.example.myapplication.ui.components.BookcaseEdge
import com.example.myapplication.ui.components.EmptyState
import com.example.myapplication.ui.components.MAX_BOOK_FONT_SCALE
import com.example.myapplication.ui.components.TextLink
import com.example.myapplication.ui.theme.spacing
import java.time.LocalDate
import java.time.YearMonth

private const val ZOOM_MILLIS = 320
private const val ZOOM_START = 0.45f

private val periods = listOf(
    ShelfPeriod.ALL to R.string.shelf_show_all,
    ShelfPeriod.WEEK to R.string.shelf_period_week,
    ShelfPeriod.MONTH to R.string.shelf_period_month,
    ShelfPeriod.THREE_MONTHS to R.string.shelf_period_three_months,
    ShelfPeriod.SIX_MONTHS to R.string.shelf_period_six_months,
    ShelfPeriod.YEAR to R.string.shelf_period_year
)

@Composable
fun SubjectsScreen(
    studyRepository: StudyRepository,
    modifier: Modifier = Modifier,
    onOpenFlashcards: () -> Unit,
    onOpenSubject: (String) -> Unit,
    onRegisterStudy: () -> Unit
) {
    var period by rememberSaveable { mutableStateOf(ShelfPeriod.ALL) }
    var openedMonth by rememberSaveable { mutableStateOf<YearMonth?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var zoomOrigin by remember { mutableStateOf<Offset?>(null) }
    val periodListState = rememberLazyListState()
    val periodScrollState = rememberScrollState()
    val today = LocalDate.now()
    val studies = studyRepository.all()
    val reviews = studyRepository.reviewSchedules()

    searchQuery?.let { query ->
        SubjectSearch(
            books = StudyShelf.subjects(studies, reviews),
            query = query,
            today = today,
            onQueryChange = { searchQuery = it },
            onClose = { searchQuery = null },
            onOpenSubject = onOpenSubject,
            modifier = modifier
        )
        return
    }

    val month = openedMonth
    val showsWeeks = month != null || period == ShelfPeriod.WEEK || period == ShelfPeriod.MONTH
    val shelves = remember(studies, reviews, period, month, today) {

        if (month != null) {
            listOf(StudyShelf.weeksOf(month, studies, reviews))
        } else {
            StudyShelf.bookcases(studies, reviews, period, today)
        }

    }
    val blocks = shelves.flatten()
    val selected = blocks.firstNotNullOfOrNull { block ->
        block.books.firstOrNull { bookId(block, it) == selectedId }?.let { it to block }
    }
    val opener = remember { BookOpener() }
    val closeMonth = {
        openedMonth = null
        selectedId = null
    }

    // Stays before the host, so while a book opens the back action cancels it first.
    BackHandler(enabled = month != null, onBack = closeMonth)

    BookOpeningHost(
        opener = opener,
        onOpened = { id ->
            blocks.firstNotNullOfOrNull { block -> block.books.firstOrNull { bookId(block, it) == id } }
                ?.let { onOpenSubject(it.subject) }
        },
        modifier = modifier
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = MaterialTheme.spacing.large)) {
            BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                val bookScale = LocalDensity.current.fontScale.coerceIn(1f, MAX_BOOK_FONT_SCALE)
                val view = shelfView(period, month).let { if (showsWeeks) it.scaledBy(bookScale) else it }
                val width = maxWidth
                val bookcases = remember(shelves, view, width) { shelves.map { Bookcase.of(it, view, width) } }
                val header: LazyListScope.() -> Unit = {
                    item {
                        ShelfHeader(
                            count = blocks.flatMap { it.books }.distinctBy { it.key }.size,
                            period = period.takeIf { month == null },
                            scrollState = periodScrollState,
                            onPeriodChange = {
                                period = it
                                closeMonth()
                            },
                            onSearch = { searchQuery = "" },
                            onOpenFlashcards = onOpenFlashcards,
                            onRegisterStudy = onRegisterStudy
                        )
                    }

                    if (blocks.all { it.books.isEmpty() }) {
                        val message = if (studies.isEmpty()) R.string.subjects_empty else R.string.shelf_period_empty
                        item { EmptyState(message) }
                    }

                }
                val weekRow: @Composable (Bookcase, Int) -> Unit = { bookcase, row ->
                    WeekRow(bookcase, row, selectedId, today, opener, onSelect = { selectedId = it })
                }

                if (month != null) {
                    OpenedMonth(
                        month = month,
                        bookcase = bookcases.single(),
                        zoomOrigin = zoomOrigin,
                        today = today,
                        onClose = closeMonth,
                        header = header,
                        weekRow = weekRow
                    )
                } else {
                    LazyColumn(Modifier.fillMaxWidth(), periodListState) {
                        header()

                        bookcases.forEach { bookcase ->
                            item {
                                BookcaseTitle(bookcaseTitle(period, bookcase.blocks))

                                if (showsWeeks) {
                                    RibbonLegend(bookcase.blocks, today)
                                }

                                BookcaseEdge(top = true)
                            }

                            items(bookcase.rowCount) { row ->

                                if (showsWeeks) {
                                    weekRow(bookcase, row)
                                } else {
                                    MonthRow(bookcase, row) { block, origin ->
                                        zoomOrigin = origin
                                        openedMonth = YearMonth.from(block.start)
                                        selectedId = null
                                    }
                                }

                            }
                        }

                    }
                }

            }

            if (selected != null) {
                val (book, block) = selected
                SelectedBook(
                    book = book,
                    block = block,
                    today = today,
                    onOpen = {

                        if (!opener.open(bookId(block, book), book.position, book.subject)) {
                            onOpenSubject(book.subject)
                        }

                    }
                )
            } else if (blocks.any { it.books.isNotEmpty() }) {
                ShelfHint(if (showsWeeks) R.string.shelf_choose_book else R.string.shelf_choose_month)
            }

        }
    }
}

private fun shelfView(period: ShelfPeriod, month: YearMonth?): ShelfView = when {
    month != null || period == ShelfPeriod.MONTH -> ShelfView.Month
    period == ShelfPeriod.WEEK -> ShelfView.Week
    period == ShelfPeriod.THREE_MONTHS -> ShelfView.ThreeMonths
    period == ShelfPeriod.SIX_MONTHS -> ShelfView.SixMonths
    else -> ShelfView.Year
}

/** A month seen from close, in weeks. It grows from [zoomOrigin], the share of the bookcase that was touched. */
@Composable
private fun OpenedMonth(
    month: YearMonth,
    bookcase: Bookcase,
    zoomOrigin: Offset?,
    today: LocalDate,
    onClose: () -> Unit,
    header: LazyListScope.() -> Unit,
    weekRow: @Composable (Bookcase, Int) -> Unit
) {
    // Without an origin, the month was restored and not touched now.
    val zoom = remember(month) { Animatable(if (zoomOrigin == null) 1f else 0f) }

    LaunchedEffect(month) { zoom.animateTo(1f, tween(ZOOM_MILLIS, easing = FastOutSlowInEasing)) }

    LazyColumn(Modifier.fillMaxWidth()) {
        item { BackToPeriod(onClose) }

        header()

        item {
            BookcaseTitle(stringResource(R.string.shelf_month_by_week, fullMonthLabel(month)))
            RibbonLegend(bookcase.blocks, today)
            Column(
                Modifier.graphicsLayer {
                    val scale = ZOOM_START + (1 - ZOOM_START) * zoom.value
                    scaleX = scale
                    scaleY = scale
                    alpha = zoom.value
                    transformOrigin = zoomOrigin?.let { TransformOrigin(it.x, it.y) } ?: TransformOrigin.Center
                }
            ) {
                BookcaseEdge(top = true)

                repeat(bookcase.rowCount) { weekRow(bookcase, it) }

            }
        }
    }
}

@Composable
private fun BackToPeriod(onClose: () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClose),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.back),
            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun ShelfHeader(
    count: Int,
    period: ShelfPeriod?,
    scrollState: ScrollState,
    onPeriodChange: (ShelfPeriod) -> Unit,
    onSearch: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onRegisterStudy: () -> Unit
) {
    Column(Modifier.padding(top = MaterialTheme.spacing.medium)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.shelf_title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = pluralStringResource(R.plurals.shelf_count, count, count),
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
                .horizontalScroll(scrollState)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            periods.forEach { (option, label) ->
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
            .clip(MaterialTheme.shapes.extraLarge)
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
private fun ShelfHint(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        modifier = Modifier.padding(vertical = MaterialTheme.spacing.medium),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SelectedBook(book: ShelfBook, block: ShelfBlock, today: LocalDate, onOpen: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookText(book, selectedSummary(book, block, today), today, Modifier.weight(1f))
        TextLink(
            label = R.string.shelf_open,
            onClick = onOpen,
            modifier = Modifier.padding(start = MaterialTheme.spacing.medium),
            description = stringResource(R.string.open_subject, book.subject)
        )
    }
}

@Composable
private fun BookText(book: ShelfBook, summary: String, today: LocalDate, modifier: Modifier = Modifier) {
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
            text = summary,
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
                    bookSummary(book, today),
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
