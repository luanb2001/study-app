package com.example.myapplication.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.example.myapplication.R
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Language of the texts on screen, so that dates never come in a language the app is not translated to. */
@Composable
fun appLocale(): Locale {
    val languageTag = stringResource(R.string.app_language_tag)

    return remember(languageTag) { Locale.forLanguageTag(languageTag) }
}

/** Formats dates with a pattern from the resources, which each language orders in its own way. */
@Composable
fun dateFormatter(@StringRes pattern: Int): DateTimeFormatter {
    val datePattern = stringResource(pattern)
    val locale = appLocale()

    return remember(datePattern, locale) { DateTimeFormatter.ofPattern(datePattern, locale) }
}
