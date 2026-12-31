package com.example.myapplication.core.data.remote

import com.example.myapplication.BuildConfig
import com.example.myapplication.core.data.AppLanguageStore
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

internal class StudyHttpClient(
    private val baseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/'),
    // Only the hosted API sleeps when idle; local and test servers answer at once.
    private val wakesServer: Boolean = baseUrl.startsWith("https://")
) {
    /** Wakes the hosted API ahead of the user's first request. */
    fun wakeServer() {
        if (this.wakesServer) ServerWakeUp.ensureAwake(this.baseUrl)
    }

    fun request(
        method: String,
        path: String,
        payload: JSONObject?,
        accessToken: String?,
        expectedStatus: Int? = null,
        readTimeoutMillis: Int = READ_TIMEOUT_MILLIS
    ): String {

        if (!BuildConfig.DEBUG && !this.baseUrl.startsWith("https://")) {
            throw IOException("The production API URL must use HTTPS.")
        }

        if (this.wakesServer) ServerWakeUp.ensureAwake(this.baseUrl)

        val connection = URL("${this.baseUrl}$path").openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
        connection.readTimeout = readTimeoutMillis
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Accept-Language", AppLanguageStore.requestLanguageTag())

        if (expectedStatus != null) connection.instanceFollowRedirects = false

        if (accessToken != null) {
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
        }

        try {

            // Writing a body would turn GET into POST in HttpURLConnection.
            if (payload != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                }
            }

            val status = connection.responseCode
            ServerWakeUp.markAwake(this.baseUrl)

            if (status == expectedStatus && status == HttpURLConnection.HTTP_NO_CONTENT) return ""

            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (status !in 200..299 || (expectedStatus != null && status != expectedStatus)) {
                throw StudyApiException(status, body, connection.getHeaderField("Retry-After"))
            }

            return body
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MILLIS = 10_000
        const val READ_TIMEOUT_MILLIS = 120_000
    }
}

class StudyApiException(
    val statusCode: Int,
    val responseBody: String,
    val retryAfter: String? = null
) : IOException("Study API returned HTTP $statusCode.")
