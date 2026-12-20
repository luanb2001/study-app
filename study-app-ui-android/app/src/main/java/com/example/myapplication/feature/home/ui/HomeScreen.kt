package com.example.myapplication.feature.home.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.pomodoro.ui.rememberRemainingSeconds
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.feature.study.ui.futureDateLabel
import com.example.myapplication.feature.study.ui.reviewMarker
import com.example.myapplication.feature.study.ui.reviewStatusLabel
import com.example.myapplication.ui.components.BookOpener
import com.example.myapplication.ui.components.BookOpeningHost
import com.example.myapplication.ui.components.BookcaseEdge
import com.example.myapplication.ui.components.Bookshelf
import com.example.myapplication.ui.components.HorizontalBook
import com.example.myapplication.ui.components.TextLink
import com.example.myapplication.ui.components.openableBook
import com.example.myapplication.ui.theme.spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MAX_PILE = 4

/** Uneven edges make the books look like a pile: share of the width, and start offset in dp. */
private val pileEdges = listOf(0.93f to 0, 0.97f to 4, 0.88f to 10, 0.95f to 2)

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    studyRepository: StudyRepository,
    activePomodoro: PomodoroSessionState?,
    onStartStudy: () -> Unit = {},
    onScheduleStudy: () -> Unit = {},
    onStartReview: (String) -> Unit = {},
    onStartScheduledStudy: (ScheduledStudy) -> Unit = {},
    onContinuePomodoro: (PomodoroSessionState) -> Unit = {}
) {
    val today = LocalDate.now()
    val reviews = studyRepository.dueReviews(today)
    val positions = StudyShelf.books(studyRepository.all(), reviews, period = null, today)
        .associate { it.key to it.position }
    val nextReview = studyRepository.reviewSchedules().firstOrNull { it.dueDate.isAfter(today) }

    val opener = remember { BookOpener() }
    val openReview: (String) -> Unit = { subject ->

        if (!opener.open(subject, positions[studySubjectKey(subject)] ?: 0, subject)) {
            onStartReview(subject)
        }

    }

    BookOpeningHost(opener, onOpened = onStartReview, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.medium)
        ) {
            HomeHeader(reviews.size, today)
            Spacer(Modifier.height(18.dp))

            if (activePomodoro != null) {
                ActiveSession(activePomodoro, onContinue = { onContinuePomodoro(activePomodoro) })
                Spacer(Modifier.height(18.dp))
            }

            ReviewPile(
                reviews = reviews,
                positions = positions,
                today = today,
                enabled = activePomodoro == null,
                opener = opener,
                onStartReview = openReview
            )

            if (nextReview != null) {
                Text(
                    text = stringResource(
                        R.string.home_next_review, nextReview.subject, futureDateLabel(nextReview.dueDate, today)
                    ),
                    modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (activePomodoro == null) {
                MainAction(reviews.firstOrNull(), openReview, onStartStudy)
            }

            ScheduledStudies(
                studies = studyRepository.scheduled(),
                today = today,
                enabled = activePomodoro == null,
                onStart = onStartScheduledStudy,
                onSchedule = onScheduleStudy
            )

        }
    }
}

@Composable
private fun HomeHeader(reviewCount: Int, today: LocalDate) {
    val locale = Locale.forLanguageTag("pt-BR")

    Text(
        text = today.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", locale))
            .replaceFirstChar { it.titlecase(locale) },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
        text = if (reviewCount == 0) {
            stringResource(R.string.home_up_to_date)
        } else {
            pluralStringResource(R.plurals.home_reviews_to_do, reviewCount, reviewCount)
        },
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground
    )
}

/** Today's reviews. The next one to do is on top. */
@Composable
private fun ReviewPile(
    reviews: List<ReviewSchedule>,
    positions: Map<String, Int>,
    today: LocalDate,
    enabled: Boolean,
    opener: BookOpener,
    onStartReview: (String) -> Unit
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val hiddenCount = if (showAll) 0 else (reviews.size - MAX_PILE).coerceAtLeast(0)

    BookcaseEdge(top = true)
    Bookshelf(
        hasBoardAbove = false,
        modifier = Modifier
            .heightIn(min = if (reviews.isEmpty()) 112.dp else 0.dp)
            .padding(start = 8.dp, end = 8.dp, top = 26.dp)
    ) {

        if (reviews.isEmpty()) {
            Text(
                text = stringResource(R.string.home_no_books),
                modifier = Modifier.align(Alignment.Center).padding(bottom = 26.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {

            reviews.take(reviews.size - hiddenCount).forEachIndexed { index, review ->
                val (width, start) = pileEdges[index % pileEdges.size]
                HorizontalBook(
                    position = positions[studySubjectKey(review.subject)] ?: 0,
                    title = review.subject,
                    status = reviewStatusLabel(review, today),
                    stage = StudyShelf.stage(review),
                    marker = reviewMarker(review, today),
                    onClickLabel = stringResource(R.string.home_review_subject, review.subject),
                    enabled = enabled,
                    onClick = { onStartReview(review.subject) },
                    modifier = Modifier
                        .padding(start = start.dp)
                        .fillMaxWidth(width)
                        .openableBook(opener, review.subject)
                )
            }

        }
    }
    BookcaseEdge(top = false)

    if (hiddenCount > 0) {
        TextLink(stringResource(R.string.home_show_more, hiddenCount), onClick = { showAll = true })
    }

}

@Composable
private fun MainAction(review: ReviewSchedule?, onStartReview: (String) -> Unit, onStartStudy: () -> Unit) {
    Button(
        onClick = { if (review == null) onStartStudy() else onStartReview(review.subject) },
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 52.dp)
    ) {
        Text(
            text = if (review == null) {
                stringResource(R.string.start_free_study)
            } else {
                stringResource(R.string.home_review_subject, review.subject)
            },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }

    if (review != null) {
        TextButton(
            onClick = onStartStudy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
        ) {
            Text(stringResource(R.string.home_free_study))
        }
    }

}

@Composable
private fun ScheduledStudies(
    studies: List<ScheduledStudy>,
    today: LocalDate,
    enabled: Boolean,
    onStart: (ScheduledStudy) -> Unit,
    onSchedule: () -> Unit
) {
    val upcoming = studies
        .filter { !it.date.isBefore(today) }
        .sortedWith(compareBy({ it.date }, { it.subject }))

    Row(
        modifier = Modifier.padding(top = MaterialTheme.spacing.large),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.home_scheduled_title),
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextLink(
            label = R.string.schedule_study_short,
            onClick = onSchedule,
            description = stringResource(R.string.schedule_study)
        )
    }
    HorizontalDivider()

    if (upcoming.isEmpty()) {
        Text(
            text = stringResource(R.string.home_scheduled_empty),
            modifier = Modifier.padding(vertical = MaterialTheme.spacing.medium),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    upcoming.forEachIndexed { index, study ->

        if (index > 0) {
            HorizontalDivider()
        }

        ScheduledStudyRow(study, today, enabled, onStart = { onStart(study) })
    }

}

@Composable
private fun ScheduledStudyRow(study: ScheduledStudy, today: LocalDate, enabled: Boolean, onStart: () -> Unit) {
    val date = if (study.date == today) {
        stringResource(R.string.calendar_today_status)
    } else {
        study.date.format(DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("pt-BR")))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClickLabel = stringResource(R.string.start), onClick = onStart)
            .padding(vertical = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = study.subject,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(
                    R.string.home_scheduled_summary, date, study.sessionCount, study.studyMinutes
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (enabled) {
            Spacer(Modifier.width(MaterialTheme.spacing.medium))
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

    }
}

@Composable
private fun ActiveSession(session: PomodoroSessionState, onContinue: () -> Unit) {
    val remainingSeconds = rememberRemainingSeconds(session)
    val isCompleted = session.phase == PomodoroPhase.COMPLETED
    val duration = (if (session.phase == PomodoroPhase.BREAK) session.breakMinutes else session.studyMinutes) * 60
    val progress = (duration - remainingSeconds).coerceIn(0, duration).toFloat() / duration
    val phase = stringResource(
        if (session.phase == PomodoroPhase.BREAK) R.string.pomodoro_break else R.string.pomodoro_study
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onContinue)
            .padding(MaterialTheme.spacing.large),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SessionRing(progress, session)
        Spacer(Modifier.width(MaterialTheme.spacing.medium))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.active_session_title),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = session.subject,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isCompleted) {
                    stringResource(R.string.pomodoro_finish_pending)
                } else {
                    "$phase • ${session.currentSession}/${session.sessionCount}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!isCompleted) {
            Text(
                text = stringResource(R.string.pomodoro_time_format, remainingSeconds / 60, remainingSeconds % 60),
                modifier = Modifier.padding(start = MaterialTheme.spacing.small),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

    }
}

@Composable
private fun SessionRing(progress: Float, session: PomodoroSessionState) {
    val color = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val icon = when {
        session.phase == PomodoroPhase.COMPLETED -> Icons.Default.CheckCircle
        session.isRunning -> Icons.Default.Pause
        else -> Icons.Default.PlayArrow
    }

    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
            this.drawCircle(color = trackColor, style = Stroke(width = 4.dp.toPx()))
            this.drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = progress * 360f,
                useCenter = false,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
    }
}
