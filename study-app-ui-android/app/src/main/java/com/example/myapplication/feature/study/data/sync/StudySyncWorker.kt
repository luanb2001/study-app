package com.example.myapplication.feature.study.data.sync

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteException
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.myapplication.R
import com.example.myapplication.core.data.AppLanguageStore
import com.example.myapplication.core.data.remote.StudyApiException
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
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

            try {
                StudyDatabase(context).use { database ->
                    this@StudySyncWorker.synchronize(database, accountId, session)
                }
            } catch (_: SQLiteException) {
                // The tokens may have been renewed during the run, so the session is read again.
                val currentSession = this@StudySyncWorker.sessionStore.load()

                if (currentSession?.accountId != accountId) return@withContext Result.success()

                this@StudySyncWorker.retryAfterFailure(currentSession)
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
            } catch (_: JSONException) {
                // An answer that is not from the API, or was cut short.
                return this.retryAfterFailure(currentSession)
            }

            try {
                this.sessionStore.ifCurrent(currentSession) {
                    studyDatabase.applySyncPage(accountId, response.accepted, response.changes, response.cursor)
                } ?: return Result.success()
            } catch (_: JSONException) {
                return this.stopAtUnknownData(currentSession)
            } catch (_: IllegalArgumentException) {
                return this.stopAtUnknownData(currentSession)
            }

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
            val conflict = exception.conflict() ?: return this.retryAfterFailure(session)
            studyDatabase.recordConflict(accountId, conflict)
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

    /** The page was rolled back and the cursor did not move, so a newer app version receives the same data again. */
    private fun stopAtUnknownData(session: AccountSession): Result {
        this.sessionStore.ifCurrent(session) {
            this.saveFailure(session.accountId, UNKNOWN_DATA_STATUS)
            this.notifySyncStatus()
        }
        return Result.failure()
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

    private fun StudyApiException.conflict(): PendingSyncConflict? = try {
        val body = JSONObject(responseBody)
        PendingSyncConflict(
            entityType = body.getString("entityType"),
            entityId = body.getString("entityId"),
            submittedVersion = body.getLong("submittedVersion"),
            serverVersion = body.getLong("currentVersion"),
            serverOperation = body.getString("serverOperation"),
            localOperation = "",
            localPayload = null,
            serverPayload = body.optJSONObject("serverPayload")
        )
    } catch (_: JSONException) {
        null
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
        val detail = try {
            JSONObject(responseBody).optString("detail")
        } catch (_: JSONException) {
            ""
        }
        return detail.ifBlank {
            AppLanguageStore.localizedContext(this@StudySyncWorker.applicationContext)
                .getString(R.string.sync_error_refused, statusCode)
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
        const val UNKNOWN_DATA_STATUS = "SYNC_UNKNOWN_DATA"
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
