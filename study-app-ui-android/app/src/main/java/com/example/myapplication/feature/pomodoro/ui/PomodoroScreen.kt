package com.example.myapplication.feature.pomodoro.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.data.service.PomodoroNotificationService
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.fitsStudyDuration
import com.example.myapplication.feature.study.domain.model.isValidStudyDescription
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.ui.components.NumberInputField
import com.example.myapplication.ui.components.keepVisibleWhileTyping
import com.example.myapplication.ui.components.rememberLocalSaveAction
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PomodoroFill
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import java.util.UUID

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

    fun toggleSession() {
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
            PomodoroCountdown(phase, remainingSeconds, phaseDuration, currentSession, sessionCount)

            Spacer(modifier = Modifier.height(28.dp))

            PomodoroControls(
                isRunning = isRunning,
                hasSession = session != null,
                enabled = session != null || configurationValid,
                onReset = ::resetPomodoro,
                onToggle = ::toggleSession
            )

            Spacer(modifier = Modifier.height(28.dp))

            PomodoroNextPhase(phase, studyMinutes, breakMinutes)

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
