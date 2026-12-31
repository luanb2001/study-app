package com.example.myapplication.core.data

/** The names are in their own language, so anyone finds theirs whatever language the app is in. */
enum class AppLanguage(val languageTag: String?, val nativeName: String?) {
    SYSTEM(null, null),
    PORTUGUESE("pt-BR", "Português (Brasil)"),
    ENGLISH("en", "English"),
    SPANISH("es", "Español");

    companion object {
        fun fromTag(languageTag: String?): AppLanguage {
            val language = languageTag?.substringBefore('-') ?: return SYSTEM

            return entries.firstOrNull { it.languageTag?.substringBefore('-') == language } ?: SYSTEM
        }
    }
}
