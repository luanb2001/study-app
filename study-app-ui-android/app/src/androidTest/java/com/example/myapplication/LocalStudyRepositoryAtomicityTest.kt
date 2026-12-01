package com.example.myapplication

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalStudyRepositoryAtomicityTest {
    private lateinit var context: Context
    private lateinit var studyDatabase: StudyDatabase
    private lateinit var localStudyRepository: LocalStudyRepository
    private lateinit var accountId: String
    private val date = LocalDate.of(2026, 11, 15)
    private val study = StudyEntry(this.date, "T02 assunto", "Resumo", 25, id = "t02-study")
    private val scheduled = ScheduledStudy(LocalDate.now().plusDays(1), "T02 assunto", 2, 25, 5, id = "t02-scheduled")
    private val tables = listOf(
        "study_entries", "scheduled_studies", "review_schedules", "pending_changes",
        "sync_entity_versions", "sync_state", "sync_conflicts"
    )

    @Before
    fun setUp() {
        this.context = AtomicStudyTestContext(InstrumentationRegistry.getInstrumentation().targetContext)
        this.studyDatabase = StudyDatabase(this.context)
        this.accountId = DeviceIdentityStore(this.context).installationId()
        this.clearTables()
        this.localStudyRepository = this.createRepository()
    }

    @After
    fun tearDown() {

        if (this::studyDatabase.isInitialized) {
            this.studyDatabase.writableDatabase.execSQL("DROP TRIGGER IF EXISTS test_failure")
            this.clearTables()
            this.studyDatabase.close()
        }

    }

    @Test
    fun resumingManualSaveKeepsTheOriginalStudyReviewAndQueue() {
        val entry = this.study
        val database = this.studyDatabase
        val owner = this.accountId
        val repository = this.localStudyRepository

        runBlocking {
            assertTrue(repository.recordManualStudy(entry))
            val initial = database.pendingChanges(owner, 10).map { it.changeId }
            assertTrue(repository.recordManualStudy(entry))

            assertEquals(2, initial.size)
            assertEquals(initial, database.pendingChanges(owner, 10).map { it.changeId })
            assertEquals(1, repository.all().size)
            assertEquals(1, repository.reviewSchedules().size)
        }
    }

    @Test
    fun retryingScheduleAndCancellationDoesNotAddQueueEvents() = this.onTestThread {
        assertTrue(this.localStudyRepository.schedule(this.scheduled))
        assertTrue(this.localStudyRepository.schedule(this.scheduled))
        assertEquals(listOf(this.scheduled), this.studyDatabase.loadScheduledStudies(this.accountId))
        assertTrue(this.localStudyRepository.cancelScheduledStudy(this.scheduled.id))
        assertTrue(this.localStudyRepository.cancelScheduledStudy(this.scheduled.id))
        assertTrue(this.localStudyRepository.schedule(this.scheduled))
        assertTrue(this.studyDatabase.loadScheduledStudies(this.accountId).isEmpty())
        val events = this.studyDatabase.pendingChanges(this.accountId, 10)
        assertEquals(listOf(StudyDatabase.UPSERT, StudyDatabase.DELETE), events.map { it.operation })
        assertEquals(listOf(0L, 1L), events.map { it.baseVersion })
    }

    @Test
    fun completingPomodoroAdvancesThePersistedReviewOnceAfterAnotherWriterUpdatedIt() = this.onTestThread {
        this.localStudyRepository.recordStudy(this.study)
        val original = this.studyDatabase.loadReviews(this.accountId).single()
        this.studyDatabase.replaceReviews(this.accountId, listOf(original.copy(intervalIndex = 2)))
        val completed = this.study.copy(id = "t14-completed")
        assertTrue(this.localStudyRepository.completePomodoro(completed, isReview = true, scheduledStudyId = ""))
        assertTrue(this.localStudyRepository.completePomodoro(completed, isReview = true, scheduledStudyId = ""))
        val review = this.studyDatabase.loadReviews(this.accountId).single()
        assertEquals(original.id, review.id)
        assertEquals(3, review.intervalIndex)
        assertEquals(completed.date.plusDays(60), review.dueDate)
        assertEquals(4, this.studyDatabase.pendingChangeCount(this.accountId))
    }

    @Test
    fun editsUseCurrentDatabaseStateEvenIfTheRepositoryHasAnOlderSnapshot() = this.onTestThread {
        this.localStudyRepository.recordStudy(this.study)
        val originalReview = this.studyDatabase.loadReviews(this.accountId).single()
        val currentReview = originalReview.copy(intervalIndex = 2)
        val anotherStudy = this.study.copy(id = "t02-second", subject = "  T02 ASSUNTO  ")
        this.studyDatabase.replaceReviews(this.accountId, listOf(currentReview))
        this.studyDatabase.replaceStudies(this.accountId, listOf(anotherStudy))

        val date = LocalDate.now().plusDays(10)
        assertTrue(this.localStudyRepository.rescheduleReview(originalReview.id, date))
        assertTrue(this.localStudyRepository.rescheduleReview(originalReview.id, date))
        assertTrue(this.localStudyRepository.deleteStudy(this.study.id))
        assertEquals(listOf(currentReview.copy(dueDate = date)), this.studyDatabase.loadReviews(this.accountId))
        assertEquals(listOf(anotherStudy), this.studyDatabase.loadStudies(this.accountId))
        val events = this.studyDatabase.pendingChanges(this.accountId, 10)
        assertEquals(4, events.size)
        val movedReview = events.single { it.entityType == StudyDatabase.REVIEW && it.baseVersion == 1L }
        assertEquals(2, movedReview.payload!!.getInt("intervalIndex"))
        assertEquals(date.toString(), movedReview.payload.getString("dueDate"))
    }

    @Test
    fun recordStudyRollsBackEntityReviewQueueAndVisibleStateWhenReviewEventFails() = this.onMain {
        this.failWrite("pending_changes", "INSERT", "NEW.entity_type = 'REVIEW'")
        this.assertFailedOperationPreservesState { this.localStudyRepository.recordStudy(this.study) }
    }

    @Test
    fun recordStudyRollsBackWhenEntityWriteFails() = this.onMain {
        this.failWrite("study_entries", "INSERT")
        this.assertFailedOperationPreservesState { this.localStudyRepository.recordStudy(this.study) }
    }

    @Test
    fun schedulingRollsBackQueueAndVisibleStateWhenEntityWriteFails() = this.onTestThread {
        this.failWrite("scheduled_studies", "INSERT")
        this.assertRejectedWritePreservesState { this.localStudyRepository.schedule(this.scheduled) }
    }

    @Test
    fun reschedulingRollsBackWhenQueueWriteFails() = this.onTestThread {
        this.localStudyRepository.recordStudy(this.study)
        val review = this.studyDatabase.loadReviews(this.accountId).single()
        this.failWrite("pending_changes", "INSERT", "NEW.entity_type = 'REVIEW'")
        this.assertRejectedWritePreservesState {
            this.localStudyRepository.rescheduleReview(review.id, this.date.plusDays(7))
        }
    }

    @Test
    fun flashcardReviewRollsBackWhenQueueWriteFails() = this.onMain {
        this.localStudyRepository.recordStudy(this.study)
        this.failWrite("pending_changes", "INSERT", "NEW.entity_type = 'REVIEW'")
        this.assertFailedOperationPreservesState {
            this.localStudyRepository.completeFlashcardReview(this.study.subject, ReviewDifficulty.EASY)
        }
    }

    @Test
    fun cancellationRollsBackDeletionAndQueueWhenDeleteFails() = this.onTestThread {
        this.localStudyRepository.schedule(this.scheduled)
        this.failWrite("scheduled_studies", "DELETE")
        this.assertRejectedWritePreservesState { this.localStudyRepository.cancelScheduledStudy(this.scheduled.id) }
    }

    @Test
    fun deletingLastStudyRollsBackStudyReviewQueueAndVisibleStateWhenReviewEventFails() = this.onTestThread {
        this.localStudyRepository.recordStudy(this.study)
        this.failWrite("pending_changes", "INSERT", "NEW.entity_type = 'REVIEW' AND NEW.operation = 'DELETE'")
        this.assertRejectedWritePreservesState { this.localStudyRepository.deleteStudy(this.study.id) }
    }

    @Test
    fun scheduleRollsBackSavedEntityWhenQueueWriteFails() = this.onTestThread {
        this.failWrite("pending_changes", "INSERT", "NEW.entity_type = 'SCHEDULED_STUDY'")
        this.assertRejectedWritePreservesState { this.localStudyRepository.schedule(this.scheduled) }
    }

    @Test
    fun cancellationRestoresDeletedEntityWhenQueueWriteFails() = this.onTestThread {
        assertTrue(this.localStudyRepository.schedule(this.scheduled))
        this.failWrite("pending_changes", "INSERT", "NEW.entity_type = 'SCHEDULED_STUDY'")
        this.assertRejectedWritePreservesState { this.localStudyRepository.cancelScheduledStudy(this.scheduled.id) }
    }

    @Test
    fun failedUpdateRestoresExistingStudyReviewAndConflictMetadata() = this.onMain {
        this.localStudyRepository.recordStudy(this.study)
        this.studyDatabase.saveSyncCursor(this.accountId, 42L)
        this.studyDatabase.recordConflict(
            this.accountId,
            PendingSyncConflict(StudyDatabase.STUDY, this.study.id, 0L, 1L, StudyDatabase.UPSERT, "", null, null)
        )
        this.failWrite("pending_changes", "INSERT", "NEW.entity_type = 'REVIEW'")
        this.assertFailedOperationPreservesState {
            this.localStudyRepository.recordStudy(this.study.copy(description = "Atualizado"), isReview = true)
        }
    }

    @Test
    fun studyAndReviewBecomeObservableOnlyAfterTheirQueueEventsAreCommitted() = this.onMain {
        val repositoryState = mutableSetOf<Any>()
        Snapshot.observe(readObserver = { repositoryState.add(it) }, writeObserver = null) {
            this.visibleState()
        }
        Snapshot.sendApplyNotifications()

        val transactionsAtPublication = mutableListOf<Boolean>()
        val queueSizesAtPublication = mutableListOf<Int>()
        val observer = Snapshot.registerApplyObserver { changes, _ ->

            if (changes.any { it in repositoryState }) {
                transactionsAtPublication.add(this.studyDatabase.readableDatabase.inTransaction())
                queueSizesAtPublication.add(this.studyDatabase.pendingChanges(this.accountId, 100).size)
                this.assertVisibleStateMatchesDatabase()
            }

        }

        try {
            this.failWrite("pending_changes", "INSERT", "NEW.entity_type = 'REVIEW'")
            assertThrows(SQLiteConstraintException::class.java) { this.localStudyRepository.recordStudy(this.study) }
            Snapshot.sendApplyNotifications()
            assertEquals(emptyList<Boolean>(), transactionsAtPublication)
            this.studyDatabase.writableDatabase.execSQL("DROP TRIGGER test_failure")

            this.localStudyRepository.recordStudy(this.study)
            Snapshot.sendApplyNotifications()
            assertEquals(listOf(false), transactionsAtPublication)
            assertEquals(listOf(2), queueSizesAtPublication)
        } finally {
            observer.dispose()
        }
    }

    @Test
    fun successfulWritesPersistMatchingEventsVersionsAndVisibleStateAfterReopening() = this.onTestThread {
        this.localStudyRepository.recordStudy(this.study)
        this.localStudyRepository.recordStudy(this.study.copy(id = "t02-second"), isReview = true)
        val review = this.studyDatabase.loadReviews(this.accountId).single()
        assertEquals(1, review.intervalIndex)
        assertTrue(this.localStudyRepository.rescheduleReview(review.id, this.date.plusDays(10)))
        assertEquals(this.date.plusDays(10), this.studyDatabase.loadReviews(this.accountId).single().dueDate)
        val completed = this.localStudyRepository.completeFlashcardReview(this.study.subject, ReviewDifficulty.EASY)
        assertEquals(2, completed.intervalIndex)
        assertTrue(this.localStudyRepository.schedule(this.scheduled))
        this.assertVisibleStateMatchesDatabase()
        val events = this.studyDatabase.pendingChanges(this.accountId, 100)
        assertEquals(7, events.size)
        val reviewEvents = events.filter { it.entityType == StudyDatabase.REVIEW }
        assertEquals(listOf(0L, 1L, 2L, 3L), reviewEvents.map { it.baseVersion })
        assertEquals(completed.id, reviewEvents.last().entityId)
        assertEquals(completed.dueDate.toString(), reviewEvents.last().payload!!.getString("dueDate"))
        val beforeReopening = this.databaseState()
        this.studyDatabase.close()
        this.studyDatabase = StudyDatabase(this.context)
        this.localStudyRepository = this.createRepository()
        assertEquals(beforeReopening, this.databaseState())
        this.assertVisibleStateMatchesDatabase()
    }

    @Test
    fun deletionsKeepReviewUntilLastStudyAndRemainIsolatedByAccount() = this.onTestThread {
        val second = this.study.copy(id = "t02-second")
        this.localStudyRepository.recordStudy(this.study)
        this.localStudyRepository.recordStudy(second)
        assertTrue(this.localStudyRepository.schedule(this.scheduled))
        val review = this.studyDatabase.loadReviews(this.accountId).single()
        this.studyDatabase.replaceStudies("other-account", listOf(this.study))
        this.studyDatabase.replaceScheduledStudies("other-account", listOf(this.scheduled))
        this.studyDatabase.replaceReviews("other-account", listOf(review))
        assertTrue(this.localStudyRepository.deleteStudy(this.study.id))
        assertEquals(listOf(review), this.studyDatabase.loadReviews(this.accountId))
        assertTrue(this.localStudyRepository.deleteStudy(second.id))
        assertTrue(this.localStudyRepository.cancelScheduledStudy(this.scheduled.id))
        this.assertVisibleStateMatchesDatabase()
        assertEquals(emptyList<StudyEntry>(), this.studyDatabase.loadStudies(this.accountId))
        assertEquals(0, this.studyDatabase.loadReviews(this.accountId).size)
        assertEquals(0, this.studyDatabase.loadScheduledStudies(this.accountId).size)
        val deletes = this.studyDatabase.pendingChanges(this.accountId, 100).filter { it.operation == StudyDatabase.DELETE }
        assertEquals(4, deletes.size)
        assertEquals(listOf(this.study), this.studyDatabase.loadStudies("other-account"))
        assertEquals(listOf(this.scheduled), this.studyDatabase.loadScheduledStudies("other-account"))
        assertEquals(listOf(review), this.studyDatabase.loadReviews("other-account"))
        assertEquals(0, this.studyDatabase.pendingChanges("other-account", 100).size)
    }

    private suspend fun assertRejectedWritePreservesState(operation: suspend () -> Boolean) =
        this.assertStatePreserved { assertFalse(operation()) }

    private fun assertFailedOperationPreservesState(operation: () -> Unit) =
        this.assertStatePreserved { assertThrows(SQLiteConstraintException::class.java) { operation() } }

    private inline fun assertStatePreserved(expectRejection: () -> Unit) {
        val databaseBefore = this.databaseState()
        val visibleBefore = this.visibleState()
        expectRejection()
        assertEquals(databaseBefore, this.databaseState())
        assertEquals(visibleBefore, this.visibleState())
        this.localStudyRepository = this.createRepository()
        assertEquals(visibleBefore, this.visibleState())
    }

    private fun assertVisibleStateMatchesDatabase() {
        assertEquals(this.studyDatabase.loadStudies(this.accountId).toSet(), this.localStudyRepository.forSubject(this.study.subject).toSet())
        assertEquals(this.studyDatabase.loadScheduledStudies(this.accountId).toSet(), this.localStudyRepository.scheduled().filter { it.id.startsWith("t02-") }.toSet())
        assertEquals(this.studyDatabase.loadReviews(this.accountId).toSet(), this.localStudyRepository.reviewSchedules().filter { it.subject == this.study.subject }.toSet())
    }

    private fun visibleState(): List<Any> = listOf(
        this.localStudyRepository.forSubject(this.study.subject),
        this.localStudyRepository.scheduled().filter { it.id.startsWith("t02-") },
        this.localStudyRepository.reviewSchedules().filter { it.subject == this.study.subject }
    )

    private fun databaseState(): List<List<List<String?>>> = this.tables.map { table ->
        this.studyDatabase.readableDatabase.rawQuery("SELECT * FROM $table ORDER BY rowid", null).use { cursor ->
            buildList {

                while (cursor.moveToNext()) {
                    add((0 until cursor.columnCount).map { cursor.getString(it) })
                }

            }
        }
    }

    private fun failWrite(table: String, operation: String, condition: String = "1") {
        this.studyDatabase.writableDatabase.execSQL(
            "CREATE TRIGGER test_failure BEFORE $operation ON $table WHEN $condition BEGIN SELECT RAISE(ABORT, 'simulated failure'); END"
        )
    }

    private fun createRepository() = LocalStudyRepository(
        this.context,
        LocalStudyDataStore(this.context, this.accountId, this.studyDatabase),
        ReviewScheduleStore(this.context, this.accountId, this.studyDatabase)
    )

    private fun clearTables() {

        this.tables.forEach { table ->
            this.studyDatabase.writableDatabase.delete(table, null, null)
        }

    }

    private fun onTestThread(operation: suspend () -> Unit) = runBlocking { operation() }

    private fun onMain(operation: () -> Unit) {
        var failure: Throwable? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            try {
                operation()
            } catch (error: Throwable) {
                failure = error
            }
        }
        failure?.let { throw it }
    }
}

private class AtomicStudyTestContext(context: Context) : ContextWrapper(context) {
    override fun getApplicationContext(): Context = this

    override fun getDatabasePath(name: String): File = super.getDatabasePath("t02-test-$name")

    override fun openOrCreateDatabase(
        name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?
    ): SQLiteDatabase = super.openOrCreateDatabase("t02-test-$name", mode, factory)

    override fun openOrCreateDatabase(
        name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?
    ): SQLiteDatabase = super.openOrCreateDatabase("t02-test-$name", mode, factory, errorHandler)

    override fun getSharedPreferences(name: String, mode: Int) =
        super.getSharedPreferences("t02-test-$name", mode)
}
