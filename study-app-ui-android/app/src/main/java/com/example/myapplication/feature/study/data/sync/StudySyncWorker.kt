package com.example.myapplication.feature.study.data.sync

import android.content.Context
import android.content.Intent
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.core.data.remote.StudyApiException
import com.example.myapplication.feature.account.domain.model.AccountSession
import com.example.myapplication.feature.study.data.local.StudyDatabase
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

class StudySyncWorker internal constructor(
    context: Context,
    parameters: WorkerParameters,
    private val studyApiClient: StudyApiClient,
    private val refreshSession: (String) -> AccountSession = studyApiClient::refresh
) : CoroutineWorker(context, parameters) {
    constructor(context: Context, parameters: WorkerParameters) : this(context, parameters, StudyApiClient())

    private val sessionStore = AccountSessionStore(context)

    override suspend fun doWork(): Result {
        val accountId = super.inputData.getString(ACCOUNT_ID_KEY) ?: return Result.failure()
        val context = super.applicationContext
        return withContext(Dispatchers.IO) {
            val session = this@StudySyncWorker.sessionStore.load() ?: return@withContext Result.success()

            if (session.accountId != accountId) return@withContext Result.success()

            StudyDatabase(context).use { database ->
                this@StudySyncWorker.synchronize(database, accountId, session)
            }
        }
    }

    private suspend fun synchronize(
        studyDatabase: StudyDatabase,
        accountId: String,
        session: AccountSession
    ): Result {
        var currentSession = session
        var cursor = studyDatabase.syncCursor(accountId)
        var shouldContinue = true
        var pages = 0

        while (shouldContinue && pages < MAX_PAGES_PER_RUN) {

            if (this.sessionStore.load() != currentSession) return Result.success()

            if (studyDatabase.rejectedChange(accountId) != null ||
                studyDatabase.pendingConflicts(accountId).isNotEmpty()
            ) return Result.success()

            val pending = studyDatabase.pendingChanges(accountId, UPLOAD_BATCH_SIZE)
            val response = try {
                try {
                    this.studyApiClient.synchronize(currentSession.accessToken, cursor, pending)
                } catch (exception: StudyApiException) {

                    if (exception.statusCode != 401 || currentSession.refreshToken.isBlank()) {
                        throw exception
                    }

                    val refreshed = this.sessionStore.renew(currentSession, this.refreshSession)
                        ?: return Result.success()
                    currentSession = refreshed
                    this.studyApiClient.synchronize(refreshed.accessToken, cursor, pending)
                }
            } catch (exception: StudyApiException) {
                return this.sessionStore.ifCurrent(currentSession) {
                    this.handleSyncError(studyDatabase, currentSession, pending, exception)
                } ?: Result.success()
            } catch (_: IOException) {
                return this.retryAfterFailure(currentSession)
            }

            this.sessionStore.ifCurrent(currentSession) {
                studyDatabase.applySyncPage(accountId, response.accepted, response.changes, response.cursor)
            } ?: return Result.success()

            cursor = maxOf(cursor, response.cursor)
            this.notifySyncStatus()
            pages++
            shouldContinue = response.hasMore || pending.size == UPLOAD_BATCH_SIZE
        }

        if (shouldContinue) return Result.retry()

        this.sessionStore.ifCurrent(currentSession) {
            this.clearFailure(accountId)
            this.notifySyncStatus()
        }
        return Result.success()
    }

    private fun handleSyncError(
        studyDatabase: StudyDatabase,
        session: AccountSession,
        pending: List<PendingSyncChange>,
        exception: StudyApiException
    ): Result {
        val accountId = session.accountId

        if (exception.statusCode == 429) return this.retryAfterFailure(session)

        if (exception.statusCode == 409) {
            val conflictBody = JSONObject(exception.responseBody)
            studyDatabase.recordConflict(
                accountId,
                PendingSyncConflict(
                    entityType = conflictBody.getString("entityType"),
                    entityId = conflictBody.getString("entityId"),
                    submittedVersion = conflictBody.getLong("submittedVersion"),
                    serverVersion = conflictBody.getLong("currentVersion"),
                    serverOperation = conflictBody.getString("serverOperation"),
                    localOperation = "",
                    localPayload = null,
                    serverPayload = conflictBody.optJSONObject("serverPayload")
                )
            )
            this.clearFailure(accountId)
            this.notifySyncStatus()
            return Result.success()
        }

        if (exception.statusCode == 401) {
            this.sessionStore.requireNewLogin(session)
            this.clearFailure(accountId)
            this.notifySyncStatus()
            // The login screen owns recovery. Allow work enqueued by a new login to run.
            return Result.success()
        }

        val rejectedId = exception.rejectedChangeId()

        if (rejectedId != null && pending.any { it.changeId == rejectedId }) {
            studyDatabase.rejectPendingChange(accountId, rejectedId, exception.userMessage())
            this.clearFailure(accountId)
            this.notifySyncStatus()
            return Result.success()
        }

        if (exception.statusCode in 400..499) {
            this.saveFailure(accountId, exception.userMessage())
            this.notifySyncStatus()
            return Result.failure(
                Data.Builder().putString(ERROR_KEY, exception.userMessage()).build()
            )
        }

        return this.retryAfterFailure(session)
    }

    private fun retryAfterFailure(session: AccountSession): Result {
        this.sessionStore.ifCurrent(session) {
            this.saveFailure(session.accountId, RETRY_STATUS)
            this.notifySyncStatus()
        }
        return Result.retry()
    }

    private fun saveFailure(accountId: String, message: String) {
        super.applicationContext.getSharedPreferences(SYNC_STATUS_PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString("$ERROR_KEY.$accountId", message)
            .apply()
    }

    private fun clearFailure(accountId: String) {
        super.applicationContext.getSharedPreferences(SYNC_STATUS_PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .remove("$ERROR_KEY.$accountId")
            .apply()
    }

    private fun StudyApiException.rejectedChangeId(): String? {

        if (statusCode != 400) return null

        return try {
            JSONObject(responseBody).optString("changeId").takeIf { it.isNotBlank() }
        } catch (_: JSONException) {
            null
        }
    }

    private fun StudyApiException.userMessage(): String {

        if (responseBody.isBlank()) return message ?: "Synchronization failed."

        return try {
            JSONObject(responseBody).optString("detail")
                .ifBlank { message ?: "Synchronization failed." }
        } catch (exception: JSONException) {
            message ?: "Synchronization failed."
        }
    }

    private fun notifySyncStatus() {
        super.applicationContext.sendBroadcast(
            Intent(SYNC_COMPLETED_ACTION).setPackage(super.applicationContext.packageName)
        )
    }

    companion object {
        const val SYNC_COMPLETED_ACTION = "com.example.myapplication.SYNC_COMPLETED"
        const val ACCOUNT_ID_KEY = "account_id"
        const val ERROR_KEY = "sync_error"
        const val SYNC_STATUS_PREFERENCES = "study_sync_status"
        const val RETRY_STATUS = "SYNC_RETRY"
        const val CONFLICT_STATUS = "SYNC_CONFLICT"
        const val AUTH_REQUIRED_STATUS = "AUTH_REQUIRED"
        private const val WORK_NAME_PREFIX = "study-sync-"
        private const val UPLOAD_BATCH_SIZE = 100
        private const val MAX_PAGES_PER_RUN = 20

        fun observeWork(context: Context, accountId: String) =
            WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(WORK_NAME_PREFIX + accountId)

        internal fun cancel(context: Context, accountId: String) =
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME_PREFIX + accountId)

        fun enqueue(context: Context, accountId: String) {
            AccountSessionStore(context).ifAccountAvailable(accountId) {
                this.enqueueForAccount(context, accountId)
            }
        }

        private fun enqueueForAccount(context: Context, accountId: String) {
            val request = OneTimeWorkRequestBuilder<StudySyncWorker>()
                .setInputData(Data.Builder().putString(ACCOUNT_ID_KEY, accountId).build())
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_NAME_PREFIX + accountId,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        }
    }
}
