package com.example.myapplication.feature.study.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray

internal class LegacyPreferencesMigration(
    private val context: Context,
    private val sqLiteOpenHelper: SQLiteOpenHelper
) {
    fun migrate() {
        val prefs = this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)

        if (prefs.getBoolean(LEGACY_MIGRATION_KEY, false)) return

        val db = this.sqLiteOpenHelper.writableDatabase
        db.beginTransaction()

        try {
            val studyJson = prefs.getString(LEGACY_STUDIES_KEY, "[]") ?: "[]"
            val studies = JSONArray(studyJson)

            for (index in 0 until studies.length()) {
                val item = studies.getJSONObject(index)
                val study = StudyEntry(
                    date = LocalDate.parse(item.getString("date")),
                    subject = item.getString("subject"),
                    description = item.optString("description"),
                    durationMinutes = item.getInt("durationMinutes"),
                    sessionCount = item.optInt("sessionCount", 1),
                    id = item.optString("id").ifBlank { UUID.randomUUID().toString() }
                )
                db.insertWithOnConflict(
                    "study_entries",
                    null,
                    studyValues("", study),
                    SQLiteDatabase.CONFLICT_IGNORE
                )
            }

            val scheduledJson = prefs.getString(LEGACY_SCHEDULED_KEY, "[]") ?: "[]"
            val scheduled = JSONArray(scheduledJson)

            for (index in 0 until scheduled.length()) {
                val item = scheduled.getJSONObject(index)
                val study = ScheduledStudy(
                    date = LocalDate.parse(item.getString("date")),
                    subject = item.getString("subject"),
                    sessionCount = item.getInt("sessionCount"),
                    studyMinutes = item.getInt("studyMinutes"),
                    breakMinutes = item.getInt("breakMinutes"),
                    id = item.optString("id").ifBlank { UUID.randomUUID().toString() }
                )
                db.insertWithOnConflict(
                    "scheduled_studies",
                    null,
                    scheduledValues("", study),
                    SQLiteDatabase.CONFLICT_IGNORE
                )
            }

            val reviewJson = prefs.getString(LEGACY_REVIEWS_KEY, "[]") ?: "[]"
            val reviews = JSONArray(reviewJson)

            for (index in 0 until reviews.length()) {
                val item = reviews.getJSONObject(index)
                val review = ReviewSchedule(
                    subject = item.getString("subject"),
                    dueDate = LocalDate.parse(item.getString("dueDate")),
                    intervalIndex = item.getInt("intervalIndex"),
                    id = item.optString("id").ifBlank { UUID.randomUUID().toString() }
                )
                db.insertWithOnConflict(
                    "review_schedules",
                    null,
                    reviewValues("", review),
                    SQLiteDatabase.CONFLICT_IGNORE
                )
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        prefs.edit()
            .remove(LEGACY_STUDIES_KEY)
            .remove(LEGACY_SCHEDULED_KEY)
            .remove(LEGACY_REVIEWS_KEY)
            .putBoolean(LEGACY_MIGRATION_KEY, true)
            .apply()
    }

    private companion object {
        const val LEGACY_MIGRATION_KEY = "legacy_data_migrated_to_sqlite"
        const val LEGACY_STUDIES_KEY = "user_study_entries"
        const val LEGACY_SCHEDULED_KEY = "user_scheduled_studies"
        const val LEGACY_REVIEWS_KEY = "review_schedules"
    }
}
