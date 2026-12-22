package com.example.myapplication.feature.subjects.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.ShelfBlock
import com.example.myapplication.feature.study.domain.ShelfBook
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.ui.reviewMarker
import com.example.myapplication.feature.study.ui.reviewStatusLabel
import com.example.myapplication.feature.study.ui.studyTimeLabel
import com.example.myapplication.feature.study.ui.BookMarker
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.TextLink
import com.example.myapplication.ui.design.DueTag
import com.example.myapplication.ui.design.DueTagKind
import com.example.myapplication.ui.design.SubjectRow
import com.example.myapplication.ui.design.bleedHorizontal
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.tabularNumbers
import java.time.LocalDate

/** The same subject can be in many blocks, so a subject is found by its subject and by the start of its block. */
internal fun bookId(block: ShelfBlock, book: ShelfBook): String = "${block.start}/${book.key}"

@Composable
internal fun BookcaseTitle(title: String) {
    Text(
        text = title,
        modifier = Modifier
            .padding(start = 4.dp, top = 8.dp, bottom = 4.dp)
            .semantics { heading() },
        style = StudyTextStyles.label,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** How many reviews are due today and late, as tags. It is empty when there is nothing to review. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RibbonLegend(blocks: List<ShelfBlock>, today: LocalDate) {
    val markers = blocks.flatMap { it.books }.distinctBy { it.key }.map { reviewMarker(it.review, today) }
    val due = markers.count { it == BookMarker.DUE }
    val overdue = markers.count { it == BookMarker.OVERDUE }

    if (due + overdue == 0) return

    FlowRow(
        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        if (due > 0) {
            DueTag(pluralStringResource(R.plurals.shelf_due_today, due, due), DueTagKind.TODAY)
        }

        if (overdue > 0) {
            DueTag(pluralStringResource(R.plurals.shelf_overdue, overdue, overdue), DueTagKind.OVERDUE)
        }

    }
}

/**
 * A month or a week as a card: its name and total time, then one row per subject
 * with its stage ring and time. A due or late tag goes only on the newest block of
 * each subject, where its review is. [onOpenWeeks] shows a month by week.
 */
@Composable
internal fun ShelfBlockCard(
    block: ShelfBlock,
    pending: Map<String, ShelfBlock>,
    selectedId: String?,
    today: LocalDate,
    onSelect: (String) -> Unit,
    onOpenWeeks: (() -> Unit)?
) {
    val totalMinutes = block.books.sumOf { it.studyMinutes }

    if (block.books.isEmpty()) {
        Text(
            text = blockDescription(block),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            style = StudyTextStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    SurfaceCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = blockName(block),
                modifier = Modifier.weight(1f).semantics { heading() },
                style = StudyTextStyles.cardTitle
            )

            Text(
                text = studyTimeLabel(totalMinutes),
                style = StudyTextStyles.secondary.tabularNumbers,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

        }

        block.books.forEach { book ->
            val id = bookId(block, book)
            val marker = if (pending[book.key] == block) reviewMarker(book.review, today) else BookMarker.NONE

            SubjectRow(
                name = book.subject,
                time = studyTimeLabel(book.studyMinutes),
                stage = StudyShelf.stage(book.review).takeIf { it > 0 },
                description = "${book.subject}. ${bookSummary(book, today)}",
                selected = id == selectedId,
                compact = true,
                tag = when (marker) {
                    BookMarker.DUE -> {
                        { DueTag(stringResource(R.string.calendar_today_status), DueTagKind.TODAY) }
                    }
                    BookMarker.OVERDUE -> {
                        { DueTag(reviewStatusLabel(book.review, today), DueTagKind.OVERDUE) }
                    }
                    BookMarker.NONE -> null
                },
                onClick = { onSelect(id) },
                modifier = Modifier.bleedHorizontal(12.dp)
            )
        }

        if (onOpenWeeks != null) {
            val description = blockDescription(block)

            TextLink(
                label = stringResource(R.string.shelf_open_month),
                onClick = onOpenWeeks,
                description = description,
                modifier = Modifier.semantics { this.contentDescription = description }
            )
        }

    }
}
