package com.example.myapplication.feature.study.data.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.myapplication.MainActivity
import com.example.myapplication.R
import com.example.myapplication.core.data.AppLanguageStore
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReviewReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReviewReminderScheduler.scheduleDaily(context)
        this.createNotificationChannel(context)

        if (!this.hasNotificationPermission(context)) return

        val pendingResult = super.goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                this@ReviewReminderReceiver.remind(context)
            } catch (_: SQLiteException) {
                // Today's reminder is lost, but tomorrow's is already scheduled.
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal suspend fun remind(context: Context) {
        val today = LocalDate.now()
        val (owner, dueReviews, scheduledStudies) = withContext(Dispatchers.IO) {
            val owner = this@ReviewReminderReceiver.currentOwner(context)
            Triple(
                owner,
                ReviewScheduleStore(context, owner).load().filter { !it.dueDate.isAfter(today) },
                LocalStudyDataStore(context, owner).loadScheduledStudies().filter { !it.date.isAfter(today) }
            )
        }

        withContext(Dispatchers.Main) {

            // The account may have been left or deleted while its data was being read.
            if (this@ReviewReminderReceiver.currentOwner(context) == owner) {
                this@ReviewReminderReceiver.notify(context, dueReviews, scheduledStudies)
            }

        }
    }

    private fun currentOwner(context: Context): String =
        AccountSessionStore(context).load()?.accountId ?: DeviceIdentityStore(context).installationId()

    @SuppressLint("MissingPermission")
    private fun notify(context: Context, dueReviews: List<ReviewSchedule>, scheduledStudies: List<ScheduledStudy>) {

        if (dueReviews.isEmpty() && scheduledStudies.isEmpty()) {
            Companion.cancelNotification(context)
            return
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            OPEN_APP_REQUEST_CODE,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val texts = AppLanguageStore.localizedContext(context)
        val reviewCount = texts.resources.getQuantityString(
            R.plurals.review_reminder_count,
            dueReviews.size,
            dueReviews.size
        )
        val scheduledCount = texts.resources.getQuantityString(
            R.plurals.scheduled_study_reminder_count,
            scheduledStudies.size,
            scheduledStudies.size
        )
        val summary = listOfNotNull(
            reviewCount.takeIf { dueReviews.isNotEmpty() },
            scheduledCount.takeIf { scheduledStudies.isNotEmpty() }
        ).joinToString(texts.getString(R.string.reminder_summary_separator))
        val notificationLines = buildList {

            if (dueReviews.isNotEmpty()) {
                add(reviewCount)

                dueReviews.map { it.subject }.distinct().forEach {
                    add(texts.getString(R.string.review_reminder_subject, it))
                }

            }

            if (scheduledStudies.isNotEmpty()) {
                add(scheduledCount)

                scheduledStudies.map { it.subject }.distinct().forEach {
                    add(texts.getString(R.string.scheduled_reminder_subject, it))
                }

            }

        }
        val notification = NotificationCompat.Builder(context, REVIEW_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(texts.getString(R.string.review_reminder_title))
            .setContentText(summary)
            .setStyle(
                NotificationCompat.InboxStyle().also { style ->
                    notificationLines.forEach(style::addLine)
                    style.setSummaryText(texts.getString(R.string.reminder_tap_to_open))
                }
            )
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context)
            .notify(REMINDER_NOTIFICATION_ID, notification)
    }

    private fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun createNotificationChannel(context: Context) {
        val texts = AppLanguageStore.localizedContext(context)
        val channel = NotificationChannel(
            REVIEW_CHANNEL_ID,
            texts.getString(R.string.review_reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = texts.getString(R.string.review_reminder_channel_description)
        }
        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    companion object {
        private const val REVIEW_CHANNEL_ID = "study_review_reminders"
        private const val REMINDER_NOTIFICATION_ID = 7001
        private const val OPEN_APP_REQUEST_CODE = 7002

        internal fun cancelNotification(context: Context) {
            NotificationManagerCompat.from(context).cancel(REMINDER_NOTIFICATION_ID)
        }
    }
}
