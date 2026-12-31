package com.example.myapplication.feature.profile.ui

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.components.SurfaceTone
import com.example.myapplication.ui.components.dateFormatter
import com.example.myapplication.ui.design.ActivityGrid
import com.example.myapplication.ui.design.HeroCard
import com.example.myapplication.ui.design.HeroPrimaryButton
import com.example.myapplication.ui.design.LocalFloatingBarClearance
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.design.RoundIconButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.theme.StudyExtraColors
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.studyColors
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.outlined.Link
import com.example.myapplication.ui.components.StatTile
import com.example.myapplication.ui.components.SurfaceCard
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.repository.StudyRepository
import com.example.myapplication.ui.components.EmptyState
import com.example.myapplication.ui.theme.spacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Year
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

@Composable
@OptIn(ExperimentalMaterial3Api::class)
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
    val context = LocalContext.current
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
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.spacing.large)
                    .padding(bottom = MaterialTheme.spacing.large)
            ) {
                Text(
                    text = stringResource(R.string.profile_settings),
                    style = StudyTextStyles.screenTitle,
                    modifier = Modifier.padding(vertical = MaterialTheme.spacing.medium).semantics { heading() }
                )
                SettingsOption(
                    icon = themeModeIcon(themeMode),
                    title = stringResource(R.string.profile_theme),
                    value = stringResource(themeModeLabel(themeMode)),
                    onClick = { showThemeOptions = true }
                )
                SettingsOption(
                    icon = Icons.Outlined.Language,
                    title = stringResource(R.string.profile_language),
                    value = languageLabel(language),
                    onClick = { showLanguageOptions = true }
                )
                SettingsOption(
                    icon = Icons.Outlined.Notifications,
                    title = stringResource(R.string.notifications),
                    onClick = {
                        showSettings = false
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                        )
                    }
                )

                if (notionProvider != null) {
                    SettingsOption(
                        icon = Icons.Outlined.Link,
                        title = stringResource(R.string.notion_accounts_title),
                        value = notionAccountCount?.let { count ->
                            if (count == 0) {
                                stringResource(R.string.notion_accounts_none)
                            } else {
                                pluralStringResource(R.plurals.notion_accounts_count, count, count)
                            }
                        },
                        onClick = {
                            showSettings = false
                            onOpenNotionAccounts()
                        }
                    )
                }

                SettingsOption(
                    icon = Icons.Outlined.Info,
                    title = stringResource(R.string.profile_about),
                    onClick = {
                        showSettings = false
                        showAbout = true
                    }
                )
                
                if (accountEmail == null) {
                    PrimaryButton(
                        text = stringResource(R.string.trial_create_account),
                        onClick = {
                            showSettings = false
                            onCreateAccount()
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.account_signed_in_as, accountEmail),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = MaterialTheme.spacing.medium),
                        style = StudyTextStyles.secondary,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SecondaryButton(
                        text = stringResource(R.string.account_sign_out),
                        onClick = {
                            showSettings = false
                            showSignOutConfirmation = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        onCard = true
                    )
                    QuietButton(
                        text = stringResource(R.string.account_delete),
                        onClick = {
                            showSettings = false
                            onDeleteAccount()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        contentColor = MaterialTheme.colorScheme.error
                    )
                }

            }
        }
    }

    if (showSignOutConfirmation && accountEmail != null) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmation = false },
            title = { Text(stringResource(R.string.account_sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.account_sign_out_confirm_message, accountEmail)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirmation = false
                        onSignOut()
                    }
                ) {
                    Text(stringResource(R.string.account_sign_out_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmation = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showThemeOptions) {
        SettingsChoiceDialog(
            title = stringResource(R.string.profile_theme),
            description = stringResource(R.string.profile_theme_description),
            options = listOf(AppThemeMode.LIGHT, AppThemeMode.DARK, AppThemeMode.SYSTEM),
            selected = themeMode,
            label = { stringResource(themeModeLabel(it)) },
            icon = ::themeModeIcon,
            onSelect = onThemeModeChange,
            onDismiss = { showThemeOptions = false }
        )
    }

    if (showLanguageOptions) {
        SettingsChoiceDialog(
            title = stringResource(R.string.profile_language),
            description = stringResource(R.string.profile_language_description),
            options = AppLanguage.entries,
            selected = language,
            label = { languageLabel(it) },
            onSelect = onLanguageChange,
            onDismiss = { showLanguageOptions = false }
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.profile_about),
                        modifier = Modifier.padding(start = MaterialTheme.spacing.small)
                    )
                }
            },
            text = {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Transparent
                    )
                ) {
                    Text(
                        text = stringResource(R.string.profile_about_description),
                        modifier = Modifier.padding(MaterialTheme.spacing.large),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(stringResource(R.string.confirm))
                }
            }
        )
    }

}

/** Avatar, title and how the app is being used: with an account or in local mode. */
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

/** A soft rounded square, the avatar's own shape. */
private val AvatarShape = RoundedCornerShape(18.dp)

/** The streak leads the mosaic: the one number shown large, on the soft tone. */
@Composable
private fun StreakCard(streakDays: Int) {
    SurfaceCard(tone = SurfaceTone.TONAL) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(
                    text = stringResource(R.string.profile_study_streak),
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = streakDays.toString(),
                    style = StudyTextStyles.timer.copy(fontSize = 40.sp, lineHeight = 44.sp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.streak_days),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Icon(
                Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

@Composable
private fun ActivityHeatmapCard(
    year: Int,
    today: LocalDate,
    sessionCounts: Map<LocalDate, Int>,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit
) {
    val calendarYear = Year.of(year)
    val firstDay = calendarYear.atDay(1)
    val lastDay = calendarYear.atDay(calendarYear.length())
    val firstWeek = firstDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val lastWeek = lastDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekCount = (ChronoUnit.DAYS.between(firstWeek, lastWeek) / 7 + 1).toInt()
    val weeks = List(weekCount) { week ->
        List(7) { day ->
            val date = firstWeek.plusDays(week * 7L + day)

            if (date.year == year) activityLevel(sessionCounts[date] ?: 0) else null
        }
    }
    val total = sessionCounts.values.sum()

    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.profile_activity_title),
                    modifier = Modifier.semantics { heading() },
                    style = StudyTextStyles.cardTitle
                )
                Text(
                    text = stringResource(R.string.profile_contributions_in_year_label, year),
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RoundIconButton(
                icon = Icons.Outlined.ChevronLeft,
                contentDescription = stringResource(R.string.profile_previous_year),
                onClick = onPreviousYear,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
            Spacer(Modifier.width(8.dp))
            RoundIconButton(
                icon = Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.profile_next_year),
                onClick = onNextYear,
                enabled = year < today.year,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        }
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.small))
        Text(
            text = stringResource(R.string.profile_activity_description),
            style = StudyTextStyles.secondary,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacing.large))

        if (sessionCounts.isEmpty()) {
            EmptyState(R.string.profile_activity_empty, year)
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // A whole year fits the card: 5 dp squares at least, larger when there is room.
                val cell = ((maxWidth - ACTIVITY_GAP * (weekCount - 1)) / weekCount).coerceIn(5.dp, 10.dp)

                Column {
                    MonthLabels(calendarYear, firstWeek, cell + ACTIVITY_GAP)
                    ActivityGrid(
                        weeks = weeks,
                        description = stringResource(R.string.profile_contributions_in_year, total, year),
                        cell = cell,
                        gap = ACTIVITY_GAP
                    )
                }
            }

            Spacer(modifier = Modifier.height(MaterialTheme.spacing.medium))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.profile_less),
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(4.dp))

                for (level in 0 until StudyExtraColors.ActivityLevels) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(MaterialTheme.studyColors.activityLevel(level), RoundedCornerShape(2.dp))
                    )
                }

                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.profile_more),
                    style = StudyTextStyles.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val ACTIVITY_GAP = 1.dp

/** 0 sessions, 1, 2, 3–4 and 5 or more. */
private fun activityLevel(sessions: Int): Int = when {
    sessions <= 0 -> 0
    sessions == 1 -> 1
    sessions == 2 -> 2
    sessions <= 4 -> 3
    else -> 4
}

/**
 * Month initials above the columns where each month starts. Placed from December backwards, a month is left
 * out only when its name would touch the next one, so the latest months, the current one included, always show.
 */
@Composable
private fun MonthLabels(year: Year, firstWeek: LocalDate, columnStep: androidx.compose.ui.unit.Dp) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = StudyTextStyles.label
    val monthFormatter = dateFormatter(R.string.date_format_month_abbreviation)
    val labels = remember(year, firstWeek, columnStep, textMeasurer, style, density, monthFormatter) {
        var nextStart: androidx.compose.ui.unit.Dp? = null

        (12 downTo 1).mapNotNull { monthNumber ->
            val monthDate = year.atMonth(monthNumber).atDay(1)
            val text = monthDate.format(monthFormatter).removeSuffix(".")
            val x = columnStep * (ChronoUnit.DAYS.between(firstWeek, monthDate).toInt() / 7)
            val width = with(density) { textMeasurer.measure(text, style).size.width.toDp() }
            val limit = nextStart

            if (limit != null && x + width + MONTH_LABEL_GAP > limit) return@mapNotNull null

            nextStart = x
            text to x
        }
    }

    Box(Modifier.fillMaxWidth().height(18.dp).clearAndSetSemantics {}) {

        for ((text, x) in labels) {
            Text(
                text = text,
                modifier = Modifier.offset(x = x),
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

    }
}

private val MONTH_LABEL_GAP = 4.dp

@Composable
private fun ProfileStatCard(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    SurfaceCard(modifier = modifier) {
        StatTile(value = value, label = label, icon = icon)
    }
}

@Composable
private fun <T> SettingsChoiceDialog(
    title: String,
    description: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    icon: ((T) -> ImageVector)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.selectableGroup().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
            ) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .selectable(
                                selected = option == selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(option) }
                            )
                            .padding(horizontal = MaterialTheme.spacing.medium),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        icon?.let {
                            Icon(
                                imageVector = it(option),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = MaterialTheme.spacing.medium)
                            )
                        }
                        Text(
                            text = label(option),
                            modifier = Modifier.weight(1f).padding(end = MaterialTheme.spacing.medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        RadioButton(selected = option == selected, onClick = null)
                    }
                }

            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.profile_theme_done))
            }
        }
    )
}

@Composable
private fun languageLabel(language: AppLanguage): String =
    language.nativeName ?: stringResource(R.string.profile_theme_system)

@Composable
private fun SettingsOption(
    icon: ImageVector,
    title: String,
    value: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = MaterialTheme.spacing.medium)
        ) {
            Text(title, style = StudyTextStyles.body)
            value?.let {
                Text(
                    text = it,
                    style = StudyTextStyles.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun themeModeIcon(mode: AppThemeMode): ImageVector = when (mode) {
    AppThemeMode.DARK -> Icons.Outlined.DarkMode
    AppThemeMode.LIGHT -> Icons.Outlined.LightMode
    AppThemeMode.SYSTEM -> Icons.Outlined.Contrast
}

private fun themeModeLabel(mode: AppThemeMode): Int = when (mode) {
    AppThemeMode.DARK -> R.string.profile_theme_dark
    AppThemeMode.LIGHT -> R.string.profile_theme_light
    AppThemeMode.SYSTEM -> R.string.profile_theme_system
}

