package com.example.myapplication.feature.account.data

import android.content.Context
import androidx.work.await
import com.example.myapplication.core.data.remote.StudyApiException
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.pomodoro.data.local.PomodoroSessionStore
import com.example.myapplication.feature.pomodoro.data.service.PomodoroNotificationService
import com.example.myapplication.feature.study.data.local.FlashcardConsentStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.data.reminder.ReviewReminderReceiver
import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

internal class AccountDeletion(
    context: Context,
    private val studyApiClient: StudyApiClient = StudyApiClient()
) {
    private val appContext = context.applicationContext
    private val accountSessionStore = AccountSessionStore(context)

    // Keep the server response and journal write together across Activity recreation.
    suspend fun request(accountId: String, password: String): AccountDeletionError? =
        withContext(NonCancellable + Dispatchers.IO) {
            Companion.deletionMutex.withLock {
                val accountSessionStore = this@AccountDeletion.accountSessionStore

                if (this@AccountDeletion.accountSessionStore.pendingDeletion() != null) return@withLock AccountDeletionError.SESSION

                val previousReceipt = this@AccountDeletion.accountSessionStore.deletionReceipt(accountId)

                if (previousReceipt != null && this@AccountDeletion.receiptConfirmed(previousReceipt)) {
                    this@AccountDeletion.accountSessionStore.confirmDeletion(accountId)
                    return@withLock null
                }

                val session = this@AccountDeletion.accountSessionStore.load()?.takeIf { it.accountId == accountId }
                    ?: return@withLock AccountDeletionError.SESSION
                val receiptId = this@AccountDeletion.accountSessionStore.prepareDeletion(accountId)
                val error = this@AccountDeletion.requestDeletion(session, password, receiptId)

                if (error != null && !this@AccountDeletion.receiptConfirmed(receiptId)) return@withLock error

                this@AccountDeletion.accountSessionStore.confirmDeletion(accountId)
                null
            }
        }

    private suspend fun requestDeletion(
        session: AccountSession, password: String, receiptId: String
    ): AccountDeletionError? = try {
        this.deleteWithSession(session, password, receiptId)
        null
    } catch (exception: StudyApiException) {
        when {
            exception.isIncorrectPassword() -> AccountDeletionError.PASSWORD
            exception.statusCode == 401 -> AccountDeletionError.SESSION
            exception.statusCode == 429 -> AccountDeletionError.RATE_LIMIT
            else -> AccountDeletionError.REMOTE
        }
    } catch (_: IOException) {
        AccountDeletionError.CONNECTION
    } catch (_: JSONException) {
        AccountDeletionError.REMOTE
    }

    suspend fun recoverConfirmation() = withContext(Dispatchers.IO) {
        Companion.deletionMutex.withLock {
            val accountSessionStore = this@AccountDeletion.accountSessionStore

            if (this@AccountDeletion.accountSessionStore.pendingDeletion() != null) return@withLock

            val confirmedAccountId = this@AccountDeletion.accountSessionStore.deletionReceipts().entries
                .firstOrNull { (_, receiptId) -> this@AccountDeletion.receiptConfirmed(receiptId) }?.key

            if (confirmedAccountId != null) this@AccountDeletion.accountSessionStore.confirmDeletion(confirmedAccountId)

        }
    }

    private fun receiptConfirmed(receiptId: String): Boolean = try {
        this.studyApiClient.deletionConfirmed(receiptId)
    } catch (_: IOException) {
        false
    }

    private suspend fun deleteWithSession(session: AccountSession, password: String, receiptId: String) {
        try {
            this.studyApiClient.deleteAccount(session.accessToken, password, receiptId)
        } catch (exception: StudyApiException) {

            if (exception.statusCode != 401 || exception.isIncorrectPassword()) throw exception

            val current = this.accountSessionStore.load()?.takeIf { it.accountId == session.accountId }
                ?: throw exception

            if (current.refreshToken.isBlank()) {
                this.accountSessionStore.requireNewLogin(current)
                throw exception
            }

            val refreshed = try {
                if (current != session) current else this.accountSessionStore.renew(current, this.studyApiClient::refresh)
            } catch (refreshFailure: StudyApiException) {

                if (refreshFailure.statusCode == 401) this.accountSessionStore.requireNewLogin(current)

                throw refreshFailure
            } ?: this.accountSessionStore.load()?.takeIf { it.accountId == session.accountId && it != session }
                ?: throw exception

            try {
                this.studyApiClient.deleteAccount(refreshed.accessToken, password, receiptId)
            } catch (retryFailure: StudyApiException) {

                if (retryFailure.statusCode == 401 && !retryFailure.isIncorrectPassword()) {
                    this.accountSessionStore.requireNewLogin(refreshed)
                }

                throw retryFailure
            }
        }
    }

    suspend fun finishPending() = withContext(Dispatchers.IO) {
        Companion.deletionMutex.withLock {
            val accountId = this@AccountDeletion.accountSessionStore.pendingDeletion() ?: return@withLock
            val context = this@AccountDeletion.appContext

            withContext(Dispatchers.Main.immediate) {

                if (this@AccountDeletion.accountSessionStore.load() == null) {
                    PomodoroNotificationService.stop(context)
                    ReviewReminderReceiver.cancelNotification(context)
                }

            }

            StudySyncWorker.cancel(context, accountId).await()
            StudyDatabase(context).use { it.deleteAccountData(accountId) }
            PomodoroSessionStore.deleteAccountSession(context, accountId)
            check(FlashcardConsentStore(context, accountId).clear())
            val syncStatus = context.getSharedPreferences(StudySyncWorker.SYNC_STATUS_PREFERENCES, Context.MODE_PRIVATE)
            check(syncStatus.edit().remove("${StudySyncWorker.ERROR_KEY}.$accountId").commit())
            this@AccountDeletion.accountSessionStore.finishDeletion(accountId)
        }
    }

    private fun StudyApiException.isIncorrectPassword(): Boolean {

        if (statusCode != 401) return false

        return try {
            val body = JSONObject(responseBody)
            // The text is only for a server published before it started sending the code.
            body.optString("code") == INVALID_CREDENTIALS_CODE ||
                body.optString("detail") == "Email or password is incorrect."
        } catch (_: JSONException) {
            false
        }
    }

    private companion object {
        const val INVALID_CREDENTIALS_CODE = "INVALID_CREDENTIALS"
        val deletionMutex = Mutex()
    }
}

internal enum class AccountDeletionError {
    PASSWORD, SESSION, RATE_LIMIT, REMOTE, CONNECTION
}
