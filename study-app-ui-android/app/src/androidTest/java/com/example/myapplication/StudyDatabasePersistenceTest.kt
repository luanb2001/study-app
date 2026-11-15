package com.example.myapplication

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import java.io.File
import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudyDatabasePersistenceTest {
    private lateinit var context: Context
    private lateinit var studyDatabase: StudyDatabase
    private val accountId = "persistence-account"
    private val otherAccountId = "other-account"
    private val date = LocalDate.of(2026, 11, 15)
    private val study = StudyEntry(this.date, "Kotlin", "Resumo", 25, id = "study")
    private val scheduled = ScheduledStudy(this.date, "Kotlin", 4, 25, 5, id = "scheduled")
    private val review = ReviewSchedule("Kotlin", this.date, 0, id = "review")

    @Before
    fun setUp() {
        // Use dedicated database/preferences names, separate from the app's data.
        this.context = PersistenceTestContext(InstrumentationRegistry.getInstrumentation().targetContext)
        this.studyDatabase = StudyDatabase(this.context)
        this.clearTables()
    }

    @After
    fun tearDown() {

        if (this::studyDatabase.isInitialized) {
            this.clearTables()
            this.studyDatabase.close()
        }

    }

    @Test
    fun studiesCanBeSavedRepeatedlyUpdatedAndReopened() {
        val additional = this.study.copy(id = "additional")
        val updated = this.study.copy(
            date = this.date.minusDays(1), subject = "SQLite", description = "Atualizado",
            durationMinutes = 50, sessionCount = 2
        )
        this.studyDatabase.replaceStudies(this.accountId, listOf(this.study))
        this.studyDatabase.replaceStudies(this.otherAccountId, listOf(this.study))
        this.studyDatabase.replaceStudies(this.accountId, listOf(additional, this.study))
        this.studyDatabase.replaceStudies(this.accountId, listOf(updated))
        this.studyDatabase.replaceStudies(this.accountId, emptyList())
        this.reopen()
        assertEquals(setOf(updated, additional), this.studyDatabase.loadStudies(this.accountId).toSet())
        assertEquals(2, this.studyDatabase.loadStudies(this.accountId).size)
        assertEquals(listOf(this.study), this.studyDatabase.loadStudies(this.otherAccountId))
    }

    @Test
    fun scheduledStudiesCanBeSavedRepeatedlyUpdatedAndReopened() {
        val additional = this.scheduled.copy(id = "additional")
        val updated = this.scheduled.copy(
            date = this.date.plusDays(1), subject = "SQLite", sessionCount = 2,
            studyMinutes = 50, breakMinutes = 10
        )
        this.studyDatabase.replaceScheduledStudies(this.accountId, listOf(this.scheduled))
        this.studyDatabase.replaceScheduledStudies(this.otherAccountId, listOf(this.scheduled))
        this.studyDatabase.replaceScheduledStudies(this.accountId, listOf(additional, this.scheduled))
        this.studyDatabase.replaceScheduledStudies(this.accountId, listOf(updated))
        this.studyDatabase.replaceScheduledStudies(this.accountId, emptyList())
        this.reopen()
        assertEquals(setOf(updated, additional), this.studyDatabase.loadScheduledStudies(this.accountId).toSet())
        assertEquals(2, this.studyDatabase.loadScheduledStudies(this.accountId).size)
        assertEquals(listOf(this.scheduled), this.studyDatabase.loadScheduledStudies(this.otherAccountId))
    }

    @Test
    fun reviewsCanBeUpdatedAndRescheduledWithoutChangingIdentity() {
        val additional = this.review.copy(id = "additional", subject = "Java")
        val updated = this.review.copy(subject = "KOTLIN", dueDate = this.date.plusDays(7), intervalIndex = 1)
        this.studyDatabase.replaceReviews(this.accountId, listOf(this.review))
        this.studyDatabase.replaceReviews(this.otherAccountId, listOf(this.review))
        this.studyDatabase.replaceReviews(this.accountId, listOf(additional, this.review))
        this.studyDatabase.replaceReviews(this.accountId, listOf(updated))
        this.studyDatabase.replaceReviews(this.accountId, emptyList())
        this.reopen()
        assertEquals(setOf(updated, additional), this.studyDatabase.loadReviews(this.accountId).toSet())
        assertEquals(2, this.studyDatabase.loadReviews(this.accountId).size)
        assertEquals(listOf(this.review), this.studyDatabase.loadReviews(this.otherAccountId))
    }

    @Test
    fun conflictingReviewIdentityRollsBackTheEntireBatch() {
        val additional = this.review.copy(id = "additional", subject = "Java")
        this.studyDatabase.replaceReviews(this.accountId, listOf(this.review))
        assertThrows(SQLiteConstraintException::class.java) {
            this.studyDatabase.replaceReviews(
                this.accountId,
                listOf(additional, this.review.copy(id = "conflicting", subject = " KOTLIN "))
            )
        }
        this.reopen()
        assertEquals(listOf(this.review), this.studyDatabase.loadReviews(this.accountId))
    }

    @Test
    fun updatesPreserveRowIdentitySyncQueueAndExplicitDeletions() {
        this.studyDatabase.replaceStudies(this.accountId, listOf(this.study))
        this.studyDatabase.enqueueStudyUpsert(this.accountId, this.study)
        val pendingChanges = this.studyDatabase.pendingChanges(this.accountId, 100)
        val rowId = this.studyRowId()
        this.studyDatabase.replaceStudies(this.accountId, listOf(this.study.copy(description = "Novo")))
        assertEquals(rowId, this.studyRowId())
        val savedChanges = this.studyDatabase.pendingChanges(this.accountId, 100)
        assertEquals(pendingChanges.map { it.copy(payload = null) }, savedChanges.map { it.copy(payload = null) })
        assertEquals(pendingChanges.map { it.payload.toString() }, savedChanges.map { it.payload.toString() })
        this.studyDatabase.deleteStudy(this.accountId, this.study.id)
        this.studyDatabase.replaceStudies(this.accountId, emptyList())
        this.reopen()
        assertEquals(emptyList<StudyEntry>(), this.studyDatabase.loadStudies(this.accountId))
    }

    private fun studyRowId(): Long = this.studyDatabase.readableDatabase.rawQuery(
        "SELECT rowid FROM study_entries WHERE account_id = ? AND id = ?",
        arrayOf(this.accountId, this.study.id)
    ).use { cursor ->
        check(cursor.moveToFirst())
        cursor.getLong(0)
    }

    private fun reopen() {
        this.studyDatabase.close()
        this.studyDatabase = StudyDatabase(this.context)
    }

    private fun clearTables() {
        val tables = listOf(
            "study_entries", "scheduled_studies", "review_schedules", "pending_changes",
            "sync_entity_versions", "sync_state", "sync_conflicts"
        )

        tables.forEach { table ->
            this.studyDatabase.writableDatabase.delete(table, null, null)
        }

    }
}

private class PersistenceTestContext(context: Context) : ContextWrapper(context) {
    override fun getApplicationContext(): Context = this

    override fun getDatabasePath(name: String): File = super.getDatabasePath("t01-test-$name")

    override fun openOrCreateDatabase(
        name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?
    ): SQLiteDatabase = super.openOrCreateDatabase("t01-test-$name", mode, factory)

    override fun openOrCreateDatabase(
        name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?
    ): SQLiteDatabase = super.openOrCreateDatabase("t01-test-$name", mode, factory, errorHandler)

    override fun getSharedPreferences(name: String, mode: Int) =
        super.getSharedPreferences("t01-test-$name", mode)
}
