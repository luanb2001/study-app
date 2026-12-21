package com.example.myapplication.feature.pomodoro.ui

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
import com.example.myapplication.ui.theme.SuccessGreen
import com.example.myapplication.ui.theme.spacing
import com.example.myapplication.ui.theme.tabularNumbers
import java.util.UUID

private const val RING_WIDTH_SHARE = 0.72f
private val MAX_RING_SIZE = 260.dp

/** From 100 minutes on, the time has five digits and uses a smaller size to stay inside the ring. */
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.Top
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Long subjects wrap to two lines instead of shrinking the timer below.
                Text(
                    text = subject,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                // While the timer shows, the session count is under the ring; it is not repeated here.

            }
            Spacer(Modifier.size(48.dp))
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        if (phase == PomodoroPhase.COMPLETED) {
            if (subjectNeedsCorrection) {
                OutlinedTextField(
                    value = correctedSubject,
                    enabled = !saveAction.saving,
                    onValueChange = { correctedSubject = it },
                    label = { Text(stringResource(R.string.sync_field_subject)) },
                    supportingText = { Text(stringResource(R.string.study_subject_limit, MAX_SUBJECT_LENGTH)) },
                    modifier = Modifier.fillMaxWidth().keepVisibleWhileTyping()
                )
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(MaterialTheme.spacing.extraLarge),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.shapes.large
                            )
                            .padding(4.dp)
                    ) {
                        listOf(
                            PomodoroPhase.STUDY to R.string.pomodoro_study,
                            PomodoroPhase.BREAK to R.string.pomodoro_break

                        ).forEach { (phaseOption, labelResource) ->
                            val selected = phase == phaseOption
                            Surface(
                                modifier = Modifier.weight(1f),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = MaterialTheme.shapes.large
                            ) {
                                Text(
                                    text = stringResource(labelResource),
                                    modifier = Modifier.padding(vertical = MaterialTheme.spacing.small),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }

                    }

                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

                    val phaseDuration = (if (phase == PomodoroPhase.BREAK) {
                        breakMinutes
                    } else {
                        studyMinutes
                    }) * 60
                    val progress = (phaseDuration - remainingSeconds)
                        .coerceIn(0, phaseDuration)
                        .toFloat() / phaseDuration
                    val ringColor = if (phase == PomodoroPhase.BREAK) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        SuccessGreen
                    }
                    val ringTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    // The ring follows the screen width, so small phones and large fonts keep it whole.
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val ringSize = (this.maxWidth * RING_WIDTH_SHARE).coerceAtMost(MAX_RING_SIZE)
                        Box(
                            modifier = Modifier.size(ringSize),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 10.dp.toPx()
                                drawCircle(
                                    color = ringTrackColor,
                                    style = Stroke(width = strokeWidth)
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = progress * 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stringResource(
                                        R.string.pomodoro_time_format,
                                        remainingSeconds / 60,
                                        remainingSeconds % 60
                                    ),
                                    style = (
                                        if (remainingSeconds >= LONG_TIMER_SECONDS) {
                                            MaterialTheme.typography.displayMedium
                                        } else {
                                            MaterialTheme.typography.displayLarge
                                        }
                                    ).tabularNumbers,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = stringResource(
                                        R.string.pomodoro_time_total,
                                        phaseDuration / 60,
                                        0
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                    }

                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

                    Text(
                        text = stringResource(
                            R.string.pomodoro_session_count,
                            currentSession,
                            sessionCount
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(onClick = { resetPomodoro() }) {
                                Icon(
                                    Icons.Default.RestartAlt,
                                    contentDescription = stringResource(R.string.reset)
                                )
                            }
                            Text(
                                stringResource(R.string.reset),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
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
                            modifier = Modifier.size(68.dp),
                            shape = androidx.compose.foundation.shape.CircleShape,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = stringResource(

                                    when {
                                        isRunning -> R.string.pause
                                        session != null -> R.string.resume_study
                                        else -> R.string.start
                                    }

                                ),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back)
                                )
                            }
                            Text(
                                stringResource(R.string.back),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (phase != PomodoroPhase.COMPLETED) {
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                val nextPhase = if (phase == PomodoroPhase.STUDY) {
                    R.string.pomodoro_break
                } else {
                    R.string.pomodoro_study
                }
                val nextDuration = if (phase == PomodoroPhase.STUDY) {
                    breakMinutes
                } else {
                    studyMinutes
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(MaterialTheme.spacing.medium),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(MaterialTheme.spacing.small))
                        Text(
                            text = stringResource(
                                R.string.pomodoro_next_phase,
                                stringResource(nextPhase),
                                nextDuration
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(MaterialTheme.spacing.large)) {
                    Text(
                        text = stringResource(R.string.configuration),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (exceedsCycleLimit && !configurationLocked) {
                        Text(
                            text = stringResource(R.string.pomodoro_total_limit, MAX_TIMER_MINUTES),
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                    ) {
                        NumberInputField(
                            label = stringResource(R.string.study_duration_short),
                            value = studyMinutesText,
                            enabled = !configurationLocked,
                            onValueChange = { studyMinutesText = it },
                            isError = validStudyMinutes == null,
                            supportingText = durationValidationMessage
                                .takeIf { validStudyMinutes == null },
                            modifier = Modifier.weight(1f)
                        )
                        NumberInputField(
                            label = stringResource(R.string.break_duration_short),
                            value = breakMinutesText,
                            enabled = !configurationLocked,
                            onValueChange = { breakMinutesText = it },
                            isError = validBreakMinutes == null,
                            supportingText = durationValidationMessage
                                .takeIf { validBreakMinutes == null },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
                    NumberInputField(
                        label = stringResource(R.string.number_of_sessions),
                        value = sessionCountText,
                        enabled = !configurationLocked,
                        onValueChange = { sessionCountText = it },
                        isError = validSessionCount == null,
                        supportingText = if (validSessionCount == null) {
                            stringResource(R.string.pomodoro_sessions_validation)
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

    }
}

@Composable
fun PomodoroPictureInPictureScreen(session: PomodoroSessionState?, modifier: Modifier = Modifier) {
    val activeSession = session?.takeIf { it.phase != PomodoroPhase.COMPLETED }
    val remainingSeconds = rememberRemainingSeconds(activeSession)
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface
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
                    style = MaterialTheme.typography.titleSmall,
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(
                    R.string.pomodoro_time_format,
                    remainingSeconds / 60,
                    remainingSeconds % 60
                ),
                style = MaterialTheme.typography.headlineMedium.tabularNumbers,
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(MaterialTheme.spacing.large),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.study_finished),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
            Text(
                text = stringResource(R.string.study_finished_duration, completedStudyMinutes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))
            Button(
                onClick = onAddMoreSessions,
                enabled = canAddSessions && !saveAction.saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.add_more_sessions))
            }
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
            if (!canAddSessions) {
                Text(stringResource(R.string.pomodoro_total_limit, MAX_TIMER_MINUTES))
            }

            OutlinedTextField(
                value = summary,
                enabled = !saveAction.saving,
                isError = !summaryValid,
                supportingText = {
                    if (!summaryValid) {
                        Text(stringResource(R.string.study_description_limit, MAX_DESCRIPTION_LENGTH))
                    }
                },
                onValueChange = onSummaryChange,
                modifier = Modifier.fillMaxWidth().keepVisibleWhileTyping(),
                label = { Text(stringResource(R.string.study_summary)) },
                placeholder = { Text(stringResource(R.string.study_summary_hint)) },
                minLines = 3
            )
            Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

            LocalSaveFeedback(saveAction, R.string.pomodoro_save_failed)
            Button(
                onClick = saveAction::submit,
                enabled = !studyFinalized && canFinish && !saveAction.saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(

                        if (saveAction.saving) {
                            R.string.register_study_saving
                        } else if (studyFinalized) {
                            R.string.study_finalized
                        } else {
                            R.string.finish_study
                        }

                    )
                )
            }
        }
    }
}
