package com.example.myapplication.feature.subjects.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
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
import com.example.myapplication.feature.study.ui.BookMarker
import com.example.myapplication.ui.components.EmptyState
import com.example.myapplication.ui.design.FilterPill
import com.example.myapplication.ui.design.FloatingDetail
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.StageRing
import com.example.myapplication.ui.theme.StudyTextStyles
import java.time.LocalDate
import java.time.YearMonth

private val periods = listOf(
    ShelfPeriod.ALL to R.string.shelf_show_all,
    ShelfPeriod.WEEK to R.string.shelf_period_week,
    ShelfPeriod.MONTH to R.string.shelf_period_month,
    ShelfPeriod.THREE_MONTHS to R.string.shelf_period_three_months,
    ShelfPeriod.SIX_MONTHS to R.string.shelf_period_six_months,
    ShelfPeriod.YEAR to R.string.shelf_period_year
)

/** Room the floating detail takes above the bar, so the last card can scroll out from under it. */
private val DETAIL_CLEARANCE = 180.dp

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
    val periodListState = rememberLazyListState()
    val periodScrollState = rememberScrollState()
    val today = LocalDate.now()
    val studies = studyRepository.all()
    val reviews = studyRepository.reviewSchedules()
    val barClearance = LocalFloatingBarClearance.current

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
    val pending = StudyShelf.pendingReviews(blocks, today)
    val selected = blocks.firstNotNullOfOrNull { block ->
        block.books.firstOrNull { bookId(block, it) == selectedId }?.let { it to block }
    }
    val closeMonth = {
        openedMonth = null
        selectedId = null
    }

    BackHandler(enabled = month != null, onBack = closeMonth)

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = periodListState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = barClearance + if (selected != null) DETAIL_CLEARANCE else 0.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ShelfHeader(
                    count = blocks.flatMap { it.books }.distinctBy { it.key }.size,
                    period = period.takeIf { month == null },
                    onPeriodChange = {
                        period = it
                        closeMonth()
                    },
                    periodScroll = periodScrollState,
                    onSearch = { searchQuery = "" },
                    onOpenFlashcards = onOpenFlashcards,
                    onRegisterStudy = onRegisterStudy
                )
            }

            if (month != null) {
                item { BackToPeriod(month, onClose = closeMonth) }
            }

            if (blocks.all { it.books.isEmpty() }) {
                val message = if (studies.isEmpty()) R.string.subjects_empty else R.string.shelf_period_empty
                item { EmptyState(message) }
            } else if (selected == null) {
                item { ShelfHint(if (showsWeeks) R.string.shelf_choose_book else R.string.shelf_choose_month) }
            }

            // Empty months would fill the screen with cards; empty weeks stay, as a short line.
            // The title still comes from the whole shelf, so a range keeps its first and last month.
            shelves.map { shelf -> shelf to if (showsWeeks) shelf else shelf.filter { it.books.isNotEmpty() } }
                .filter { (_, shown) -> shown.isNotEmpty() }
                .forEach { (shelf, shown) ->
                    item {
                        Column {
                            BookcaseTitle(
                                if (month != null) {
                                    stringResource(R.string.shelf_month_by_week, fullMonthLabel(month))
                                } else {
                                    bookcaseTitle(period, shelf)
                                }
                            )

                            if (showsWeeks) {
                                RibbonLegend(shelf, today)
                            }

                        }
                    }

                    items(shown, key = { "${it.start}/${it.end}" }) { block ->
                        ShelfBlockCard(
                            block = block,
                            pending = pending,
                            selectedId = selectedId,
                            today = today,
                            onSelect = { id -> selectedId = if (selectedId == id) null else id },
                            onOpenWeeks = if (showsWeeks) {
                                null
                            } else {
                                {
                                    openedMonth = YearMonth.from(block.start)
                                    selectedId = null
                                }
                            }
                        )
                    }
                }
        }

        if (selected != null) {
            val (book, block) = selected
            SelectedBook(
                book = book,
                block = block,
                today = today,
                onOpen = { onOpenSubject(book.subject) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = barClearance)
            )
        }
    }
}

@Composable
private fun BackToPeriod(month: YearMonth, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = stringResource(R.string.back),
            onClick = onClose
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = fullMonthLabel(month),
            style = StudyTextStyles.cardTitle,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun ShelfHeader(
    count: Int,
    period: ShelfPeriod?,
    onPeriodChange: (ShelfPeriod) -> Unit,
    periodScroll: androidx.compose.foundation.ScrollState,
    onSearch: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onRegisterStudy: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.shelf_title),
                    modifier = Modifier.semantics { heading() },
                    style = StudyTextStyles.screenTitle,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = pluralStringResource(R.plurals.shelf_count, count, count),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RoundIconButton(Icons.Outlined.Style, stringResource(R.string.flashcards_title), onOpenFlashcards)
            Spacer(Modifier.width(8.dp))
            RoundIconButton(Icons.Outlined.Add, stringResource(R.string.register_study), onRegisterStudy)
        }

        SearchPill(onSearch)

        if (period != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(periodScroll)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                periods.forEach { (option, label) ->
                    FilterPill(stringResource(label), selected = period == option, onClick = { onPeriodChange(option) })
                }

            }
        }
    }
}

/** The search is always at the top; touching it opens the search with the field ready. */
@Composable
private fun SearchPill(onSearch: () -> Unit) {
    val description = stringResource(R.string.shelf_search)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
            .clickable(onClick = onSearch)
            .clearAndSetSemantics {
                this.contentDescription = description
                this.role = Role.Button
            }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.subject_search_hint),
            style = StudyTextStyles.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShelfHint(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        modifier = Modifier.padding(horizontal = 4.dp),
        style = StudyTextStyles.secondary,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** The chosen subject, floating above the bar, with the action that opens it. */
@Composable
private fun SelectedBook(
    book: ShelfBook,
    block: ShelfBlock,
    today: LocalDate,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stage = StudyShelf.stage(book.review)
    val openDescription = stringResource(R.string.open_subject, book.subject)

    FloatingDetail(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {

            if (stage > 0) {
                StageRing(stage = stage)
                Spacer(Modifier.width(12.dp))
            }

            BookText(book, selectedSummary(book, block, today), today, Modifier.weight(1f))
        }
        PrimaryButton(
            text = stringResource(R.string.shelf_open),
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = openDescription }
        )
    }
}

@Composable
private fun BookText(book: ShelfBook, summary: String, today: LocalDate, modifier: Modifier = Modifier) {
    val isOverdue = reviewMarker(book.review, today) == BookMarker.OVERDUE

    Column(modifier) {
        Text(
            text = book.subject,
            style = StudyTextStyles.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = summary,
            style = StudyTextStyles.secondary,
            color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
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
    val colors = MaterialTheme.colorScheme

    BackHandler(onBack = onClose)

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            placeholder = { Text(stringResource(R.string.subject_search_hint), style = StudyTextStyles.body) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                RoundIconButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.shelf_close_search),
                    onClick = onClose,
                    containerColor = Color.Transparent
                )
            },
            singleLine = true,
            textStyle = StudyTextStyles.body,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainer,
                unfocusedContainerColor = colors.surfaceContainer,
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = Color.Transparent,
                cursorColor = colors.primary
            )
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = LocalFloatingBarClearance.current)
        ) {

            if (matches.isEmpty()) {
                item { EmptyState(R.string.shelf_search_empty) }
            }

            items(matches, key = { it.key }) { book ->
                val stage = StudyShelf.stage(book.review)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(
                            onClickLabel = stringResource(R.string.open_subject, book.subject),
                            onClick = { onOpenSubject(book.subject) }
                        )
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    if (stage > 0) {
                        StageRing(stage = stage, size = 24.dp, strokeWidth = 3.5.dp)
                        Spacer(Modifier.width(12.dp))
                    }

                    BookText(book, bookSummary(book, today), today, Modifier.weight(1f))
                }
            }
        }
    }
}
