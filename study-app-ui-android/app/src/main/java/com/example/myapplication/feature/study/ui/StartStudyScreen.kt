package com.example.myapplication.feature.study.ui

import com.example.myapplication.ui.design.LocalFloatingBarClearance
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.StudyTextField
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.components.SurfaceCard
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.myapplication.R
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardStudyAvailability
import com.example.myapplication.feature.study.domain.FlashcardStudyCheck
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.studySubjectKey
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.myapplication.ui.components.keepVisibleWhileTyping
import com.example.myapplication.feature.study.domain.model.MAX_TIMER_MINUTES
import com.example.myapplication.feature.study.domain.model.MAX_SUBJECT_LENGTH
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import com.example.myapplication.feature.study.domain.model.fitsStudyDuration
import com.example.myapplication.ui.components.NumberInputField
import com.example.myapplication.ui.theme.spacing

/** Typing changes the subject at each letter; the server is asked only after this pause. */
private const val CHECK_DELAY_MILLIS = 500L

private data class StudyConfiguration(
    val subject: String,
    val studyMinutes: Int,
    val breakMinutes: Int,
    val sessions: Int
)

@Composable
fun StartStudyScreen(
    modifier: Modifier = Modifier,
    onStartStudy: (
        subject: String,
        durationMinutes: Int,
        breakMinutes: Int,
        sessions: Int
    ) -> Unit = { _, _, _, _ -> },
    onStartFlashcards: (subject: String) -> Unit,
    studyRepository: StudyRepository,
    flashcardGenerator: FlashcardGenerator?,
    notionPageSourceProvider: NotionPageSourceProvider?,
    onBack: () -> Unit = {},
    initialSubject: String = "",
    canStartStudy: Boolean = true
) {
    var subject by rememberSaveable {
        mutableStateOf(initialSubject)
    }

    var duration by rememberSaveable { mutableStateOf("25") }
    var breakDuration by rememberSaveable { mutableStateOf("5") }
    var sessionCount by rememberSaveable { mutableStateOf("4") }
    val durationMinutes = duration.toIntOrNull()
    val breakDurationMinutes = breakDuration.toIntOrNull()
    val sessions = sessionCount.toIntOrNull()
    val exceedsTotal = durationMinutes != null && sessions != null &&
        durationMinutes.toLong() * sessions > MAX_TIMER_MINUTES
    val configuration = when {
        !isValidStudySubject(subject.trim()) -> null
        durationMinutes == null || durationMinutes !in 1..MAX_TIMER_MINUTES -> null
        breakDurationMinutes == null || breakDurationMinutes !in 1..MAX_TIMER_MINUTES -> null
        sessions == null || !fitsStudyDuration(durationMinutes, sessions) -> null
        else -> StudyConfiguration(
            subject = subject.trim(),
            studyMinutes = durationMinutes,
            breakMinutes = breakDurationMinutes,
            sessions = sessions
        )
    }

    // The card's title names the field for the screen reader.
    val subjectLabel = stringResource(R.string.start_study_prompt)
    val trimmedSubject = subject.trim()
    val subjectKey = studySubjectKey(trimmedSubject)
    val sources = studyRepository.subjectNotionSources().filter { studySubjectKey(it.subject) == subjectKey }
    val studies = studyRepository.forSubject(trimmedSubject)
    val savedCards = studyRepository.flashcards().count { studySubjectKey(it.subject) == subjectKey }
    var linkingSubject by rememberSaveable { mutableStateOf<String?>(null) }
    var checkAttempt by remember { mutableIntStateOf(0) }
    val localAvailability = FlashcardStudyCheck.local(savedCards, studies, sources, flashcardGenerator != null)
    // Keyed by the material, so the result of another subject is never shown for this one.
    val measured = key(subjectKey, studies, sources, checkAttempt) {
        produceState<FlashcardStudyAvailability>(FlashcardStudyAvailability.Checking, localAvailability) {

            if (localAvailability == null && flashcardGenerator != null) {
                // Waits for the typing to stop before asking the server.
                delay(CHECK_DELAY_MILLIS)
                this.value = FlashcardStudyCheck.measure(trimmedSubject, studies, sources, flashcardGenerator)
            }

        }.value
    }
    val availability = localAvailability ?: measured
    // Starts on the Pomodoro: the check may end just as the button is tapped, and must not change what it opens.
    var chosenMethod by rememberSaveable { mutableStateOf(StudyMethod.POMODORO) }
    val method = if (availability.isAvailable) chosenMethod else StudyMethod.POMODORO
    val connections by produceState<List<NotionConnection>?>(null, notionPageSourceProvider, linkingSubject) {
        this.value = notionPageSourceProvider?.notionConnections()?.getOrNull()
    }
    val coroutineScope = rememberCoroutineScope()
    val canStart = canStartStudy && when (method) {
        StudyMethod.POMODORO -> configuration != null
        StudyMethod.FLASHCARDS -> isValidStudySubject(trimmedSubject)
    }

    linkingSubject?.takeIf { notionPageSourceProvider != null }?.let { linking ->
        NotionLinkDialog(
            subject = linking,
            sources = sources,
            notionPageSourceProvider = checkNotNull(notionPageSourceProvider),
            onSave = { connectionId, pages -> studyRepository.replaceNotionPages(linking, connectionId, pages) },
            onDismiss = { linkingSubject = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState()).padding(bottom = LocalFloatingBarClearance.current)
            .padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.Top
    ) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RoundIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBack
            )

            Text(
                text = stringResource(R.string.start_study_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))

        Text(
            text = stringResource(R.string.start_study_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp
        ) {
            Column(modifier = Modifier.padding(MaterialTheme.spacing.large)) {
                Text(
                    text = stringResource(R.string.start_study_prompt),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
                StudyTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = null,
                    isError = subject.trim().length > MAX_SUBJECT_LENGTH,
                    supportingText = (stringResource(R.string.study_subject_limit, MAX_SUBJECT_LENGTH)).takeIf { subject.trim().length > MAX_SUBJECT_LENGTH },
                    modifier = Modifier.fillMaxWidth(),
                    fieldModifier = Modifier.keepVisibleWhileTyping().semantics { contentDescription = subjectLabel },
                    placeholder = stringResource(R.string.subject_example),
                    singleLine = true
                )
            }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        NotionSourcesCard(
            sources = sources,
            connections = connections,
            canLink = notionPageSourceProvider != null,
            onLink = { linkingSubject = trimmedSubject },
            onUnlink = { source -> coroutineScope.launch { studyRepository.unlinkNotionPage(source.id) } },
            emptyText = stringResource(
                if (isValidStudySubject(trimmedSubject)) R.string.study_notion_empty else R.string.study_notion_subject_first
            ),
            linkEnabled = isValidStudySubject(trimmedSubject)
        )

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp
        ) {
            Column(
                modifier = Modifier.padding(MaterialTheme.spacing.large),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)
            ) {
                Text(
                    text = stringResource(R.string.study_method_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StudyMethodChoice(method, availability.isAvailable, onSelect = { chosenMethod = it })
                FlashcardAvailabilityMessage(availability, onRetry = { checkAttempt += 1 })

                if (method == StudyMethod.FLASHCARDS) {
                    Text(
                        stringResource(R.string.study_flashcards_help),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    PomodoroFields(
                        duration = duration,
                        onDurationChange = { duration = it },
                        breakDuration = breakDuration,
                        onBreakDurationChange = { breakDuration = it },
                        sessionCount = sessionCount,
                        onSessionCountChange = { sessionCount = it },
                        exceedsTotal = exceedsTotal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        PrimaryButton(
            onClick = {

                if (method == StudyMethod.FLASHCARDS) {
                    onStartFlashcards(trimmedSubject)
                    return@PrimaryButton
                }

                configuration?.let {
                    onStartStudy(
                        it.subject,
                        it.studyMinutes,
                        it.breakMinutes,
                        it.sessions
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = canStart
        ) {
            Text(stringResource(R.string.start_study))
        }
    }
}

@Composable
private fun PomodoroFields(
    duration: String,
    onDurationChange: (String) -> Unit,
    breakDuration: String,
    onBreakDurationChange: (String) -> Unit,
    sessionCount: String,
    onSessionCountChange: (String) -> Unit,
    exceedsTotal: Boolean
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
        ) {
            NumberInputField(
                label = stringResource(R.string.study_duration_short),
                value = duration,
                onValueChange = onDurationChange,
                modifier = Modifier.weight(1f)
            )
            NumberInputField(
                label = stringResource(R.string.break_duration_short),
                value = breakDuration,
                onValueChange = onBreakDurationChange,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
        NumberInputField(
            label = stringResource(R.string.number_of_sessions),
            value = sessionCount,
            onValueChange = onSessionCountChange,
            isError = exceedsTotal,
            supportingText = stringResource(R.string.pomodoro_total_limit, MAX_TIMER_MINUTES)
                .takeIf { exceedsTotal },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
