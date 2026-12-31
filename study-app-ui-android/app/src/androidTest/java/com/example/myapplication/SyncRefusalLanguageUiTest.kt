package com.example.myapplication

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppLanguageStore
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.data.sync.SyncRejection
import com.example.myapplication.feature.study.data.sync.refusedSyncStatus
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncRefusalLanguageUiTest : OfflineStudyUiTest() {
    private val accountId = UUID.randomUUID().toString()
    private val study = StudyEntry(LocalDate.now(), "Física", "", 25)
    private var prepared = false

    @Before
    fun setUp() {
        this.assertOfflineAndSignedOut()
        this.prepared = true
        assertTrue(this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit())
        AccountSessionStore(this.context).save(AccountSession(this.accountId, "sync@example.invalid", "test-access", ""))
        StudyDatabase(this.context).use { database ->
            database.replaceStudies(this.accountId, listOf(this.study))
            database.enqueueStudyUpsert(this.accountId, this.study)
        }
    }

    @After
    fun tearDown() {

        if (!this.prepared) return

        StudyDatabase(this.context).use { it.deleteAccountData(this.accountId) }
        this.syncStatus().edit().clear().commit()
        AccountSessionStore(this.context).clear()
        AppLanguageStore.select(this.context, AppLanguage.SYSTEM)
    }

    @Test
    fun aStoredRejectionIsShownInTheLanguageChosenLater() {
        StudyDatabase(this.context).use { database ->
            val change = database.pendingChanges(this.accountId, 10).single()
            database.rejectPendingChange(this.accountId, change.changeId, SyncRejection.STUDY_DATE_IN_FUTURE)
        }

        this.openIn(AppLanguage.SPANISH) {
            this.click("Un cambio bloqueó la sincronización. Toca para corregirlo o descartar el envío.")
            this.awaitVisible("La fecha del estudio debe ser hoy o anterior.")
        }
        this.openIn(AppLanguage.ENGLISH) {
            this.click("A change blocked syncing. Tap to fix it or discard it.")
            this.awaitVisible("The study date must be today or earlier.")
        }
    }

    @Test
    fun aRefusedSyncIsShownInTheLanguageChosenLater() {
        assertTrue(this.syncStatus().edit()
            .putString("${StudySyncWorker.ERROR_KEY}.${this.accountId}", refusedSyncStatus(403)).commit())

        this.openIn(AppLanguage.SPANISH) {
            this.awaitVisible("Sincronización en pausa: el servidor rechazó el envío (error 403).")
        }
        this.openIn(AppLanguage.ENGLISH) {
            this.awaitVisible("Sync paused: the server refused the data (error 403).")
        }
    }

    private fun openIn(appLanguage: AppLanguage, check: () -> Unit) {
        AppLanguageStore.select(this.context, appLanguage)
        ActivityScenario.launch(MainActivity::class.java).use { check() }
    }

    private fun syncStatus() =
        this.context.getSharedPreferences(StudySyncWorker.SYNC_STATUS_PREFERENCES, Context.MODE_PRIVATE)
}
