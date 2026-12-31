package com.example.myapplication

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Base64
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.impl.WorkManagerImpl
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.core.data.remote.StudyApiException
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.account.data.local.SessionRevocationWorker
import com.example.myapplication.feature.account.data.local.TrialPeriodStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.io.IOException
import java.security.KeyStore
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountSessionLifecycleTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = AccountSessionStore(this.context)
    private val api = StudyApiClient()
    private lateinit var password: String
    private var prepared = false

    @Before
    fun setUp() {
        val password = InstrumentationRegistry.getArguments().getString("t11Password")
        assumeNotNull(password)
        this.password = requireNotNull(password)
        WorkManagerTestInitHelper.initializeTestWorkManager(this.context)
        this.prepared = true
    }

    @After
    @SuppressLint("RestrictedApi")
    fun tearDown() {

        if (!this.prepared) return

        try {
            this.store.clear()
            this.store.revokePending(this.api::logout)
            WorkManager.getInstance(this.context).cancelAllWork().result.get(5, TimeUnit.SECONDS)
            WorkManagerTestInitHelper.closeWorkDatabase()
        } finally {
            WorkManagerImpl.setDelegate(null)
        }
    }

    @Test
    fun logoutWhileRefreshResponseIsHeld() = this.race(null)

    @Test
    fun switchAccountWhileRefreshResponseIsHeld() = this.race("t11-b@example.test")

    @Test
    fun signInAgainToSameAccountWhileOldResponseIsHeld() = this.race("t11-a@example.test")

    private fun race(replacementEmail: String?) = runBlocking {
        val original = this@AccountSessionLifecycleTest.api.authenticate("t11-a@example.test", password)
        val expired = original.copy(accessToken = "expired")
        store.save(expired)
        val responseReady = CountDownLatch(1)
        val releaseResponse = CountDownLatch(1)
        val rotated = AtomicReference<AccountSession>()
        val worker = syncWorker(original.accountId) { token ->
            val session = api.refresh(token)
            rotated.set(session)
            responseReady.countDown()
            check(releaseResponse.await(20, TimeUnit.SECONDS))
            session
        }

        StudyDatabase(context).use { database ->
            val study = StudyEntry(LocalDate.now(), "Corrida " + UUID.randomUUID(), "", 25)
            database.replaceStudies(original.accountId, listOf(study))
            database.enqueueStudyUpsert(original.accountId, study)
            val queue = database.pendingChanges(original.accountId, Int.MAX_VALUE).map { it.changeId }
            val cursor = database.syncCursor(original.accountId)
            val inFlight = async(Dispatchers.IO) { worker.doWork() }
            val replacement = try {
                assertTrue(responseReady.await(15, TimeUnit.SECONDS))
                val next = replacementEmail?.let { api.authenticate(it, password) }

                if (next == null) store.clear() else store.save(next)

                val reopened = AccountSessionStore(context)
                assertTrue(reopened.load() == next)
                assertTrue(reopened.pendingRevocations().isNotEmpty())
                val stored = context.getSharedPreferences("study_app_account_session", Context.MODE_PRIVATE).all
                assertFalse(stored.values.any { original.refreshToken in it.toString() })
                val pending = reopened.pendingRevocations().toSet()
                assertEquals(ListenableWorker.Result.retry(), revocationWorker { throw IOException("offline") }.doWork())
                assertEquals(pending, AccountSessionStore(context).pendingRevocations().toSet())
                runScheduledRevocation()
                assertTrue(reopened.pendingRevocations().isEmpty())
                // Logout with the old token must already cover a response that could be lost in transit.
                assertRevoked(rotated.get().refreshToken)
                next
            } finally {
                releaseResponse.countDown()
            }

            assertEquals(ListenableWorker.Result.success(), inFlight.await())
            assertTrue(AccountSessionStore(context).load() == replacement)
            assertEquals(queue, database.pendingChanges(original.accountId, Int.MAX_VALUE).map { it.changeId })
            assertEquals(cursor, database.syncCursor(original.accountId))
            assertTrue(study in database.loadStudies(original.accountId))
            assertTrue(store.pendingRevocations().isNotEmpty())
            assertEquals(ListenableWorker.Result.success(), revocationWorker(api::logout).doWork())
            assertTrue(AccountSessionStore(context).pendingRevocations().isEmpty())

            if (replacement != null) {
                val next = api.refresh(replacement.refreshToken)
                assertEquals(replacement.accountId, next.accountId)
                api.logout(next.refreshToken)

                if (replacement.accountId != original.accountId) {
                    assertFalse(study in database.loadStudies(replacement.accountId))
                }

            }

        }
    }

    @Test
    fun delayedUnauthorizedRefreshCannotExpireANewerLogin() = runBlocking {
        val original = api.authenticate("t11-a@example.test", password)
        store.save(original.copy(accessToken = "expired"))
        api.logout(original.refreshToken)
        val responseReady = CountDownLatch(1)
        val releaseResponse = CountDownLatch(1)
        val worker = syncWorker(original.accountId) { token ->
            try {
                api.refresh(token)
            } catch (exception: StudyApiException) {
                assertEquals(401, exception.statusCode)
                responseReady.countDown()
                check(releaseResponse.await(20, TimeUnit.SECONDS))
                throw exception
            }
        }
        val inFlight = async(Dispatchers.IO) { worker.doWork() }
        val replacement = try {
            assertTrue(responseReady.await(15, TimeUnit.SECONDS))
            api.authenticate(original.email, password).also { store.save(it) }
        } finally {
            releaseResponse.countDown()
        }

        assertEquals(ListenableWorker.Result.success(), inFlight.await())
        assertTrue(AccountSessionStore(context).load() == replacement)
        assertFalse(store.requiresLogin())
    }

    @Test
    fun rejectedCurrentRefreshKeepsPendingStudyUntilNextLogin() = runBlocking {
        val original = api.authenticate("t11-a@example.test", password)
        store.save(original.copy(accessToken = "expired"))
        api.logout(original.refreshToken)

        StudyDatabase(context).use { database ->
            val study = StudyEntry(LocalDate.now(), "Sessão expirada " + UUID.randomUUID(), "", 25)
            database.replaceStudies(original.accountId, listOf(study))
            database.enqueueStudyUpsert(original.accountId, study)
            val pending = database.pendingChanges(original.accountId, Int.MAX_VALUE).map { it.changeId }
            assertEquals(ListenableWorker.Result.success(), syncWorker(original.accountId, api::refresh).doWork())
            assertNull(store.load())
            assertTrue(store.requiresLogin())
            assertTrue(study in database.loadStudies(original.accountId))
            assertEquals(pending, database.pendingChanges(original.accountId, Int.MAX_VALUE).map { it.changeId })

            store.save(api.authenticate(original.email, password))
            assertFalse(store.requiresLogin())
            assertEquals(ListenableWorker.Result.success(), syncWorker(original.accountId, api::refresh).doWork())
            assertTrue(database.pendingChanges(original.accountId, Int.MAX_VALUE).isEmpty())
            assertTrue(study in database.loadStudies(original.accountId))
        }
    }

    @Test
    fun rateLimitedRefreshRetriesWithoutEndingSessionOrLosingPendingStudy() = runBlocking {
        val session = api.authenticate("t11-a@example.test", password).copy(accessToken = "expired")
        store.save(session)

        StudyDatabase(context).use { database ->
            val study = StudyEntry(LocalDate.now(), "Limite " + UUID.randomUUID(), "", 25)
            database.replaceStudies(session.accountId, listOf(study))
            database.enqueueStudyUpsert(session.accountId, study)
            val pending = database.pendingChanges(session.accountId, Int.MAX_VALUE).map { it.changeId }

            val limitedWorker = syncWorker(session.accountId) { throw StudyApiException(429, "") }
            assertEquals(ListenableWorker.Result.retry(), limitedWorker.doWork())
            assertEquals(session, AccountSessionStore(context).load())
            assertFalse(store.requiresLogin())
            assertEquals(pending, database.pendingChanges(session.accountId, Int.MAX_VALUE).map { it.changeId })

            assertEquals(ListenableWorker.Result.success(), syncWorker(session.accountId, api::refresh).doWork())
            assertTrue(database.pendingChanges(session.accountId, Int.MAX_VALUE).isEmpty())
            assertTrue(study in database.loadStudies(session.accountId))
        }
    }

    @Test
    fun validRefreshCommitsTheRotationAndDrainsOnlyTheOwnerQueue() = runBlocking {
        val original = api.authenticate("t11-a@example.test", password)
        val other = api.authenticate("t11-b@example.test", password)
        store.save(original.copy(accessToken = "expired"))
        StudyDatabase(context).use { database ->
            val study = StudyEntry(LocalDate.now(), "Renovação " + UUID.randomUUID(), "", 25)
            database.enqueueStudyUpsert(original.accountId, study)
            database.enqueueStudyUpsert(other.accountId, study.copy(id = UUID.randomUUID().toString()))
            val before = database.pendingChanges(other.accountId, Int.MAX_VALUE).map { it.changeId }
            assertEquals(ListenableWorker.Result.success(), syncWorker(original.accountId, api::refresh).doWork())
            val current = requireNotNull(AccountSessionStore(context).load())
            assertEquals(original.accountId, current.accountId)
            assertFalse(current.refreshToken == original.refreshToken)
            assertRevoked(original.refreshToken)
            assertTrue(database.pendingChanges(original.accountId, Int.MAX_VALUE).isEmpty())
            assertEquals(before, database.pendingChanges(other.accountId, Int.MAX_VALUE).map { it.changeId })
            assertTrue(api.synchronize(current.accessToken, 0, emptyList()).changes.any { it.entityId == study.id })
        }
        api.logout(other.refreshToken)
    }

    @Test
    fun expiredTrialIsClaimedAfterRetryingLoginAndStaysLockedAfterLogout() {
        assertNull(this.store.load())
        val installationId = DeviceIdentityStore(this.context).installationId()
        val study = StudyEntry(LocalDate.now(), "Vínculo do trial", "Histórico preservado", 25)
        val trial = this.context.getSharedPreferences(TrialPeriodStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val previousStart = trial.all[TrialPeriodStore.TRIAL_START_KEY] as Long?
        val expiredStart = System.currentTimeMillis() - TrialPeriodStore.TRIAL_DURATION_MILLIS - 1_000L
        assertTrue(trial.edit().putLong(TrialPeriodStore.TRIAL_START_KEY, expiredStart).commit())
        assertTrue(this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit())

        try {
            StudyDatabase(this.context).use { database ->
                assertTrue(database.loadStudies(installationId).isEmpty())
                database.recordStudyAndEnqueue(installationId, study, ReviewSchedule(study.subject, study.date, 0))
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    this.awaitNode(this.context.getString(R.string.trial_expired_preserved))
                    this.setText(R.string.account_email, "t11-a@example.test")
                    this.setText(R.string.account_password, this.password)
                    val click = AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK
                    fun tap(label: Int) {
                        assertTrue(this.awaitNode(this.context.getString(label), click).performAction(click.id))
                    }

                    database.writableDatabase.execSQL(
                        "CREATE TRIGGER fail_trial_link BEFORE UPDATE OF account_id ON study_entries " +
                            "BEGIN SELECT RAISE(ABORT, 'trial link test'); END"
                    )
                    try {
                        tap(R.string.account_sign_in)
                        this.awaitNode(this.context.getString(R.string.account_link_failed))
                        assertNull(this.store.load())
                        assertEquals(listOf(study), database.loadStudies(installationId))
                        assertEquals(2, database.pendingChanges(installationId, 10).size)
                    } finally {
                        database.writableDatabase.execSQL("DROP TRIGGER fail_trial_link")
                    }

                    tap(R.string.account_sign_in)
                    this.awaitNode(this.context.getString(R.string.schedule_study))
                    val accountId = requireNotNull(this.store.load()).accountId
                    assertTrue(database.loadStudies(installationId).isEmpty())
                    assertTrue(database.pendingChanges(installationId, 10).isEmpty())
                    val queue = database.pendingChanges(accountId, 10).map { it.changeId }
                    assertTrue(database.pendingChanges(accountId, 10).any { it.entityId == study.id })
                    tap(R.string.nav_profile)
                    tap(R.string.profile_settings)
                    tap(R.string.account_sign_out)
                    tap(R.string.account_sign_out_confirm)
                    this.awaitNode(this.context.getString(R.string.trial_expired_preserved))
                    scenario.recreate()
                    this.awaitNode(this.context.getString(R.string.trial_expired_preserved))
                    assertNull(this.store.load())
                    assertTrue(study in database.loadStudies(accountId))
                    assertEquals(queue, database.pendingChanges(accountId, 10).map { it.changeId })
                }
            }
        } finally {
            val editor = trial.edit()
            previousStart?.let { editor.putLong(TrialPeriodStore.TRIAL_START_KEY, it) }
                ?: editor.remove(TrialPeriodStore.TRIAL_START_KEY)
            assertTrue(editor.commit())
        }
    }

    @Test
    fun corruptedCiphertextRequiresLoginAndRecoversTheSameStudiesAndQueue() = this.recoverAfter {
        val accountPrefs = this.context.getSharedPreferences("study_app_account_session", Context.MODE_PRIVATE)
        val bytes = Base64.decode(accountPrefs.getString("session_ciphertext", null), Base64.NO_WRAP)
        bytes[0] = (bytes[0].toInt() xor 1).toByte()
        accountPrefs.edit().putString("session_ciphertext", Base64.encodeToString(bytes, Base64.NO_WRAP)).commit()
    }

    @Test
    fun missingSessionKeyRequiresLoginAndRecoversTheSameStudiesAndQueue() = this.recoverAfter {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        keyStore.deleteEntry("study_app_account_session_key")
    }

    private fun recoverAfter(invalidateSession: () -> Unit) {
        val session = this.api.authenticate("t11-a@example.test", this.password)
        this.store.save(session)
        val study = StudyEntry(LocalDate.now(), "Recuperação " + UUID.randomUUID(), "", 25)
        this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit()

        StudyDatabase(this.context).use { database ->
            database.replaceStudies(session.accountId, listOf(study))
            database.enqueueStudyUpsert(session.accountId, study)
            val pending = database.pendingChanges(session.accountId, Int.MAX_VALUE).map { it.changeId }
            invalidateSession()
            // A background reader can be the first to encounter the unusable session.
            assertNull(AccountSessionStore(this.context).load())
            assertTrue(AccountSessionStore(this.context).requiresLogin())
            assertTrue(this.store.pendingRevocations().isNotEmpty())
            assertTrue(this.store.revokePending(this.api::logout))
            this.assertRevoked(session.refreshToken)

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val message = this.context.getString(R.string.account_login_required)
                this.awaitNode(message)
                scenario.recreate()
                this.awaitNode(message)
                this.setText(R.string.account_email, session.email)
                this.setText(R.string.account_password, this.password)
                val click = AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK
                assertTrue(this.awaitNode(this.context.getString(R.string.account_sign_in), click).performAction(click.id))
                this.awaitNode(this.context.getString(R.string.nav_home))
                assertEquals(session.accountId, this.store.load()?.accountId)
                assertFalse(this.store.requiresLogin())
                assertTrue(study in database.loadStudies(session.accountId))
                assertEquals(pending, database.pendingChanges(session.accountId, Int.MAX_VALUE).map { it.changeId })
            }
        }
    }

    private fun setText(label: Int, value: String) {
        val action = AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_TEXT
        val node = this.awaitNode(this.context.getString(label), action)
        assertTrue(node.performAction(action.id, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }))
    }

    private fun awaitNode(label: String, action: AccessibilityNodeInfo.AccessibilityAction? = null): AccessibilityNodeInfo {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val deadline = SystemClock.elapsedRealtime() + 15_000L

        do {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) automation.clearCache()

            val node = automation.rootInActiveWindow?.let { this.nodes(it) }
                ?.filter { it.text?.toString() == label || it.contentDescription?.toString() == label }
                ?.flatMap { generateSequence(it) { parent -> parent.parent } }
                ?.firstOrNull { it.isVisibleToUser && (action == null || action in it.actionList) }

            if (node != null) return node

            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("Controle indisponível: $label")
    }

    private fun nodes(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(node)

        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { yieldAll(this@AccountSessionLifecycleTest.nodes(it)) }
        }

    }

    private fun assertRevoked(token: String) {
        try {
            this.api.refresh(token)
            fail("A sessão revogada ainda aceitou renovação.")
        } catch (e: StudyApiException) {
            assertEquals(401, e.statusCode)
        }
    }

    private fun syncWorker(owner: String, refresh: (String) -> AccountSession): StudySyncWorker =
        TestListenableWorkerBuilder<StudySyncWorker>(this.context)
            .setInputData(workDataOf(StudySyncWorker.ACCOUNT_ID_KEY to owner))
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker =
                    StudySyncWorker(appContext, workerParameters, this@AccountSessionLifecycleTest.api, refresh)
            }).build()

    private suspend fun runScheduledRevocation() = withTimeout(10_000L) {
        val workManager = WorkManager.getInstance(context)
        val work = workManager.getWorkInfosByTagFlow(SessionRevocationWorker::class.java.name)
            .first { jobs -> jobs.any { it.state == WorkInfo.State.ENQUEUED } }
            .single { it.state == WorkInfo.State.ENQUEUED }
        val driver = requireNotNull(WorkManagerTestInitHelper.getTestDriver(context))
        driver.setAllConstraintsMet(work.id)
        val finished = workManager.getWorkInfoByIdFlow(work.id).first { it?.state?.isFinished == true }
        assertEquals(WorkInfo.State.SUCCEEDED, finished?.state)
    }

    private fun revocationWorker(logout: (String) -> Unit): SessionRevocationWorker =
        TestListenableWorkerBuilder<SessionRevocationWorker>(this.context)
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker =
                    SessionRevocationWorker(appContext, workerParameters, logout)
            }).build()
}
