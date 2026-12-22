package com.example.myapplication.feature.pomodoro.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.ui.design.DueTag
import com.example.myapplication.ui.design.DueTagKind
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PomodoroFill
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.theme.StudyTextStyles
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.ui.components.keepVisibleWhileTyping
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.data.service.PomodoroNotificationService
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.MAX_DESCRIPTION_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.feature.study.domain.model.fitsStudyDuration
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.feature.study.domain.model.isValidStudyDescription
import com.example.myapplication.ui.components.LocalSaveAction
import com.example.myapplication.ui.components.LocalSaveFeedback
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.components.NumberInputField
import com.example.myapplication.ui.theme.spacing
import com.example.myapplication.ui.theme.tabularNumbers
import java.util.UUID

/** From 100 minutes on, the time has five digits and uses a smaller size to fit the screen. */
private const val LONG_TIMER_SECONDS = 100 * 60

@Composable
fun PomodoroScreen(
    ownerId: String,
    observedSession: PomodoroSessionState?,
    subject: String,
    initialStudyMinutes: Int = 25,
    initialBreakMinutes: Int = 5,
    initialSessionCount: Int = 4,
    isReview: Boolean = false,
    scheduledStudyId: String = "",
    onSaveStudy: suspend (PomodoroSessionState, String) -> Boolean,
    onFinished: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val defaultStudyMinutes = (observedSession?.studyMinutes ?: initialStudyMinutes)
        .coerceIn(1, MAX_TIMER_MINUTES)
    val defaultBreakMinutes = (observedSession?.breakMinutes ?: initialBreakMinutes)
        .coerceIn(1, MAX_TIMER_MINUTES)
    val defaultSessionCount = (observedSession?.sessionCount ?: initialSessionCount)
        .coerceAtLeast(1)
    var studyMinutesText by rememberSaveable(subject) {
        mutableStateOf(defaultStudyMinutes.toString())
    }
    var breakMinutesText by rememberSaveable(subject) {
        mutableStateOf(defaultBreakMinutes.toString())
    }
    var sessionCountText by rememberSaveable(subject) {
        mutableStateOf(defaultSessionCount.toString())
    }
    val validStudyMinutes = studyMinutesText.toIntOrNull()
        ?.takeIf { it in 1..MAX_TIMER_MINUTES }
    val validBreakMinutes = breakMinutesText.toIntOrNull()
        ?.takeIf { it in 1..MAX_TIMER_MINUTES }
    val validSessionCount = sessionCountText.toIntOrNull()?.takeIf { it > 0 }
    val configurationValid = validStudyMinutes != null &&
        validBreakMinutes != null &&
        validSessionCount != null &&
        fitsStudyDuration(validStudyMinutes, validSessionCount)
    val exceedsCycleLimit = validStudyMinutes != null && validSessionCount != null &&
        !fitsStudyDuration(validStudyMinutes, validSessionCount)
    val durationValidationMessage = stringResource(
        R.string.pomodoro_duration_validation,
        MAX_TIMER_MINUTES
    )
    val studyMinutes = validStudyMinutes ?: defaultStudyMinutes
    val breakMinutes = validBreakMinutes ?: defaultBreakMinutes
    val sessionCount = validSessionCount ?: defaultSessionCount
    var session by remember(ownerId, subject, observedSession) { mutableStateOf(observedSession) }
    var summary by rememberSaveable(subject) { mutableStateOf("") }
    var correctedSubject by rememberSaveable(subject) { mutableStateOf(subject) }
    var correctedDuration by rememberSaveable(subject) { mutableStateOf("") }
    var studyFinalized by rememberSaveable { mutableStateOf(false) }
    val phase = session?.phase ?: PomodoroPhase.STUDY
    val currentSession = session?.currentSession ?: 1
    val remainingSeconds = rememberRemainingSeconds(session, studyMinutes * 60)
    val isRunning = session?.isRunning == true
    val configurationLocked = session != null
    val completedStudyMinutes = session?.completedStudyMinutes ?: 0
    val subjectNeedsCorrection = !isValidStudySubject(subject.trim())
    val durationNeedsCorrection = completedStudyMinutes !in 1..MAX_TIMER_MINUTES
    val registeredDuration = if (durationNeedsCorrection) {
        correctedDuration.toIntOrNull()?.takeIf { it in 1..MAX_TIMER_MINUTES }
    } else {
        completedStudyMinutes
    }
    val summaryValid = isValidStudyDescription(summary.trim())
    val canFinish = isValidStudySubject(correctedSubject.trim()) && registeredDuration != null && summaryValid
    val canAddSessions = fitsStudyDuration(studyMinutes, sessionCount, completedStudyMinutes)

    LaunchedEffect(context, ownerId, subject) {
        if (observedSession != null && observedSession.phase != PomodoroPhase.COMPLETED) {
            PomodoroNotificationService.showStoredSession(context)
        }

    }

    fun resetPomodoro() {
        PomodoroNotificationService.reset(context, ownerId)
        session = null
        summary = ""
        studyFinalized = false
    }

    fun startSession(previous: PomodoroSessionState? = null) {
        val remaining = studyMinutes * 60
        val now = SystemClock.elapsedRealtime()
        val newSession = PomodoroSessionState(
            subject = subject,
            studyMinutes = studyMinutes,
            breakMinutes = breakMinutes,
            sessionCount = sessionCount,
            currentSession = 1,
            phase = PomodoroPhase.STUDY,
            remainingSeconds = remaining,
            isRunning = true,
            deadlineElapsedRealtime = now + remaining * 1_000L,
            completedStudyMinutes = previous?.completedStudyMinutes ?: 0,
            completedSessionCount = previous?.completedSessionCount ?: 0,
            isReview = previous?.isReview ?: isReview,
            scheduledStudyId = previous?.scheduledStudyId ?: scheduledStudyId,
            studyEntryId = previous?.studyEntryId?.takeIf { it.isNotEmpty() } ?: UUID.randomUUID().toString()
        )
        session = newSession
        studyFinalized = false
        PomodoroNotificationService.start(context, newSession, ownerId)
    }

    val saveAction = rememberLocalSaveAction(
        save = save@{
            val completed = session ?: return@save true
            val minutes = registeredDuration ?: return@save false
            val finalSubject = correctedSubject.trim()
            val finalSummary = summary.trim()
            PomodoroSessionStore.complete(context, ownerId, completed) { pending ->
                onSaveStudy(pending.copy(subject = finalSubject, completedStudyMinutes = minutes), finalSummary)
            }
        },
        onSaved = {
            studyFinalized = true
            onFinished()
        }
    )

    val phaseDuration = (if (phase == PomodoroPhase.BREAK) breakMinutes else studyMinutes) * 60
    val progress = (phaseDuration - remainingSeconds).coerceIn(0, phaseDuration).toFloat() / phaseDuration
    // The screen fills up while studying and empties during the break.
    val fillLevel = when {
        phase == PomodoroPhase.COMPLETED || session == null -> 0f
        phase == PomodoroPhase.BREAK -> 1f - progress
        else -> progress
    }
    var editingSetting by rememberSaveable { mutableStateOf<PomodoroSetting?>(null) }

    PomodoroFill(level = fillLevel, modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.spacing.large)
            .padding(top = MaterialTheme.spacing.medium, bottom = LocalFloatingBarClearance.current),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBack
            )
            // Long subjects wrap to two lines instead of shrinking the timer below.
            Text(
                text = subject,
                modifier = Modifier.weight(1f).padding(horizontal = MaterialTheme.spacing.small),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = StudyTextStyles.cardTitle,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.size(48.dp))
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        if (phase == PomodoroPhase.COMPLETED) {
            if (subjectNeedsCorrection) {
                StudyTextField(
                    value = correctedSubject,
                    enabled = !saveAction.saving,
                    onValueChange = { correctedSubject = it },
                    label = stringResource(R.string.sync_field_subject),
                    supportingText = stringResource(R.string.study_subject_limit, MAX_SUBJECT_LENGTH),
                    modifier = Modifier.fillMaxWidth(),
                    fieldModifier = Modifier.keepVisibleWhileTyping()
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
            }

            if (durationNeedsCorrection) {
                NumberInputField(
                    value = correctedDuration,
                    enabled = !saveAction.saving,
                    onValueChange = { correctedDuration = it },
                    label = stringResource(R.string.total_study_duration),
                    supportingText = durationValidationMessage,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
            }

            PomodoroCompletionCard(
                completedStudyMinutes = completedStudyMinutes,
                summary = summary,
                studyFinalized = studyFinalized,
                saveAction = saveAction,
                canFinish = canFinish,
                canAddSessions = canAddSessions,
                summaryValid = summaryValid,
                onSummaryChange = { summary = it },
                onAddMoreSessions = { startSession(session) }
            )
        } else {
            DueTag(
                text = stringResource(if (phase == PomodoroPhase.BREAK) R.string.pomodoro_break else R.string.pomodoro_study),
                kind = if (phase == PomodoroPhase.BREAK) DueTagKind.NEUTRAL else DueTagKind.TODAY
            )

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

            Text(
                text = stringResource(R.string.pomodoro_time_format, remainingSeconds / 60, remainingSeconds % 60),
                style = if (remainingSeconds >= LONG_TIMER_SECONDS) {
                    StudyTextStyles.timer.copy(fontSize = 72.sp, lineHeight = 80.sp)
                } else {
                    StudyTextStyles.timer
                },
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Text(
                text = stringResource(R.string.pomodoro_time_total, phaseDuration / 60, 0),
                style = StudyTextStyles.secondary.tabularNumbers,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
            SessionDots(currentSession, sessionCount)
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
            Text(
                text = stringResource(R.string.pomodoro_session_count, currentSession, sessionCount),
                style = StudyTextStyles.secondary.tabularNumbers,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(28.dp))

            // O botão principal fica no centro da tela; Resetar ocupa a coluna da esquerda.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RoundIconButton(
                            icon = Icons.Outlined.RestartAlt,
                            contentDescription = stringResource(R.string.reset),
                            onClick = { resetPomodoro() },
                            size = 56.dp
                        )
                        Text(
                            stringResource(R.string.reset),
                            modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {},
                            style = StudyTextStyles.label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                RoundIconButton(
                    icon = if (isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = stringResource(
                        when {
                            isRunning -> R.string.pause
                            session != null -> R.string.resume_study
                            else -> R.string.start
                        }
                    ),
                    onClick = {
                        val currentSessionState = session

                        if (currentSessionState == null) {
                            if (configurationValid) startSession()
                        } else if (currentSessionState.isRunning) {
                            val paused = currentSessionState.snapshot().copy(
                                isRunning = false,
                                deadlineElapsedRealtime = 0L
                            )
                            session = paused
                            PomodoroNotificationService.pause(context)
                        } else {
                            val resumed = currentSessionState.copy(
                                isRunning = true,
                                deadlineElapsedRealtime = SystemClock.elapsedRealtime() +
                                    currentSessionState.remainingSeconds * 1_000L
                            )
                            session = resumed
                            PomodoroNotificationService.resume(context)
                        }

                    },
                    enabled = session != null || configurationValid,
                    size = 84.dp,
                    iconSize = 36.dp,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.weight(1f))
                // Keeps the play button centred between the two sides.
                Spacer(Modifier.size(56.dp))
            }

            Spacer(modifier = Modifier.height(28.dp))

            val nextPhase = if (phase == PomodoroPhase.STUDY) R.string.pomodoro_break else R.string.pomodoro_study
            val nextDuration = if (phase == PomodoroPhase.STUDY) breakMinutes else studyMinutes

            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.SkipNext,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
                Text(
                    text = stringResource(R.string.pomodoro_next_phase, stringResource(nextPhase), nextDuration),
                    style = StudyTextStyles.secondary.tabularNumbers,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraLarge))

            PomodoroSettings(
                locked = configurationLocked,
                editing = editingSetting.takeIf { !configurationLocked },
                onEdit = { editingSetting = if (editingSetting == it) null else it },
                studyMinutesText = studyMinutesText,
                breakMinutesText = breakMinutesText,
                sessionCountText = sessionCountText,
                validStudyMinutes = validStudyMinutes,
                validBreakMinutes = validBreakMinutes,
                validSessionCount = validSessionCount,
                exceedsCycleLimit = exceedsCycleLimit,
                durationValidationMessage = durationValidationMessage,
                onStudyMinutesChange = { studyMinutesText = it },
                onBreakMinutesChange = { breakMinutesText = it },
                onSessionCountChange = { sessionCountText = it }
            )
        }

    }
    }
}

private enum class PomodoroSetting { STUDY, BREAK, SESSIONS }

/** Sessions as dots: done in accent, the current one ringed, the rest on the line colour. */
@Composable
private fun SessionDots(current: Int, total: Int) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        for (index in 1..total.coerceAtMost(MAX_SESSION_DOTS)) {
            val dot = Modifier.size(if (index == current) 14.dp else 10.dp)

            when {
                index < current -> Box(dot.background(colors.primary, CircleShape))
                index == current -> Box(dot.border(3.dp, colors.primary, CircleShape))
                else -> Box(dot.background(colors.outlineVariant, CircleShape))
            }

        }

    }
}

private const val MAX_SESSION_DOTS = 12

/** The three settings as chips. Touching one opens its field below; all of them lock while the timer runs. */
@Composable
private fun PomodoroSettings(
    locked: Boolean,
    editing: PomodoroSetting?,
    onEdit: (PomodoroSetting) -> Unit,
    studyMinutesText: String,
    breakMinutesText: String,
    sessionCountText: String,
    validStudyMinutes: Int?,
    validBreakMinutes: Int?,
    validSessionCount: Int?,
    exceedsCycleLimit: Boolean,
    durationValidationMessage: String,
    onStudyMinutesChange: (String) -> Unit,
    onBreakMinutesChange: (String) -> Unit,
    onSessionCountChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.configuration),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            style = StudyTextStyles.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (exceedsCycleLimit && !locked) {
            Text(
                text = stringResource(R.string.pomodoro_total_limit, MAX_TIMER_MINUTES),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                style = StudyTextStyles.secondary,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingChip(
                label = stringResource(R.string.study_duration_short),
                value = studyMinutesText,
                invalid = validStudyMinutes == null,
                selected = editing == PomodoroSetting.STUDY,
                enabled = !locked,
                onClick = { onEdit(PomodoroSetting.STUDY) }
            )
            SettingChip(
                label = stringResource(R.string.break_duration_short),
                value = breakMinutesText,
                invalid = validBreakMinutes == null,
                selected = editing == PomodoroSetting.BREAK,
                enabled = !locked,
                onClick = { onEdit(PomodoroSetting.BREAK) }
            )
            SettingChip(
                label = stringResource(R.string.number_of_sessions),
                value = sessionCountText,
                invalid = validSessionCount == null,
                selected = editing == PomodoroSetting.SESSIONS,
                enabled = !locked,
                onClick = { onEdit(PomodoroSetting.SESSIONS) }
            )
        }

        when (editing) {
            PomodoroSetting.STUDY -> NumberInputField(
                label = stringResource(R.string.study_duration_short),
                value = studyMinutesText,
                onValueChange = onStudyMinutesChange,
                isError = validStudyMinutes == null,
                supportingText = durationValidationMessage.takeIf { validStudyMinutes == null },
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium)
            )
            PomodoroSetting.BREAK -> NumberInputField(
                label = stringResource(R.string.break_duration_short),
                value = breakMinutesText,
                onValueChange = onBreakMinutesChange,
                isError = validBreakMinutes == null,
                supportingText = durationValidationMessage.takeIf { validBreakMinutes == null },
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium)
            )
            PomodoroSetting.SESSIONS -> NumberInputField(
                label = stringResource(R.string.number_of_sessions),
                value = sessionCountText,
                onValueChange = onSessionCountChange,
                isError = validSessionCount == null,
                supportingText = stringResource(R.string.pomodoro_sessions_validation).takeIf { validSessionCount == null },
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium)
            )
            null -> Unit
        }
    }
}

@Composable
private fun SettingChip(
    label: String,
    value: String,
    invalid: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val container = when {
        selected -> colors.onBackground
        invalid -> colors.errorContainer
        else -> colors.surfaceContainer
    }
    val content = when {
        selected -> colors.background
        invalid -> colors.error
        else -> colors.onSurface
    }

    Surface(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.alpha(if (enabled) 1f else 0.6f).semantics { contentDescription = "$label: $value" },
        shape = CircleShape,
        color = container,
        contentColor = content
    ) {
        Row(
            modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            if (!enabled) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }

            Text(label, style = StudyTextStyles.secondary)
            Spacer(Modifier.width(6.dp))
            Text(value.ifEmpty { "–" }, style = StudyTextStyles.label.tabularNumbers)
        }
    }
}

@Composable
fun PomodoroPictureInPictureScreen(session: PomodoroSessionState?, modifier: Modifier = Modifier) {
    val activeSession = session?.takeIf { it.phase != PomodoroPhase.COMPLETED }
    val remainingSeconds = rememberRemainingSeconds(activeSession)
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeSession?.subject.orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = StudyTextStyles.bodyStrong,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(

                        if (activeSession?.phase == PomodoroPhase.BREAK) {
                            R.string.pomodoro_break
                        } else {
                            R.string.pomodoro_study
                        }

                    ),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(
                    R.string.pomodoro_time_format,
                    remainingSeconds / 60,
                    remainingSeconds % 60
                ),
                style = StudyTextStyles.screenTitle.tabularNumbers,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PomodoroCompletionCard(
    completedStudyMinutes: Int,
    summary: String,
    studyFinalized: Boolean,
    saveAction: LocalSaveAction,
    canFinish: Boolean,
    canAddSessions: Boolean,
    summaryValid: Boolean,
    onSummaryChange: (String) -> Unit,
    onAddMoreSessions: () -> Unit
) {
    SurfaceCard {
        Text(
            text = stringResource(R.string.study_finished),
            modifier = Modifier.semantics { heading() },
            style = StudyTextStyles.heroTitle,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
        Text(
            text = stringResource(R.string.study_finished_duration, completedStudyMinutes),
            style = StudyTextStyles.body,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        StudyTextField(
            value = summary,
            enabled = !saveAction.saving,
            isError = !summaryValid,
            supportingText = stringResource(R.string.study_description_limit, MAX_DESCRIPTION_LENGTH)
                .takeIf { !summaryValid },
            onValueChange = onSummaryChange,
            label = stringResource(R.string.study_summary),
            placeholder = stringResource(R.string.study_summary_hint),
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
            fieldModifier = Modifier.keepVisibleWhileTyping()
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        LocalSaveFeedback(saveAction, R.string.pomodoro_save_failed)
        PrimaryButton(
            text = stringResource(
                if (saveAction.saving) {
                    R.string.register_study_saving
                } else if (studyFinalized) {
                    R.string.study_finalized
                } else {
                    R.string.finish_study
                }
            ),
            onClick = saveAction::submit,
            enabled = !studyFinalized && canFinish && !saveAction.saving,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        SecondaryButton(
            text = stringResource(R.string.add_more_sessions),
            onClick = onAddMoreSessions,
            enabled = canAddSessions && !saveAction.saving,
            onCard = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (!canAddSessions) {
            Text(
                text = stringResource(R.string.pomodoro_total_limit, MAX_TIMER_MINUTES),
                modifier = Modifier.padding(top = MaterialTheme.spacing.small),
                style = StudyTextStyles.secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

    }
}
