package com.example.myapplication

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.mock.DemoStudyData
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.StudyProgressSummary
import java.io.File
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudyReviewIdentityTest {
    @Test
    fun authenticatedRepositoryUsesRealRecordsEvenForADemonstrationSubject() {
        val client = ReviewTestClient()
        val session = testSession("account-without-demo-data")
        client.signIn(session)
        val demoReview = DemoStudyData.reviewSchedules.first { it.intervalIndex == 3 }
        val demoStudy = DemoStudyData.studyEntries.first { it.subject == demoReview.subject }
        val demoScheduledStudy = DemoStudyData.scheduledStudies.first { it.subject == demoReview.subject }
        val study = StudyEntry(LocalDate.now().minusDays(1), demoReview.subject, "Estudo real", 60)

        val savedReview = client.open { database, studyRepository, accountId ->
            assertEmpty(studyRepository)
            studyRepository.recordStudy(study, isReview = true)
            val review = studyRepository.reviewSchedules().single()
            assertEquals(study.date.plusDays(1), review.dueDate)
            assertEquals(0, review.intervalIndex)

            assertTrue(runBlocking { studyRepository.deleteStudy(demoStudy.id) })
            assertTrue(runBlocking { studyRepository.cancelScheduledStudy(demoScheduledStudy.id) })
            assertEquals(listOf(study), studyRepository.all())
            assertEquals(listOf(review), studyRepository.reviewSchedules())
            assertEquals(2, database.pendingChanges(accountId, 10).size)

            review
        }

        client.open { database, studyRepository, accountId ->
            assertEquals(listOf(savedReview), studyRepository.reviewSchedules())
            val resumedStudy = study.copy(subject = "  kOtLiN  ", id = UUID.randomUUID().toString())
            studyRepository.recordStudy(resumedStudy, isReview = true)
            val advanced = studyRepository.reviewSchedules().single()
            assertEquals(savedReview.id, advanced.id)
            assertEquals(1, advanced.intervalIndex)
            assertEquals(1, studyRepository.progressSummary().subjectCount)

            assertTrue(runBlocking { studyRepository.deleteStudy(study.id) })
            assertEquals(listOf(advanced), studyRepository.reviewSchedules())
            assertTrue(runBlocking { studyRepository.deleteStudy(resumedStudy.id) })
            assertEmpty(studyRepository)

            val reviewEvents = database.pendingChanges(accountId, 20)
                .filter { it.entityType == StudyDatabase.REVIEW }
            assertEquals(listOf(savedReview.id), reviewEvents.map { it.entityId }.distinct())
            assertEquals(listOf(StudyDatabase.UPSERT, StudyDatabase.UPSERT, StudyDatabase.DELETE),
                reviewEvents.map { it.operation })
        }
    }

    @Test
    fun trialLinkAndIndependentCreationConvergeAndPreserveAnExistingAccountIdentity() {
        val session = testSession("same-review-account")
        val first = ReviewTestClient()
        val second = ReviewTestClient()
        val study = StudyEntry(LocalDate.now(), "Kotlin", "Estudo no trial", 25)
        val trialId = first.open { _, studyRepository, _ ->
            assertEmpty(studyRepository)
            studyRepository.recordStudy(study)
            studyRepository.reviewSchedules().single().id
        }

        first.claim(session)
        val claimed = first.open { database, studyRepository, accountId ->
            val review = studyRepository.reviewSchedules().single()
            assertNotEquals(trialId, review.id)
            assertTrue(database.loadReviews(first.installationId).isEmpty())
            val event = database.pendingChanges(accountId, 10).single { it.entityType == StudyDatabase.REVIEW }
            assertEquals(review.id, event.entityId)
            assertEquals(review.id, event.payload!!.getString("id"))
            review
        }

        second.signIn(session)
        second.open { _, studyRepository, _ ->
            studyRepository.recordStudy(study.copy(subject = "  KOTLIN "))
            assertEquals(claimed.id, studyRepository.reviewSchedules().single().id)
        }

        val withLegacyReview = ReviewTestClient()
        val existing = ReviewSchedule("kotlin", study.date.plusDays(7), intervalIndex = 1)
        withLegacyReview.open { database, studyRepository, _ ->
            studyRepository.recordStudy(study)
            database.replaceReviews(session.accountId, listOf(existing))
        }
        withLegacyReview.claim(session)
        withLegacyReview.open { database, studyRepository, accountId ->
            assertEquals(existing.id, studyRepository.reviewSchedules().single().id)
            val event = database.pendingChanges(accountId, 10).single { it.entityType == StudyDatabase.REVIEW }
            assertEquals(existing.id, event.entityId)
            assertEquals(existing.id, event.payload!!.getString("id"))
        }
    }

    @Test
    fun completingTheFlashcardDemoKeepsTheAuthenticatedReviewUnchanged() {
        val session = this.apiClient().authenticate("t04-other@example.test", this.testPassword())
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val sessionStore = AccountSessionStore(context)
        val study = StudyEntry(LocalDate.now().minusDays(1), "Spring Transactions", "Resumo privado", 25)
        val review = ReviewSchedule(study.subject, LocalDate.now(), intervalIndex = 0)
        sessionStore.save(session)

        try {
            assertTrue(context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean("has_completed_onboarding", true).commit())
            StudyDatabase(context).use { database ->
                database.replaceStudies(session.accountId, listOf(study))
                database.replaceReviews(session.accountId, listOf(review))

                ActivityScenario.launch(MainActivity::class.java).use {
                    this.tapText(study.subject)
                    this.tapText(context.getString(R.string.review_with_flashcards))

                    repeat(3) {
                        this.tapText(context.getString(R.string.reveal_flashcard_answer))
                        this.tapText(context.getString(R.string.flashcard_easy))
                    }

                    this.tapText(context.getString(R.string.flashcards_demo_exit))
                }

                assertEquals(study, database.loadStudies(session.accountId).single { it.subject == study.subject })
                assertEquals(review, database.loadReviews(session.accountId).single { it.subject == review.subject })
                assertTrue(database.pendingChanges(session.accountId, 10).isEmpty())
            }
        } finally {
            sessionStore.clear()
        }
    }

    @Test
    fun twoAuthenticatedClientsKeepReviewIdentityThroughRealSync() {
        val testPassword = this.testPassword()
        val studyApiClient = this.apiClient()
        val firstSession = studyApiClient.authenticate("t04-first@example.test", testPassword)
        val secondSession = studyApiClient.authenticate(firstSession.email, testPassword)
        val otherSession = studyApiClient.authenticate("t04-other@example.test", testPassword)
        assertEquals(firstSession.accountId, secondSession.accountId)
        assertNotEquals(firstSession.accountId, otherSession.accountId)

        val first = ReviewTestClient()
        val second = ReviewTestClient()
        val other = ReviewTestClient()
        val study = StudyEntry(LocalDate.now().minusDays(2), "Kotlin", "Estudo sincronizado", 25)
        first.open { _, studyRepository, _ -> studyRepository.recordStudy(study, isReview = true) }
        first.claim(firstSession)
        second.signIn(secondSession)
        other.signIn(otherSession)

        val initialReview = first.open { database, studyRepository, accountId ->
            val review = studyRepository.reviewSchedules().single()
            assertEquals(0, review.intervalIndex)
            sync(database, studyApiClient, firstSession)
            assertTrue(database.pendingChanges(accountId, 10).isEmpty())
            review
        }

        second.open { database, studyRepository, accountId ->
            assertEmpty(studyRepository)
            sync(database, studyApiClient, secondSession)
            studyRepository.refreshFromDatabase()
            assertEquals(listOf(study), studyRepository.all())
            assertEquals(listOf(initialReview), studyRepository.reviewSchedules())

            studyRepository.recordStudy(StudyEntry(study.date, "kOtLiN", "Revisão sincronizada", 25), isReview = true)
            assertEquals(initialReview.id, studyRepository.reviewSchedules().single().id)
            sync(database, studyApiClient, secondSession)
            assertTrue(database.pendingChanges(accountId, 10).isEmpty())
        }

        val advancedReview = initialReview.copy(dueDate = study.date.plusDays(7), intervalIndex = 1)
        first.open { database, studyRepository, _ ->
            sync(database, studyApiClient, firstSession)
            studyRepository.refreshFromDatabase()
            assertEquals(listOf(advancedReview), studyRepository.reviewSchedules())
            assertEquals(2, studyRepository.forSubject("KOTLIN").size)
        }
        second.open { _, studyRepository, _ ->
            assertEquals(listOf(advancedReview), studyRepository.reviewSchedules())
        }

        other.open { database, studyRepository, _ ->
            sync(database, studyApiClient, otherSession)
            studyRepository.refreshFromDatabase()
            assertEmpty(studyRepository)
            studyRepository.recordStudy(study.copy(id = UUID.randomUUID().toString()))
            assertNotEquals(initialReview.id, studyRepository.reviewSchedules().single().id)
            sync(database, studyApiClient, otherSession)
        }
        first.open { database, studyRepository, _ ->
            sync(database, studyApiClient, firstSession)
            studyRepository.refreshFromDatabase()
            assertEquals(listOf(advancedReview), studyRepository.reviewSchedules())
            assertEquals(2, studyRepository.all().size)
        }
    }

    private fun apiClient(): StudyApiClient = InstrumentationRegistry.getArguments().getString("t04ApiUrl")
        ?.let(::StudyApiClient) ?: StudyApiClient()

    private fun testPassword(): String {
        val password = InstrumentationRegistry.getArguments().getString("t04Password")
        assumeTrue("Run with t04Password against an isolated backend with verified T04 accounts.",
            !password.isNullOrBlank())
        return requireNotNull(password)
    }

    private fun tapText(label: String) {
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val deadline = SystemClock.elapsedRealtime() + 10_000L
        val click = AccessibilityAction.ACTION_CLICK

        do {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                uiAutomation.clearCache()
            }

            val nodes = uiAutomation.rootInActiveWindow?.let { this.visibleDescendants(it).toList() }.orEmpty()
            val target = nodes.asSequence()
                .filter { it.text?.toString() == label }
                .flatMap { generateSequence(it) { node -> node.parent } }
                .firstOrNull { it.isEnabled && click in it.actionList }

            if (target != null) {
                assertTrue(target.performAction(click.id))
                return
            }

            val scroll = AccessibilityAction.ACTION_SCROLL_FORWARD
            nodes.firstOrNull { scroll in it.actionList }?.performAction(scroll.id)
            SystemClock.sleep(200L)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("Control '$label' was not available.")
    }

    private fun visibleDescendants(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {

        if (node.isVisibleToUser) yield(node)

        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { yieldAll(this@StudyReviewIdentityTest.visibleDescendants(it)) }
        }

    }

    private fun assertEmpty(studyRepository: LocalStudyRepository) {
        assertTrue(studyRepository.all().isEmpty())
        assertTrue(studyRepository.scheduled().isEmpty())
        assertTrue(studyRepository.reviewSchedules().isEmpty())
        assertTrue(studyRepository.dueReviews().isEmpty())
        assertEquals(StudyProgressSummary(0, 0, 0), studyRepository.progressSummary())
    }

    private fun sync(database: StudyDatabase, studyApiClient: StudyApiClient, session: AccountSession) {
        val response = studyApiClient.synchronize(
            session.accessToken,
            database.syncCursor(session.accountId),
            database.pendingChanges(session.accountId, 100)
        )
        assertTrue(!response.hasMore)
        database.markAccepted(session.accountId, response.accepted)
        database.applyServerChanges(session.accountId, response.changes)
        database.saveSyncCursor(session.accountId, response.cursor)
    }

    private fun testSession(accountId: String) = AccountSession(accountId, "local@example.test", "local", "")
}

private class ReviewTestClient : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
    private val prefix = "t04-${UUID.randomUUID()}-"
    val installationId get() = DeviceIdentityStore(this).installationId()

    override fun getApplicationContext(): Context = this

    override fun getDatabasePath(name: String): File = super.getDatabasePath(this.prefix + name)

    override fun openOrCreateDatabase(
        name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?
    ): SQLiteDatabase = super.openOrCreateDatabase(this.prefix + name, mode, factory, errorHandler)

    override fun getSharedPreferences(name: String, mode: Int) =
        super.getSharedPreferences(this.prefix + name, mode)

    fun signIn(session: AccountSession) = AccountSessionStore(this).save(session)

    fun claim(session: AccountSession) {
        this.signIn(session)
        StudyDatabase(this).use { it.claimDeviceData(this.installationId, session.accountId) }
    }

    fun <T> open(action: (StudyDatabase, LocalStudyRepository, String) -> T): T =
        StudyDatabase(this).use { database ->
            val accountId = AccountSessionStore(this).load()?.accountId ?: this.installationId
            val studyRepository = LocalStudyRepository(
                this, LocalStudyDataStore(this, accountId, database), ReviewScheduleStore(this, accountId, database)
            )
            action(database, studyRepository, accountId)
        }
}
