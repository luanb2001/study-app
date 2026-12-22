package com.example.myapplication.feature.home.ui

import androidx.compose.ui.semantics.Role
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.pomodoro.ui.rememberRemainingSeconds
import com.example.myapplication.feature.study.domain.StudyProgressCalculator
import com.example.myapplication.feature.study.domain.StudyShelf
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.feature.study.ui.futureDateLabel
import com.example.myapplication.feature.study.ui.reviewStatusLabel
import com.example.myapplication.feature.study.ui.studyTimeLabel
import com.example.myapplication.ui.components.EmptyState
import com.example.myapplication.ui.components.SectionHeader
import com.example.myapplication.ui.components.StatTile
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.components.TextLink
import com.example.myapplication.ui.design.DueTag
import com.example.myapplication.ui.design.DueTagKind
import com.example.myapplication.ui.design.HeroCard
import com.example.myapplication.ui.design.HeroPrimaryButton
import com.example.myapplication.ui.design.HeroSecondaryButton
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.REVIEW_STAGES
import com.example.myapplication.ui.design.StageRing
import com.example.myapplication.ui.design.bleedHorizontal
import com.example.myapplication.ui.design.SubjectRow
import com.example.myapplication.ui.design.WeekDayState
import com.example.myapplication.ui.design.WeekDot
import com.example.myapplication.ui.design.WeekDots
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import com.example.myapplication.ui.theme.tabularNumbers
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private const val MAX_PILE = 4
private const val MAX_UPCOMING_REVIEWS = 3
private const val DAYS_PER_WEEK = 7L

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
    val upcomingReviews = studyRepository.reviewSchedules()
        .filter { it.dueDate.isAfter(today) }
        .sortedBy { it.dueDate }
        .take(MAX_UPCOMING_REVIEWS)
    val canStart = activePomodoro == null
    // With a session running, the hero would offer actions that are blocked, so every review goes to the list.
    val heroReview = reviews.firstOrNull().takeIf { canStart }
    val otherReviews = if (heroReview == null) reviews else reviews.drop(1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.spacing.large)
            .padding(top = MaterialTheme.spacing.large, bottom = LocalFloatingBarClearance.current),
        verticalArrangement = Arrangement.spacedBy(CARD_GAP)
    ) {
        HomeHeader(reviews.size, today)

        if (activePomodoro != null) {
            ActiveSession(activePomodoro, onContinue = { onContinuePomodoro(activePomodoro) })
        } else {
            NextReviewHero(heroReview, today, onStartReview, onStartStudy)
        }

        if (otherReviews.isNotEmpty()) {
            OtherReviews(otherReviews, today, enabled = canStart, onStartReview = onStartReview)
        }

        WeekOverview(studyRepository.all(), today)

        ScheduledStudies(
            studies = studyRepository.scheduled(),
            today = today,
            enabled = canStart,
            onStart = onStartScheduledStudy,
            onSchedule = onScheduleStudy
        )

        UpcomingReviews(upcomingReviews, today)
    }
}

private val CARD_GAP = 12.dp

@Composable
private fun HomeHeader(reviewCount: Int, today: LocalDate) {
    val locale = Locale.forLanguageTag("pt-BR")

    Column(Modifier.padding(bottom = 4.dp)) {
        Text(
            text = today.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", locale))
                .replaceFirstChar { it.titlecase(locale) },
            style = StudyTextStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = if (reviewCount == 0) {
                stringResource(R.string.home_up_to_date)
            } else {
                pluralStringResource(R.plurals.home_reviews_to_do, reviewCount, reviewCount)
            },
            modifier = Modifier.semantics { heading() },
            style = StudyTextStyles.greeting,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

/** The next review to do, with the screen's main action. Without reviews it offers a free study. */
@Composable
private fun NextReviewHero(
    review: ReviewSchedule?,
    today: LocalDate,
    onStartReview: (String) -> Unit,
    onStartStudy: () -> Unit
) {
    HeroCard {

        if (review == null) {
            Text(stringResource(R.string.home_no_books), style = StudyTextStyles.heroTitle)
            Spacer(Modifier.height(4.dp))
            HeroPrimaryButton(
                text = stringResource(R.string.start_free_study),
                onClick = onStartStudy,
                modifier = Modifier.fillMaxWidth()
            )
            return@HeroCard
        }

        val stage = StudyShelf.stage(review)
        val onAccent = MaterialTheme.colorScheme.onPrimary

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StageRing(
                stage = stage,
                color = onAccent,
                trackColor = onAccent.copy(alpha = 0.28f),
                contentDescription = stringResource(R.string.book_stage, stage, REVIEW_STAGES)
            )
            DueTag(
                text = reviewStatusLabel(review, today),
                kind = if (review.dueDate.isBefore(today)) DueTagKind.OVERDUE else DueTagKind.TODAY
            )
        }
        // Tocar no assunto inicia a revisão, como tocar no livro fazia antes.
        Text(
            text = review.subject,
            modifier = Modifier.clickable(
                onClickLabel = stringResource(R.string.home_review_subject, review.subject),
                role = Role.Button,
                onClick = { onStartReview(review.subject) }
            ),
            style = StudyTextStyles.heroTitle,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        HeroPrimaryButton(
            text = stringResource(R.string.home_review_subject, review.subject),
            onClick = { onStartReview(review.subject) },
            modifier = Modifier.fillMaxWidth()
        )
        HeroSecondaryButton(
            text = stringResource(R.string.home_free_study),
            onClick = onStartStudy,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** The rest of today's reviews, oldest first, each with its stage ring. */
@Composable
private fun OtherReviews(
    reviews: List<ReviewSchedule>,
    today: LocalDate,
    enabled: Boolean,
    onStartReview: (String) -> Unit
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val hiddenCount = if (showAll) 0 else (reviews.size - MAX_PILE).coerceAtLeast(0)

    SurfaceCard {
        Text(
            text = pluralStringResource(R.plurals.home_reviews_to_do, reviews.size, reviews.size),
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
            style = StudyTextStyles.cardTitle
        )

        reviews.take(reviews.size - hiddenCount).forEach { review ->
            val stage = StudyShelf.stage(review)
            val status = reviewStatusLabel(review, today)
            val overdue = review.dueDate.isBefore(today)
            val stageLabel = stringResource(R.string.book_stage, stage, REVIEW_STAGES)

            SubjectRow(
                name = review.subject,
                time = null,
                stage = stage,
                supporting = status,
                supportingColor = if (overdue) MaterialTheme.colorScheme.error else Color.Unspecified,
                description = "${review.subject}. $status. $stageLabel",
                enabled = enabled,
                onClickLabel = stringResource(R.string.home_review_subject, review.subject),
                onClick = { onStartReview(review.subject) },
                modifier = Modifier.bleedHorizontal(12.dp)
            )
        }

        if (hiddenCount > 0) {
            TextLink(stringResource(R.string.home_show_more, hiddenCount), onClick = { showAll = true })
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

    SurfaceCard {
        SectionHeader(
            title = stringResource(R.string.home_scheduled_title),
            actionLabel = stringResource(R.string.schedule_study_short),
            actionDescription = stringResource(R.string.schedule_study),
            onAction = onSchedule
        )

        if (upcoming.isEmpty()) {
            EmptyState(
                message = stringResource(R.string.home_scheduled_empty),
                icon = Icons.Outlined.EventAvailable
            )
        }

        upcoming.forEach { study ->
            ScheduledStudyRow(study, today, enabled, onStart = { onStart(study) })
        }

    }
}

/** The next reviews after today, so the user sees what is coming before it is due. */
@Composable
private fun UpcomingReviews(reviews: List<ReviewSchedule>, today: LocalDate) {

    if (reviews.isEmpty()) return

    SurfaceCard {
        SectionHeader(title = stringResource(R.string.home_upcoming_title))

        reviews.forEach { review ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = review.subject,
                    modifier = Modifier.weight(1f),
                    style = StudyTextStyles.body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(MaterialTheme.spacing.medium))
                DueTag(text = futureDateLabel(review.dueDate, today), kind = DueTagKind.NEUTRAL)
            }
        }
    }
}

/** This week from Monday: the days with study, the streak and the time studied. */
@Composable
private fun WeekOverview(studies: List<StudyEntry>, today: LocalDate) {
    val locale = Locale.forLanguageTag("pt-BR")
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val week = (0 until DAYS_PER_WEEK).map { monday.plusDays(it) }
    val studyDates = studies.map { it.date }.toSet()
    val thisWeek = studies.filter { !it.date.isBefore(monday) && !it.date.isAfter(today) }
    val streak = StudyProgressCalculator.currentStreakDays(studyDates, today)
    val studiedDays = week.count { it in studyDates }
    val weekDescription = stringResource(R.string.home_week_days_description, studiedDays)

    SurfaceCard {
        SectionHeader(title = stringResource(R.string.home_week_title))
        Column(Modifier.clearAndSetSemantics { contentDescription = weekDescription }) {
            WeekDots(
                week.map { day ->
                    WeekDot(
                        label = day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale).uppercase(locale),
                        studied = day in studyDates,
                        state = when {
                            day == today -> WeekDayState.TODAY
                            day in studyDates -> WeekDayState.DONE
                            day.isAfter(today) -> WeekDayState.FUTURE
                            else -> WeekDayState.MISSED
                        },
                        description = ""
                    )
                }
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
            StatTile(
                value = streak.toString(),
                label = pluralStringResource(R.plurals.home_week_streak, streak),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = studyTimeLabel(thisWeek.sumOf { it.durationMinutes }),
                label = stringResource(R.string.home_week_time),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                value = thisWeek.sumOf { it.sessionCount }.toString(),
                label = pluralStringResource(R.plurals.home_week_sessions, thisWeek.sumOf { it.sessionCount }),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ScheduledStudyRow(study: ScheduledStudy, today: LocalDate, enabled: Boolean, onStart: () -> Unit) {
    val date = if (study.date == today) {
        stringResource(R.string.calendar_today_status)
    } else {
        study.date.format(DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("pt-BR")))
    }
    val startLabel = stringResource(R.string.start)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, onClickLabel = startLabel, onClick = onStart)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = study.subject, style = StudyTextStyles.body)
            Text(
                text = stringResource(
                    R.string.home_scheduled_summary, date, study.sessionCount, study.studyMinutes
                ),
                style = StudyTextStyles.secondary.tabularNumbers,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (enabled) {
            Spacer(Modifier.width(MaterialTheme.spacing.medium))
            // The row already starts the study; the round button only shows it, so it stays out of TalkBack.
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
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

    SurfaceCard(onClick = onContinue) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SessionRing(progress, session)
            Spacer(Modifier.width(MaterialTheme.spacing.large))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.active_session_title),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = session.subject,
                    style = StudyTextStyles.cardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isCompleted) {
                        stringResource(R.string.pomodoro_finish_pending)
                    } else {
                        "$phase • ${session.currentSession}/${session.sessionCount}"
                    },
                    style = StudyTextStyles.secondary.tabularNumbers,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!isCompleted) {
                Text(
                    text = stringResource(R.string.pomodoro_time_format, remainingSeconds / 60, remainingSeconds % 60),
                    modifier = Modifier.padding(start = MaterialTheme.spacing.small),
                    style = StudyTextStyles.screenTitle.tabularNumbers,
                    maxLines = 1,
                    softWrap = false
                )
            }

        }
    }
}

@Composable
private fun SessionRing(progress: Float, session: PomodoroSessionState) {
    val color = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val icon = when {
        session.phase == PomodoroPhase.COMPLETED -> Icons.Outlined.Check
        session.isRunning -> Icons.Outlined.Pause
        else -> Icons.Outlined.PlayArrow
    }

    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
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
