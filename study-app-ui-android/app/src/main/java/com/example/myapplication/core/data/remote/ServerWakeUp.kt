package com.example.myapplication.core.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The free hosting plan puts the API to sleep after a few idle minutes, and the
 * first request then waits for the server to start. This object asks `/health`
 * until the server answers, so the real request is sent only once, to a server
 * that is already up. Requests that would not be safe to repeat are never retried.
 * Without a network there is nothing to wait for, so it gives up at once.
 */
internal object ServerWakeUp {
    private const val HEALTH_PATH = "/health"
    private const val AWAKE_WINDOW_MILLIS = 8L * 60 * 1000
    private const val WAKE_BUDGET_MILLIS = 150_000L
    private const val CONNECT_TIMEOUT_MILLIS = 15_000
    private const val READ_TIMEOUT_MILLIS = 60_000
    private const val FIRST_RETRY_DELAY_MILLIS = 2_000L
    private const val MAX_RETRY_DELAY_MILLIS = 8_000L

    private val lock = Any()
    private val lastAnswerByServer = mutableMapOf<String, Long>()

    // Until a context is given, every attempt runs, as before.
    @Volatile
    private var hasNetwork: () -> Boolean = { true }

    /** Lets the wake-up stop waiting as soon as the device has no network. */
    fun watchNetwork(context: Context) {
        val connectivityManager = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            ?: return

        this.hasNetwork = {
            val network = connectivityManager.activeNetwork
            val capabilities = network?.let { connectivityManager.getNetworkCapabilities(it) }
            capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }
    }

    /** Any answer from the server, even an error, proves that it is awake. */
    fun markAwake(baseUrl: String) {
        synchronized(this.lock) {
            this.lastAnswerByServer[baseUrl] = SystemClock.elapsedRealtime()
        }
    }

    fun isAwake(baseUrl: String): Boolean = synchronized(this.lock) {
        val lastAnswer = this.lastAnswerByServer[baseUrl] ?: return false
        SystemClock.elapsedRealtime() - lastAnswer < AWAKE_WINDOW_MILLIS
    }

    /**
     * Blocks until the server answers or the budget ends. Only one caller wakes the
     * server at a time; the others wait and then reuse the answer.
     */
    @Throws(IOException::class)
    fun ensureAwake(baseUrl: String) {

        if (this.isAwake(baseUrl)) return

        synchronized(this.wakeLockFor(baseUrl)) {

            if (this.isAwake(baseUrl)) return

            this.wake(baseUrl)
        }
    }

    private val wakeLocks = mutableMapOf<String, Any>()

    private fun wakeLockFor(baseUrl: String): Any = synchronized(this.lock) {
        this.wakeLocks.getOrPut(baseUrl) { Any() }
    }

    private fun wake(baseUrl: String) {
        val deadline = SystemClock.elapsedRealtime() + WAKE_BUDGET_MILLIS
        var retryDelay = FIRST_RETRY_DELAY_MILLIS
        var lastFailure: IOException? = null

        while (SystemClock.elapsedRealtime() < deadline) {

            if (!this.hasNetwork()) throw NoNetworkException(lastFailure)

            try {

                if (this.askHealth(baseUrl)) {
                    this.markAwake(baseUrl)
                    return
                }

            } catch (failure: IOException) {
                lastFailure = failure
            }

            val remaining = deadline - SystemClock.elapsedRealtime()

            if (remaining <= 0) break

            Thread.sleep(minOf(retryDelay, remaining))
            retryDelay = (retryDelay * 2).coerceAtMost(MAX_RETRY_DELAY_MILLIS)
        }

        throw ServerUnavailableException(lastFailure)
    }

    /** True when the server itself answered; the proxy answers 502 to 504 while it starts. */
    private fun askHealth(baseUrl: String): Boolean {
        val connection = URL("$baseUrl$HEALTH_PATH").openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
        connection.readTimeout = READ_TIMEOUT_MILLIS

        try {
            return connection.responseCode !in 502..504
        } finally {
            connection.disconnect()
        }
    }
}

/** The server did not wake up in time. The request was not sent. */
class ServerUnavailableException(cause: Throwable?) :
    IOException("The study server did not wake up in time.", cause)

/** The device has no network, so the server was not tried again. The request was not sent. */
class NoNetworkException(cause: Throwable?) :
    IOException("The device has no network connection.", cause)
