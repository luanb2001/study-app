package com.example.myapplication.feature.profile.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.ui.design.PrimaryButton
import com.example.myapplication.ui.design.QuietButton
import com.example.myapplication.ui.design.SecondaryButton
import com.example.myapplication.ui.theme.StudyTextStyles
import com.example.myapplication.ui.theme.spacing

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

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun ProfileSettingsSheet(
    themeMode: AppThemeMode,
    language: AppLanguage,
    accountEmail: String?,
    showNotionAccounts: Boolean,
    notionAccountCount: Int?,
    onDismiss: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenNotionAccounts: () -> Unit,
    onOpenAbout: () -> Unit,
    onCreateAccount: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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
                onClick = onOpenTheme
            )
            SettingsOption(
                icon = Icons.Outlined.Language,
                title = stringResource(R.string.profile_language),
                value = languageLabel(language),
                onClick = onOpenLanguage
            )
            SettingsOption(
                icon = Icons.Outlined.Notifications,
                title = stringResource(R.string.notifications),
                onClick = {
                    onDismiss()
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                    )
                }
            )

            if (showNotionAccounts) {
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
                        onDismiss()
                        onOpenNotionAccounts()
                    }
                )
            }

            SettingsOption(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.profile_about),
                onClick = {
                    onDismiss()
                    onOpenAbout()
                }
            )

            if (accountEmail == null) {
                PrimaryButton(
                    text = stringResource(R.string.trial_create_account),
                    onClick = {
                        onDismiss()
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
                        onDismiss()
                        onSignOut()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    onCard = true
                )
                QuietButton(
                    text = stringResource(R.string.account_delete),
                    onClick = {
                        onDismiss()
                        onDeleteAccount()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentColor = MaterialTheme.colorScheme.error
                )
            }

        }
    }
}

@Composable
internal fun SignOutConfirmationDialog(accountEmail: String, onDismiss: () -> Unit, onSignOut: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.account_sign_out_confirm_title)) },
        text = { Text(stringResource(R.string.account_sign_out_confirm_message, accountEmail)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onSignOut()
                }
            ) {
                Text(stringResource(R.string.account_sign_out_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
internal fun ThemeOptionsDialog(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsChoiceDialog(
        title = stringResource(R.string.profile_theme),
        description = stringResource(R.string.profile_theme_description),
        options = listOf(AppThemeMode.LIGHT, AppThemeMode.DARK, AppThemeMode.SYSTEM),
        selected = themeMode,
        label = { stringResource(themeModeLabel(it)) },
        icon = ::themeModeIcon,
        onSelect = onThemeModeChange,
        onDismiss = onDismiss
    )
}

@Composable
internal fun LanguageOptionsDialog(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    SettingsChoiceDialog(
        title = stringResource(R.string.profile_language),
        description = stringResource(R.string.profile_language_description),
        options = AppLanguage.entries,
        selected = language,
        label = { languageLabel(it) },
        onSelect = onLanguageChange,
        onDismiss = onDismiss
    )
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
internal fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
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
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.confirm))
            }
        }
    )
}
