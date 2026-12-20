package com.example.myapplication.feature.study.data.local

import android.content.Context

/** Remembers, per account on this device, the permission to send study data for flashcard generation. */
class FlashcardConsentStore(context: Context, private val accountId: String) {
    private val sharedPreferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun isGranted(): Boolean = this.sharedPreferences.getBoolean(this.accountId, false)

    fun grant() = this.sharedPreferences.edit().putBoolean(this.accountId, true).apply()

    fun clear(): Boolean = this.sharedPreferences.edit().remove(this.accountId).commit()

    private companion object {
        const val PREFERENCES_NAME = "flashcard_generation_consent"
    }
}
