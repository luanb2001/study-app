package com.example.myapplication.feature.pomodoro.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroPhase
import com.example.myapplication.feature.pomodoro.domain.model.PomodoroSessionState
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object PomodoroSessionStore {
    private val completionMutex = Mutex()

    private const val PREFERENCES_NAME = "pomodoro_session"
    private const val KEY_SUBJECT = "subject"
    private const val KEY_STUDY_MINUTES = "study_minutes"
    private const val KEY_BREAK_MINUTES = "break_minutes"
    private const val KEY_SESSION_COUNT = "session_count"
    private const val KEY_CURRENT_SESSION = "current_session"
    private const val KEY_PHASE = "phase"
    private const val KEY_REMAINING_SECONDS = "remaining_seconds"
    private const val KEY_IS_RUNNING = "is_running"
    private const val KEY_DEADLINE = "deadline"
    private const val KEY_COMPLETED_MINUTES = "completed_minutes"
    private const val KEY_COMPLETED_SESSIONS = "completed_sessions"
    private const val KEY_IS_REVIEW = "is_review"
    private const val KEY_SCHEDULED_STUDY_ID = "scheduled_study_id"
    private const val KEY_STUDY_ENTRY_ID = "study_entry_id"

    fun observe(context: Context, ownerId: String): Flow<PomodoroSessionState?> = callbackFlow {
        val preferences = this@PomodoroSessionStore.preferences(context)
        val ownerPrefix = "$ownerId."
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->

            if (key == null || key.startsWith(ownerPrefix)) trySend(Unit)

        }

        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(Unit)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().map { this.load(context, ownerId) }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun load(context: Context): PomodoroSessionState? = this.load(context, this.ownerId(context))

    fun load(context: Context, ownerId: String): PomodoroSessionState? {
        this.migrateLegacySession(context)
        val values = this.preferences(context).all
        val key = { name: String -> this.scopedKey(ownerId, name) }
        val subject = values[key(KEY_SUBJECT)] as String? ?: return null
        val phaseName = values[key(KEY_PHASE)] as String? ?: return null
        val phase = PomodoroPhase.entries.firstOrNull { it.name == phaseName } ?: return null
        return PomodoroSessionState(
            subject = subject,
            studyMinutes = values[key(KEY_STUDY_MINUTES)] as Int? ?: 25,
            breakMinutes = values[key(KEY_BREAK_MINUTES)] as Int? ?: 5,
            sessionCount = values[key(KEY_SESSION_COUNT)] as Int? ?: 4,
            currentSession = values[key(KEY_CURRENT_SESSION)] as Int? ?: 1,
            phase = phase,
            remainingSeconds = values[key(KEY_REMAINING_SECONDS)] as Int? ?: 0,
            isRunning = values[key(KEY_IS_RUNNING)] as Boolean? ?: false,
            deadlineElapsedRealtime = values[key(KEY_DEADLINE)] as Long? ?: 0L,
            completedStudyMinutes = values[key(KEY_COMPLETED_MINUTES)] as Int? ?: 0,
            completedSessionCount = values[key(KEY_COMPLETED_SESSIONS)] as Int? ?: 0,
            isReview = values[key(KEY_IS_REVIEW)] as Boolean? ?: false,
            scheduledStudyId = (values[key(KEY_SCHEDULED_STUDY_ID)] as String?).orEmpty(),
            studyEntryId = (values[key(KEY_STUDY_ENTRY_ID)] as String?).orEmpty()
        ).snapshot()
    }

    fun save(context: Context, state: PomodoroSessionState) =
        this.save(context, state, this.ownerId(context))

    fun save(context: Context, state: PomodoroSessionState, ownerId: String) {
        AccountSessionStore(context).ifAccountAvailable(ownerId) {
            this.editSession(context, state, ownerId).apply()
        }
    }

    suspend fun complete(
        context: Context,
        ownerId: String,
        expected: PomodoroSessionState,
        record: suspend (PomodoroSessionState) -> Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        this@PomodoroSessionStore.completionMutex.withLock {
            val current = this@PomodoroSessionStore.load(context, ownerId) ?: return@withLock false

            if (current.phase != PomodoroPhase.COMPLETED ||
                current.copy(studyEntryId = expected.studyEntryId) != expected ||
                (expected.studyEntryId.isNotEmpty() && current.studyEntryId != expected.studyEntryId)
            ) {
                return@withLock false
            }

            val pending = current.copy(studyEntryId = current.studyEntryId.ifEmpty { UUID.randomUUID().toString() })
            val saved = AccountSessionStore(context).ifAccountAvailable(ownerId) {
                this@PomodoroSessionStore.editSession(context, pending, ownerId).commit()
            }

            // Persist the identity even for timers restored from versions without a study ID.
            if (saved != true || !record(pending)) {
                return@withLock false
            }

            if (this@PomodoroSessionStore.load(context, ownerId) == pending) {
                this@PomodoroSessionStore.clear(context, ownerId)
            }

            true
        }
    }

    private fun editSession(
        context: Context,
        state: PomodoroSessionState,
        ownerId: String
    ): SharedPreferences.Editor {
        this.migrateLegacySession(context)
        val snapshot = state.snapshot()
        val key = { name: String -> this.scopedKey(ownerId, name) }
        return this.preferences(context).edit()
            .putString(key(KEY_SUBJECT), snapshot.subject)
            .putInt(key(KEY_STUDY_MINUTES), snapshot.studyMinutes)
            .putInt(key(KEY_BREAK_MINUTES), snapshot.breakMinutes)
            .putInt(key(KEY_SESSION_COUNT), snapshot.sessionCount)
            .putInt(key(KEY_CURRENT_SESSION), snapshot.currentSession)
            .putString(key(KEY_PHASE), snapshot.phase.name)
            .putInt(key(KEY_REMAINING_SECONDS), snapshot.remainingSeconds)
            .putBoolean(key(KEY_IS_RUNNING), snapshot.isRunning)
            .putLong(key(KEY_DEADLINE), snapshot.deadlineElapsedRealtime)
            .putInt(key(KEY_COMPLETED_MINUTES), snapshot.completedStudyMinutes)
            .putInt(key(KEY_COMPLETED_SESSIONS), snapshot.completedSessionCount)
            .putBoolean(key(KEY_IS_REVIEW), snapshot.isReview)
            .putString(key(KEY_SCHEDULED_STUDY_ID), snapshot.scheduledStudyId)
            .putString(key(KEY_STUDY_ENTRY_ID), snapshot.studyEntryId)
    }

    fun clear(context: Context) = this.clear(context, this.ownerId(context))

    fun clear(context: Context, ownerId: String) {
        this.migrateLegacySession(context)
        this.removeSession(context, ownerId).apply()
    }

    internal fun deleteAccountSession(context: Context, accountId: String) {
        check(this.removeSession(context, accountId).commit())
    }

    private fun removeSession(context: Context, ownerId: String): SharedPreferences.Editor {
        val editor = this.preferences(context).edit()

        this.SESSION_KEYS.forEach { editor.remove(this.scopedKey(ownerId, it)) }

        return editor
    }

    fun claimDeviceSession(context: Context, installationId: String, accountId: String) {
        val deviceSession = this.load(context, installationId) ?: return
        this.save(context, deviceSession, accountId)
        this.clear(context, installationId)
    }

    private fun ownerId(context: Context): String =
        AccountSessionStore(context).load()?.accountId
            ?: DeviceIdentityStore(context).installationId()

    private fun scopedKey(ownerId: String, key: String) = "$ownerId.$key"

    private fun migrateLegacySession(context: Context) {
        val preferences = this.preferences(context)

        if (preferences.getString(KEY_SUBJECT, null) == null) return
        val currentOwnerId = this.ownerId(context)
        val subjectKey = this.scopedKey(currentOwnerId, KEY_SUBJECT)

        if (preferences.getString(subjectKey, null) == null) {
            val editor = preferences.edit()
            this.SESSION_KEYS.forEach { key ->

                when (val value = preferences.all[key]) {
                    is String -> editor.putString(this.scopedKey(currentOwnerId, key), value)
                    is Int -> editor.putInt(this.scopedKey(currentOwnerId, key), value)
                    is Boolean -> editor.putBoolean(this.scopedKey(currentOwnerId, key), value)
                    is Long -> editor.putLong(this.scopedKey(currentOwnerId, key), value)
                }

            }
            editor.apply()
        }

        val editor = preferences.edit()
        this.SESSION_KEYS.forEach(editor::remove)
        editor.apply()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val SESSION_KEYS = setOf(
        KEY_SUBJECT,
        KEY_STUDY_MINUTES,
        KEY_BREAK_MINUTES,
        KEY_SESSION_COUNT,
        KEY_CURRENT_SESSION,
        KEY_PHASE,
        KEY_REMAINING_SECONDS,
        KEY_IS_RUNNING,
        KEY_DEADLINE,
        KEY_COMPLETED_MINUTES,
        KEY_COMPLETED_SESSIONS,
        KEY_IS_REVIEW,
        KEY_SCHEDULED_STUDY_ID,
        KEY_STUDY_ENTRY_ID
    )
}
