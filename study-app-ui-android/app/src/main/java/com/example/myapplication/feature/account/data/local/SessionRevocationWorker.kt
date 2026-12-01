package com.example.myapplication.feature.account.data.local

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SessionRevocationWorker internal constructor(
    context: Context,
    parameters: WorkerParameters,
    private val logout: (String) -> Unit
) : CoroutineWorker(context, parameters) {
    constructor(context: Context, parameters: WorkerParameters) : this(context, parameters, StudyApiClient()::logout)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (AccountSessionStore(applicationContext).revokePending(this@SessionRevocationWorker.logout)) {
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        fun enqueue(context: Context) {
            val work = OneTimeWorkRequestBuilder<SessionRevocationWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("session-revocations", ExistingWorkPolicy.APPEND_OR_REPLACE, work)
        }
    }
}
