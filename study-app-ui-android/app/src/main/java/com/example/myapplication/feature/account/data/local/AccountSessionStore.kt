package com.example.myapplication.feature.account.data.local

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.myapplication.feature.account.domain.model.AccountSession
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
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
import org.json.JSONException
import org.json.JSONObject

internal data class AccountAccess(
    val session: AccountSession?,
    val loginRequired: Boolean,
    val pendingDeletion: String?,
    val deletionCompleted: Boolean
)

class AccountSessionStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences by lazy {
        this.appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    fun load(): AccountSession? = synchronized(lock) {
        try {

            if (!this.preferences.contains(CIPHERTEXT_KEY) && !this.preferences.contains(IV_KEY) &&
                !this.preferences.contains(REVOCATION_HANDLE)
            ) {
                return@synchronized null
            }

            val ciphertext = requireNotNull(this.preferences.getString(CIPHERTEXT_KEY, null))
            val iv = requireNotNull(this.preferences.getString(IV_KEY, null))
            val values = JSONObject(this.decrypt(KEY_ALIAS, iv, ciphertext))
            return@synchronized AccountSession(
                values.getString("accountId"), values.getString("email"),
                values.getString("accessToken"), values.optString("refreshToken")
            ).also { require(it.accountId.isNotBlank() && it.accessToken.isNotBlank() && it.email.isNotBlank()) }
        } catch (_: GeneralSecurityException) {
            // The key or authenticated ciphertext can no longer be used.
        } catch (_: JSONException) {
            // Legacy or damaged session data.
        } catch (_: IllegalArgumentException) {
            // Incomplete session, invalid Base64 or IV.
        } catch (_: ClassCastException) {
            // Preference has an unexpected type.
        }

        this.endSession(null, loginRequired = true)
        null
    }

    fun requiresLogin(): Boolean = this.preferences.getBoolean(LOGIN_REQUIRED, false)

    internal fun observeAccess(): Flow<AccountAccess> = callbackFlow {
        val stopObserving = this@AccountSessionStore.observeSession { trySend(Unit) }
        awaitClose { stopObserving() }
    }.conflate().map {
        synchronized(lock) {
            AccountAccess(
                this.load(), this.requiresLogin(), this.pendingDeletion(),
                this.preferences.getBoolean(DELETION_COMPLETED, false)
            )
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    fun observeSession(onChanged: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->

            if (key == null || key == CIPHERTEXT_KEY || key == IV_KEY || key == LOGIN_REQUIRED ||
                key == REVOCATION_HANDLE || key == PENDING_DELETION || key == DELETION_COMPLETED
            ) {
                onChanged()
            }

        }
        this.preferences.registerOnSharedPreferenceChangeListener(listener)
        onChanged()
        return { this.preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun save(session: AccountSession) = synchronized(lock) {
        check(this.isAccountAvailable(session.accountId))
        val old = this.load()
        val editor = this.preferences.edit()

        if (old != null && old.refreshToken != session.refreshToken) {
            this.queueRevocation(editor, old.accountId, old.refreshToken)
        }

        this.writeSession(editor, session)
        this.schedulePendingRevocations()
    }

    fun clear() = synchronized(lock) {
        this.endSession(this.load(), loginRequired = this.requiresLogin())
    }

    // Refreshes serialize with one another. Logout and login only take the short storage lock.
    suspend fun renew(expected: AccountSession, refresh: (String) -> AccountSession): AccountSession? =
        refreshMutex.withLock {

            if (this.load() != expected) return@withLock null

            val renewed = refresh(expected.refreshToken)
            synchronized(lock) {
                val editor = this.preferences.edit()

                if (renewed.accountId == expected.accountId && this.load() == expected) {
                    this.writeSession(editor, renewed)
                    renewed
                } else if (this.isAccountAvailable(renewed.accountId)) {
                    this.queueRevocation(editor, renewed.accountId, renewed.refreshToken)
                    check(editor.commit())
                    this.schedulePendingRevocations()
                    null
                } else {
                    null
                }

            }
        }

    fun <T : Any> ifCurrent(expected: AccountSession, operation: () -> T): T? = synchronized(lock) {

        if (this.load() != expected) return@synchronized null

        operation()
    }

    fun requireNewLogin(expected: AccountSession) = this.ifCurrent(expected) {
        this.endSession(expected, loginRequired = true)
    }

    internal fun deletionReceipt(accountId: String): String? =
        this.preferences.getString(DELETION_RECEIPT_PREFIX + accountId, null)

    internal fun prepareDeletion(accountId: String): String = synchronized(lock) {
        this.deletionReceipt(accountId) ?: UUID.randomUUID().toString().also { receiptId ->
            check(this.preferences.edit().putString(DELETION_RECEIPT_PREFIX + accountId, receiptId).commit())
        }
    }

    internal fun deletionReceipts(): Map<String, String> = this.preferences.all.mapNotNull { (key, value) ->
        val accountId = key.removePrefix(DELETION_RECEIPT_PREFIX)
        (accountId to (value as? String ?: return@mapNotNull null)).takeIf { accountId != key }
    }.toMap()

    internal fun pendingDeletion(): String? = this.preferences.getString(PENDING_DELETION, null)

    // Serialize account-owned writes with confirmation. After process restart there are no stale
    // writers, and the journal still guards the account until cleanup finishes.
    internal fun <T : Any> ifAccountAvailable(accountId: String, operation: () -> T): T? =
        synchronized(lock) {

            if (!this.isAccountAvailable(accountId)) return@synchronized null

            operation()
        }

    private fun isAccountAvailable(accountId: String): Boolean =
        accountId !in deletedAccounts && accountId != this.pendingDeletion()

    internal fun confirmDeletion(accountId: String) = synchronized(lock) {
        val editor = this.preferences.edit().putString(PENDING_DELETION, accountId)
            .remove(DELETION_RECEIPT_PREFIX + accountId)
        val active = this.load()
        val handleAccountId = this.preferences.getString(REVOCATION_ACCOUNT, null)

        if (active?.accountId == accountId || (active == null && handleAccountId == accountId)) {
            this.removeSession(editor)
            editor.remove(LOGIN_REQUIRED)
        }

        this.pendingRevocations().filter { it.startsWith("$REVOCATION_PREFIX$accountId.") }
            .forEach(editor::remove)
        deletedAccounts.add(accountId)
        check(editor.commit())
    }

    internal fun finishDeletion(accountId: String) = synchronized(lock) {
        check(this.pendingDeletion() == accountId)
        deletedAccounts.add(accountId)
        check(this.preferences.edit().remove(PENDING_DELETION).putBoolean(DELETION_COMPLETED, true).commit())
    }

    internal fun acknowledgeDeletion() = synchronized(lock) {
        check(this.preferences.edit().remove(DELETION_COMPLETED).commit())
    }

    private fun endSession(session: AccountSession?, loginRequired: Boolean) {
        val editor = this.preferences.edit()
        val handle = this.preferences.all[REVOCATION_HANDLE] as? String

        if (session != null && session.refreshToken.isNotBlank()) {
            this.queueRevocation(editor, session.accountId, session.refreshToken)
        } else if (handle != null) {
            // This independently encrypted copy can be retired even when the session is unreadable.
            val accountId = this.preferences.getString(REVOCATION_ACCOUNT, null)
            editor.putString(this.revocationKey(accountId), handle)
        }

        check(this.removeSession(editor).putBoolean(LOGIN_REQUIRED, loginRequired).commit())
        this.schedulePendingRevocations()
    }

    private fun removeSession(editor: SharedPreferences.Editor): SharedPreferences.Editor =
        editor.remove(CIPHERTEXT_KEY).remove(IV_KEY).remove(REVOCATION_HANDLE).remove(REVOCATION_ACCOUNT)

    private fun writeSession(editor: SharedPreferences.Editor, session: AccountSession) {
        val json = JSONObject().put("accountId", session.accountId).put("email", session.email)
            .put("accessToken", session.accessToken).put("refreshToken", session.refreshToken)
        val (iv, ciphertext) = this.encrypt(KEY_ALIAS, json.toString())

        if (session.refreshToken.isNotBlank()) {
            editor.putString(REVOCATION_HANDLE, this.sealToken(session.refreshToken))
                .putString(REVOCATION_ACCOUNT, session.accountId)
        } else {
            editor.remove(REVOCATION_HANDLE).remove(REVOCATION_ACCOUNT)
        }

        check(editor.putString(CIPHERTEXT_KEY, ciphertext).putString(IV_KEY, iv).remove(LOGIN_REQUIRED).commit())
    }

    private fun queueRevocation(editor: SharedPreferences.Editor, accountId: String, token: String) {

        if (token.isBlank()) return

        editor.putString(this.revocationKey(accountId), this.sealToken(token))
    }

    private fun revocationKey(accountId: String?): String =
        REVOCATION_PREFIX + accountId?.let { "$it." }.orEmpty() + UUID.randomUUID()

    private fun sealToken(token: String): String {
        val (iv, ciphertext) = this.encrypt(REVOCATION_ALIAS, token)
        return "$iv:$ciphertext"
    }

    internal fun pendingRevocations(): List<String> = this.preferences.all.keys.filter { it.startsWith(REVOCATION_PREFIX) }

    fun schedulePendingRevocations() {

        if (this.pendingRevocations().isNotEmpty()) {
            SessionRevocationWorker.enqueue(this.appContext)
        }

    }

    internal fun revokePending(logout: (String) -> Unit): Boolean {
        var complete = true

        for (id in this.pendingRevocations()) {
            try {
                val token = synchronized(lock) {
                    val value = this.preferences.getString(id, null) ?: return@synchronized null
                    this.decrypt(REVOCATION_ALIAS, value.substringBefore(':'), value.substringAfter(':'))
                } ?: continue
                logout(token)
                check(this.preferences.edit().remove(id).commit())
            } catch (_: IOException) {
                complete = false
            } catch (_: GeneralSecurityException) {
                complete = false
            } catch (_: IllegalArgumentException) {
                complete = false
            } catch (_: JSONException) {
                complete = false
            }
        }

        return complete
    }

    private fun encrypt(alias: String, text: String): Pair<String, String> {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        val cipher = try {
            val key = keyStore.getKey(alias, null) as? SecretKey ?: this.generateKey(alias)
            this.encryptionCipher(key)
        } catch (_: KeyPermanentlyInvalidatedException) {
            this.replaceInvalidKey(keyStore, alias)
        } catch (_: UnrecoverableKeyException) {
            this.replaceInvalidKey(keyStore, alias)
        }
        return this.encode(cipher.iv) to this.encode(cipher.doFinal(text.toByteArray(Charsets.UTF_8)))
    }

    private fun encryptionCipher(key: SecretKey): Cipher =
        Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }

    private fun replaceInvalidKey(keyStore: KeyStore, alias: String): Cipher {
        keyStore.deleteEntry(alias)
        return this.encryptionCipher(this.generateKey(alias))
    }

    private fun decrypt(alias: String, iv: String, ciphertext: String): String {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        val key = keyStore.getKey(alias, null) as? SecretKey ?: throw UnrecoverableKeyException()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        return String(cipher.doFinal(Base64.decode(ciphertext, Base64.NO_WRAP)), Charsets.UTF_8)
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun generateKey(alias: String): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        val lock = Any()
        val refreshMutex = Mutex()
        val deletedAccounts = mutableSetOf<String>()
        const val PREFERENCES_NAME = "study_app_account_session"
        const val CIPHERTEXT_KEY = "session_ciphertext"
        const val IV_KEY = "session_iv"
        const val LOGIN_REQUIRED = "login_required"
        const val REVOCATION_HANDLE = "active_revocation"
        const val REVOCATION_ACCOUNT = "active_revocation_account"
        const val REVOCATION_PREFIX = "pending_revocation."
        const val DELETION_RECEIPT_PREFIX = "account_deletion_receipt."
        const val PENDING_DELETION = "pending_account_deletion"
        const val DELETION_COMPLETED = "account_deletion_completed"
        const val KEY_ALIAS = "study_app_account_session_key"
        const val REVOCATION_ALIAS = "study_app_revocation_key"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
