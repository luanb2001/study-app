package com.example.myapplication.core.data

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

private const val LANGUAGE_PREFERENCE_KEY = "app_language"

/** Android 13 keeps the language of each app; on older versions the app keeps it and applies it to its contexts. */
object AppLanguageStore {
    private val systemKeepsLanguage = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    @Volatile
    private var appliedLanguage = AppLanguage.SYSTEM

    fun current(context: Context): AppLanguage {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && this.systemKeepsLanguage) {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            return AppLanguage.fromTag(if (locales.isEmpty) null else locales[0].toLanguageTag())
        }

        return AppLanguage.fromTag(
            context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getString(LANGUAGE_PREFERENCE_KEY, null)
        )
    }

    /** Returns true when the caller must recreate the screen, because Android does not do it. */
    fun select(context: Context, language: AppLanguage): Boolean {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && this.systemKeepsLanguage) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                LocaleList.forLanguageTags(language.languageTag.orEmpty())
            return false
        }

        context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(LANGUAGE_PREFERENCE_KEY, language.languageTag)
            .apply()
        return true
    }

    fun localizedContext(context: Context): Context {

        if (this.systemKeepsLanguage) return context

        val language = this.current(context)
        this.appliedLanguage = language
        return this.localizedContext(context, language)
    }

    internal fun localizedContext(context: Context, language: AppLanguage): Context {
        val languageTag = language.languageTag ?: return context
        // Only the language is set: a full copy would freeze the orientation, the size and the dark theme.
        val configuration = Configuration().apply { setLocale(Locale.forLanguageTag(languageTag)) }

        return context.createConfigurationContext(configuration)
    }

    fun requestLanguageTag(): String = this.appliedLanguage.languageTag ?: Locale.getDefault().toLanguageTag()
}
