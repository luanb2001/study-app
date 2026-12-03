package com.example.myapplication.feature.account.data

import android.content.Context
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.data.service.PomodoroNotificationService
import com.example.myapplication.feature.study.data.local.StudyDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class AccountDataLink(context: Context, private val accountSessionStore: AccountSessionStore) {
    private val appContext = context.applicationContext

    suspend fun completeAuthentication(installationId: String, session: AccountSession) =
        withContext(Dispatchers.IO) {
            checkNotNull(this@AccountDataLink.accountSessionStore.ifAccountAvailable(session.accountId) {
                StudyDatabase(this@AccountDataLink.appContext).use { studyDatabase ->
                    this@AccountDataLink.claim(installationId, session.accountId, studyDatabase)
                }
                this@AccountDataLink.accountSessionStore.save(session)
                PomodoroNotificationService.restoreIfActive(this@AccountDataLink.appContext)
            })
        }

    fun claimForCurrentSession(
        installationId: String, session: AccountSession, studyDatabase: StudyDatabase
    ): Boolean = this.accountSessionStore.ifCurrent(session) {
        this.claim(installationId, session.accountId, studyDatabase)
    } != null

    private fun claim(installationId: String, accountId: String, studyDatabase: StudyDatabase) {
        studyDatabase.claimDeviceData(installationId, accountId)
        PomodoroSessionStore.claimDeviceSession(this.appContext, installationId, accountId)
    }
}
