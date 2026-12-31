package com.example.myapplication.feature.profile.ui

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.design.HeroCard
import com.example.myapplication.ui.design.HeroPrimaryButton
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing
import java.time.LocalDate

@Composable
fun ProfileScreen(
    studyRepository: StudyRepository,
    modifier: Modifier = Modifier,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    accountEmail: String? = null,
    trialDaysRemaining: Int? = null,
    onCreateAccount: () -> Unit = {},
    notionPageSourceProvider: NotionPageSourceProvider? = null,
    onOpenNotionAccounts: () -> Unit = {}
) {
    val today = LocalDate.now()
    var selectedYear by remember { mutableIntStateOf(today.year) }
    // Changing the language recreates the screen, which must come back with the same dialog open.
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showLanguageOptions by rememberSaveable { mutableStateOf(false) }
    var showThemeOptions by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showSignOutConfirmation by remember { mutableStateOf(false) }
    val entries = studyRepository.all()
    val progressSummary = studyRepository.progressSummary()
    val totalSessions = entries.sumOf { it.sessionCount }
    val reviewCount = studyRepository.reviewSchedules().size
    // Only with an account; the count is loaded when the settings open.
    val notionProvider = notionPageSourceProvider.takeIf { accountEmail != null }
    val notionAccountCount by produceState(notionProvider?.cachedNotionConnections()?.size, notionProvider, showSettings) {

        if (showSettings && notionProvider != null) {
            this.value = notionProvider.notionConnections().getOrNull()?.size ?: this.value
        }

    }
    val sessionCounts = remember(entries, selectedYear) {
        entries
            .filter { it.date.year == selectedYear }
            .groupBy { it.date }
            .mapValues { (_, dayEntries) -> dayEntries.sumOf { it.sessionCount } }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.spacing.large)
            .padding(top = MaterialTheme.spacing.large, bottom = LocalFloatingBarClearance.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfileHeader(accountEmail, onSettings = { showSettings = true })

        if (accountEmail == null) {
            HeroCard {
                Text(
                    text = stringResource(R.string.trial_account_title),
                    modifier = Modifier.semantics { heading() },
                    style = StudyTextStyles.subtitle
                )
                trialDaysRemaining?.let { days ->
                    Text(
                        text = stringResource(R.string.trial_days_remaining, days),
                        style = StudyTextStyles.secondary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                HeroPrimaryButton(
                    text = stringResource(R.string.trial_create_account),
                    onClick = onCreateAccount,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        StreakCard(progressSummary.streakDays)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfileStatCard(
                icon = Icons.Outlined.AccessTime,
                value = stringResource(R.string.study_hours_value, progressSummary.monthlyStudyHours),
                label = stringResource(R.string.this_month),
                modifier = Modifier.weight(1f)
            )
            ProfileStatCard(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                value = progressSummary.subjectCount.toString(),
                label = stringResource(R.string.subject_count),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfileStatCard(
                icon = Icons.Outlined.BarChart,
                value = totalSessions.toString(),
                label = stringResource(R.string.profile_sessions),
                modifier = Modifier.weight(1f)
            )
            ProfileStatCard(
                icon = Icons.Outlined.CheckCircle,
                value = reviewCount.toString(),
                label = stringResource(R.string.profile_reviews),
                modifier = Modifier.weight(1f)
            )
        }

        ActivityHeatmapCard(
            year = selectedYear,
            today = today,
            sessionCounts = sessionCounts,
            onPreviousYear = { selectedYear -= 1 },
            onNextYear = { selectedYear += 1 }
        )
    }

    if (showSettings) {
        ProfileSettingsSheet(
            themeMode = themeMode,
            language = language,
            accountEmail = accountEmail,
            showNotionAccounts = notionProvider != null,
            notionAccountCount = notionAccountCount,
            onDismiss = { showSettings = false },
            onOpenTheme = { showThemeOptions = true },
            onOpenLanguage = { showLanguageOptions = true },
            onOpenNotionAccounts = onOpenNotionAccounts,
            onOpenAbout = { showAbout = true },
            onCreateAccount = onCreateAccount,
            onSignOut = { showSignOutConfirmation = true },
            onDeleteAccount = onDeleteAccount
        )
    }

    if (showSignOutConfirmation && accountEmail != null) {
        SignOutConfirmationDialog(
            accountEmail = accountEmail,
            onDismiss = { showSignOutConfirmation = false },
            onSignOut = onSignOut
        )
    }

    if (showThemeOptions) {
        ThemeOptionsDialog(themeMode, onThemeModeChange, onDismiss = { showThemeOptions = false })
    }

    if (showLanguageOptions) {
        LanguageOptionsDialog(language, onLanguageChange, onDismiss = { showLanguageOptions = false })
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

}

@Composable
private fun ProfileHeader(accountEmail: String?, onSettings: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .background(colors.primaryContainer, AvatarShape),
            contentAlignment = Alignment.Center
        ) {
            val initial = accountEmail?.firstOrNull()?.uppercaseChar()

            if (initial == null) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = colors.onPrimaryContainer)
            } else {
                Text(initial.toString(), style = StudyTextStyles.heroTitle, color = colors.onPrimaryContainer)
            }

        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.nav_profile),
                modifier = Modifier.semantics { heading() },
                style = StudyTextStyles.screenTitle,
                color = colors.onBackground
            )
            Text(
                text = if (accountEmail == null) {
                    stringResource(R.string.trial_account_title)
                } else {
                    stringResource(R.string.account_signed_in_as, accountEmail)
                },
                style = StudyTextStyles.secondary,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        RoundIconButton(
            icon = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.profile_settings),
            onClick = onSettings
        )
    }
}

private val AvatarShape = RoundedCornerShape(18.dp)
