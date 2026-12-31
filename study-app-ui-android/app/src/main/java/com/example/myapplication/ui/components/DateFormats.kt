package com.example.myapplication.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun appLocale(): Locale {
    val languageTag = stringResource(R.string.app_language_tag)

    return remember(languageTag) { Locale.forLanguageTag(languageTag) }
}

@Composable
fun dateFormatter(@StringRes pattern: Int): DateTimeFormatter {
    val datePattern = stringResource(pattern)
    val locale = appLocale()

    return remember(datePattern, locale) { DateTimeFormatter.ofPattern(datePattern, locale) }
}
