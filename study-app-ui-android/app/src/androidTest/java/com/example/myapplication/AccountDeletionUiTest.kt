package com.example.myapplication

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.core.data.remote.StudyApiException
import com.example.myapplication.feature.account.data.AccountDeletion
import com.example.myapplication.feature.account.data.AccountDeletionError
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.AcceptedSyncChange
import com.example.myapplication.feature.study.data.sync.PendingSyncConflict
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.data.sync.SyncRejection
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.net.InetAddress
import java.net.ServerSocket
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountDeletionUiTest : OfflineStudyUiTest() {
    private val arguments = InstrumentationRegistry.getArguments()
    private val accountSessionStore = AccountSessionStore(this.context)
    private val studyApiClient = StudyApiClient()
    private val syncStatus by lazy {
        this.context.getSharedPreferences(StudySyncWorker.SYNC_STATUS_PREFERENCES, Context.MODE_PRIVATE)
    }

    @Test
    fun confirmationAndRemoteFailurePreserveTheSessionAndPendingChanges() {
        val failure = this.arguments.getString("t16RemoteFailure")
        assumeNotNull(failure)
        this.prepare()
        val accountId = UUID.randomUUID().toString()
        val session = AccountSession(accountId, "t16-failure@example.test", "synthetic-access", "synthetic-refresh")
        this.accountSessionStore.save(session)
        StudyDatabase(this.context).use { database ->
            this.seedLocalData(database, accountId)
            val before = this.countRows(database, accountId)

            ActivityScenario.launch(MainActivity::class.java).use {
                this.openConfirmation(session.email)
                this.click(this.label(R.string.cancel))
                this.awaitVisible(this.label(R.string.profile_settings))
                this.assertNotVisible(this.label(R.string.account_delete_completed))
                assertEquals(session, this.accountSessionStore.load())
                assertEquals(before, this.countRows(database, accountId))

                this.openConfirmationFromProfile(session.email)
                this.confirmWith("synthetic-password")
                val expectedError = if (failure == "offline") {
                    R.string.account_delete_connection_error
                } else {
                    R.string.account_delete_remote_error
                }
                this.awaitVisible(this.label(expectedError))
                this.assertNotVisible(this.label(R.string.account_delete_completed))
                assertNull(this.accountSessionStore.pendingDeletion())
                assertEquals(session, this.accountSessionStore.load())
                assertEquals(before, this.countRows(database, accountId))
                assertTrue(database.pendingChanges(accountId, 10).isNotEmpty())
            }
        }
    }

    @Test
    fun confirmedDeletionResumesLocalCleanupAndCancelsPendingSync() {
        val password = this.arguments.getString("t16Password")
        assumeNotNull(password)
        this.prepare()
        val currentPassword = requireNotNull(password)
        val original = this.studyApiClient.authenticate("t16-a@example.test", currentPassword)
        val other = this.studyApiClient.authenticate("t16-b@example.test", currentPassword)
        val owner = original.accountId
        val trial = DeviceIdentityStore(this.context).installationId()
        this.accountSessionStore.save(original)

        StudyDatabase(this.context).use { database ->
            val study = this.seedLocalData(database, owner)
            this.seedLocalData(database, other.accountId)
            val before = this.countRows(database, owner)
            val otherRows = this.countRows(database, other.accountId)
            assertTrue(before.all { it > 0 })
            val oldQueue = database.pendingChanges(owner, 10)
            val oldPomodoro = requireNotNull(PomodoroSessionStore.load(this.context, owner))
            val staleRepository = LocalStudyRepository(
                this.context, LocalStudyDataStore(this.context, owner, database),
                ReviewScheduleStore(this.context, owner, database),
                authenticatedAccountId = owner, accountId = owner
            )

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                this.openConfirmation(original.email)
                this.confirmWith("different-password")
                this.awaitVisible(this.label(R.string.account_delete_wrong_password))
                this.assertNotVisible(this.label(R.string.account_delete_completed))
                assertEquals(original, this.accountSessionStore.load())
                assertEquals(before, this.countRows(database, owner))

                val work = this.awaitWork(owner) { it.state == WorkInfo.State.ENQUEUED }
                this.seedLocalData(database, trial)
                val trialRows = this.countRows(database, trial)
                val otherPomodoro = PomodoroSessionStore.load(this.context, other.accountId)
                val trialPomodoro = PomodoroSessionStore.load(this.context, trial)
                this.accountSessionStore.save(original.copy(accessToken = "expired"))
                database.writableDatabase.execSQL(
                    """
                    CREATE TRIGGER fail_t16_cleanup BEFORE DELETE ON sync_rejections
                    WHEN OLD.account_id = '$owner'
                    BEGIN SELECT RAISE(ABORT, 'synthetic SQLite failure'); END
                    """.trimIndent()
                )

                this.confirmWith(currentPassword)
                this.awaitVisible(this.label(R.string.account_delete_cleanup_error))
                this.assertNotVisible(this.label(R.string.account_delete_completed))
                assertEquals(owner, this.accountSessionStore.pendingDeletion())
                assertNull(this.accountSessionStore.load())
                assertEquals(before, this.countRows(database, owner))
                assertEquals(401, assertThrows(StudyApiException::class.java) {
                    this.studyApiClient.synchronize(original.accessToken, 0, oldQueue)
                }.statusCode)
                assertEquals(401, assertThrows(StudyApiException::class.java) {
                    this.studyApiClient.authenticate(original.email, currentPassword)
                }.statusCode)
                this.awaitWork(owner) { it.id == work.id && it.state == WorkInfo.State.CANCELLED }

                scenario.recreate()
                this.awaitVisible(this.label(R.string.account_delete_cleanup_error))
                this.assertNotVisible(this.label(R.string.account_delete_completed))
                database.writableDatabase.execSQL("DROP TRIGGER fail_t16_cleanup")
                this.click(this.label(R.string.try_again))
                this.awaitVisible(this.label(R.string.account_delete_completed))

                StudyDatabase(this.context).use { reopened ->
                    assertTrue(this.countRows(reopened, owner).all { it == 0 })
                    assertEquals(otherRows, this.countRows(reopened, other.accountId))
                    assertEquals(trialRows, this.countRows(reopened, trial))
                }
                assertNull(this.accountSessionStore.pendingDeletion())
                assertNull(this.accountSessionStore.load())
                assertNull(PomodoroSessionStore.load(this.context, owner))
                assertEquals(otherPomodoro, PomodoroSessionStore.load(this.context, other.accountId))
                assertEquals(trialPomodoro, PomodoroSessionStore.load(this.context, trial))
                assertFalse(this.syncStatus.contains(this.syncStatusKey(owner)))
                assertTrue(this.syncStatus.contains(this.syncStatusKey(other.accountId)))

                runBlocking {
                    assertFalse(staleRepository.recordManualStudy(study.copy(id = UUID.randomUUID().toString())))
                    val staleWorker = TestListenableWorkerBuilder<StudySyncWorker>(this@AccountDeletionUiTest.context)
                        .setInputData(workDataOf(StudySyncWorker.ACCOUNT_ID_KEY to owner))
                        .build()
                    assertEquals(ListenableWorker.Result.success(), staleWorker.doWork())
                }
                PomodoroSessionStore.save(this.context, oldPomodoro, owner)
                assertNull(PomodoroSessionStore.load(this.context, owner))
                assertTrue(this.countRows(database, owner).all { it == 0 })
                assertEquals(other.accountId, this.studyApiClient.refresh(other.refreshToken).accountId)
                this.click(this.label(R.string.account_delete_done))
                this.awaitVisible(this.label(R.string.schedule_study))
            }
        }
    }

    @Test
    fun revokedSessionRequiresLoginAndPreservesTheOfflineQueue() {
        val password = this.arguments.getString("t16Password")
        assumeNotNull(password)
        this.prepare()
        val session = this.studyApiClient.authenticate("t16-b@example.test", requireNotNull(password))
        this.studyApiClient.logout(session.refreshToken)
        this.accountSessionStore.save(session.copy(accessToken = "expired"))

        StudyDatabase(this.context).use { database ->
            this.seedLocalData(database, session.accountId)
            ActivityScenario.launch(MainActivity::class.java).use {
                this.openConfirmation(session.email)
                val before = this.countRows(database, session.accountId)
                this.confirmWith(requireNotNull(password))
                this.awaitVisible(this.label(R.string.account_login_required))
                this.assertNotVisible(this.label(R.string.account_delete_completed))
                assertNull(this.accountSessionStore.pendingDeletion())
                assertEquals(before, this.countRows(database, session.accountId))
                assertTrue(this.studyApiClient.authenticate(session.email, password).accountId == session.accountId)
            }
        }
    }

    @Test
    fun recoversCommittedDeletionWhenTheResponseAndFirstConfirmationAreLost() = runBlocking {
        this@AccountDeletionUiTest.assertOfflineAndSignedOut()
        val accountId = UUID.randomUUID().toString()
        val accountSession = AccountSession(accountId, "receipt@example.test", "access", "refresh")
        val accountSessionStore = this@AccountDeletionUiTest.accountSessionStore
        accountSessionStore.save(accountSession)

        StudyDatabase(this@AccountDeletionUiTest.context).use { studyDatabase ->
            this@AccountDeletionUiTest.seedLocalData(studyDatabase, accountId)
        }

        val executor = Executors.newSingleThreadExecutor()
        try {
            ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { serverSocket ->
                serverSocket.soTimeout = 20_000
                val expectedRequests = executor.submit {
                    var receiptId: String? = null

                    repeat(3) { index ->
                        serverSocket.accept().use { socket ->
                            socket.soTimeout = 10_000
                            val request = socket.getInputStream().bufferedReader()
                            val requestLine = request.readLine()
                            val headers = generateSequence { request.readLine()?.takeUnless(String::isEmpty) }.toList()
                            val length = headers.single { it.startsWith("Content-Length:", ignoreCase = true) }
                                .substringAfter(':').trim().toInt()
                            val payload = JSONObject(buildString {
                                repeat(length) { append(request.read().toChar()) }
                            })

                            if (index == 0) {
                                assertTrue(requestLine.startsWith("DELETE /api/account "))
                                receiptId = payload.getString("receiptId")
                                UUID.fromString(receiptId)
                            } else {
                                assertTrue(requestLine.startsWith("POST /api/account/deletion-status "))
                                assertEquals(receiptId, payload.getString("receiptId"))
                                assertFalse(headers.any { it.startsWith("Authorization:", ignoreCase = true) })
                                val status = if (index == 1) "404 Not Found" else "204 No Content"
                                socket.getOutputStream().write(
                                    "HTTP/1.1 $status\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()
                                )
                            }

                        }
                    }

                }
                val studyApiClient = StudyApiClient("http://127.0.0.1:${serverSocket.localPort}")
                val deletion = AccountDeletion(this@AccountDeletionUiTest.context, studyApiClient)
                assertEquals(AccountDeletionError.CONNECTION, deletion.request(accountId, "test-password"))
                assertEquals(accountSession, accountSessionStore.load())
                assertNull(accountSessionStore.pendingDeletion())
                assertTrue(accountSessionStore.deletionReceipt(accountId) != null)

                val restartedDeletion = AccountDeletion(this@AccountDeletionUiTest.context, studyApiClient)
                restartedDeletion.recoverConfirmation()
                expectedRequests.get(20, TimeUnit.SECONDS)
                assertEquals(accountId, accountSessionStore.pendingDeletion())
                assertNull(accountSessionStore.deletionReceipt(accountId))
                restartedDeletion.finishPending()
                assertNull(accountSessionStore.load())
                assertNull(accountSessionStore.pendingDeletion())

                StudyDatabase(this@AccountDeletionUiTest.context).use { studyDatabase ->
                    assertTrue(studyDatabase.loadStudies(accountId).isEmpty())
                    assertTrue(studyDatabase.pendingChanges(accountId, 10).isEmpty())
                }

            }
        } finally {
            executor.shutdownNow()
            accountSessionStore.acknowledgeDeletion()
        }
    }

    private fun prepare() {
        this.assertOfflineAndSignedOut()
        val preferences = this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertTrue(preferences.edit().putBoolean("has_completed_onboarding", true).commit())
    }

    private fun openConfirmation(email: String) {
        this.click(this.label(R.string.nav_profile))
        this.openConfirmationFromProfile(email)
    }

    private fun openConfirmationFromProfile(email: String) {
        this.click(this.label(R.string.profile_settings))
        this.click(this.label(R.string.account_delete), scroll = true)
        this.awaitVisible(this.context.getString(R.string.account_delete_warning, email))
    }

    private fun confirmWith(password: String) {
        val word = this.label(R.string.account_delete_word)
        this.setText(this.label(R.string.account_current_password), password)
        this.assertDisabled(this.label(R.string.account_delete_confirm))
        this.setText(this.context.getString(R.string.account_delete_word_label, word), " ${word.lowercase()} ")
        this.click(this.label(R.string.account_delete_confirm))
    }

    private fun label(resource: Int): String = this.context.getString(resource)

    private fun seedLocalData(database: StudyDatabase, accountId: String): StudyEntry {
        val today = LocalDate.now()
        val study = StudyEntry(today, "Matéria sintética ${UUID.randomUUID()}", "Registro de teste", 20)
        database.recordStudyAndEnqueue(accountId, study, ReviewSchedule(study.subject, today, 0))
        database.scheduleStudyAndEnqueue(accountId, ScheduledStudy(today, study.subject, 1, 25, 5))
        val pending = database.pendingChanges(accountId, 10)
        val uploadedStudy = pending.first { it.entityType == "STUDY" }
        val queuedReview = pending.first { it.entityType == "REVIEW" }
        val queuedSchedule = pending.first { it.entityType == "SCHEDULED_STUDY" }
        database.applySyncPage(accountId, listOf(AcceptedSyncChange(uploadedStudy.changeId, 1)), emptyList(), 10)
        database.recordConflict(accountId, PendingSyncConflict(
            queuedReview.entityType, queuedReview.entityId, 0, 2, "UPSERT", "", null, queuedReview.payload
        ))
        database.rejectPendingChange(accountId, queuedSchedule.changeId, SyncRejection.INVALID_CHANGE)
        assertTrue(this.syncStatus.edit().putString(this.syncStatusKey(accountId), StudySyncWorker.RETRY_STATUS).commit())
        PomodoroSessionStore.save(this.context, PomodoroSessionState(
            study.subject, 25, 5, 2, 1, PomodoroPhase.STUDY, 60, false, 0, 0, 0, false, ""
        ), accountId)
        return study
    }

    private fun syncStatusKey(accountId: String) = "${StudySyncWorker.ERROR_KEY}.$accountId"

    private fun countRows(database: StudyDatabase, accountId: String): List<Int> = listOf(
        "study_entries", "scheduled_studies", "review_schedules", "pending_changes",
        "sync_entity_versions", "sync_state", "sync_conflicts", "sync_rejections"
    ).map { table ->
        database.readableDatabase.rawQuery(
            "SELECT count(*) FROM $table WHERE account_id = ?", arrayOf(accountId)
        ).use { cursor ->
            check(cursor.moveToFirst())
            cursor.getInt(0)
        }
    }

    private fun awaitWork(accountId: String, matches: (WorkInfo) -> Boolean): WorkInfo = runBlocking {
        withTimeout(5_000) {
            StudySyncWorker.observeWork(this@AccountDeletionUiTest.context, accountId)
                .first { it.any(matches) }
                .first(matches)
        }
    }
}
