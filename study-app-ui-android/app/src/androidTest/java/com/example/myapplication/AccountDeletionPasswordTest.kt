package com.example.myapplication

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.feature.account.data.AccountDeletion
import com.example.myapplication.feature.account.data.AccountDeletionError
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.remote.StudyApiClient
import com.example.myapplication.feature.account.domain.model.AccountSession
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.UUID
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A wrong password must not be taken for an expired session, which would sign the person out. */
@RunWith(AndroidJUnit4::class)
class AccountDeletionPasswordTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val sessionStore = AccountSessionStore(this.context)
    private val session = AccountSession(UUID.randomUUID().toString(), "delete@example.invalid", "test-access", "")
    private var prepared = false

    @Before
    fun setUp() {
        assumeTrue("Use a test installation without a signed-in account.", this.sessionStore.load() == null)
        this.prepared = true
        this.sessionStore.save(this.session)
    }

    @After
    fun tearDown() {

        if (this.prepared) this.sessionStore.clear()

    }

    @Test
    fun theCodeIdentifiesAWrongPasswordWhateverTheText() {
        val body = """{"status":401,"detail":"Senha incorreta.","code":"INVALID_CREDENTIALS"}"""
        assertEquals(AccountDeletionError.PASSWORD, this.requestDeletion(body))
        assertEquals(this.session, this.sessionStore.load())
    }

    @Test
    fun theTextOfAServerWithoutTheCodeIsStillRecognized() {
        val body = """{"status":401,"detail":"Email or password is incorrect."}"""
        assertEquals(AccountDeletionError.PASSWORD, this.requestDeletion(body))
        assertEquals(this.session, this.sessionStore.load())
    }

    @Test
    fun anyOtherRefusalMeansTheSessionExpired() {
        assertEquals(AccountDeletionError.SESSION, this.requestDeletion("""{"status":401}"""))
        assertNull(this.sessionStore.pendingDeletion())
    }

    private fun requestDeletion(refusal: String): AccountDeletionError? =
        ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { server ->
            thread(isDaemon = true) { this.serve(server, refusal.toByteArray()) }
            val api = StudyApiClient("http://127.0.0.1:${server.localPort}")
            runBlocking {
                AccountDeletion(this@AccountDeletionPasswordTest.context, api)
                    .request(this@AccountDeletionPasswordTest.session.accountId, "wrong-password")
            }
        }

    private fun serve(server: ServerSocket, refusal: ByteArray) {
        try {

            while (true) {
                this.answer(server, refusal)
            }

        } catch (_: SocketException) {
            // The test closed the server.
        }
    }

    /** Refuses the deletion and answers that no deletion was confirmed. */
    private fun answer(server: ServerSocket, refusal: ByteArray) = server.accept().use { socket ->
        socket.soTimeout = 10_000
        val input = socket.getInputStream()
        val request = StringBuilder()

        while (!request.endsWith("\r\n\r\n")) {
            request.append(input.read().toChar())
        }

        val length = request.lines().single { it.startsWith("Content-Length:", ignoreCase = true) }
            .substringAfter(':').trim().toInt()
        repeat(length) { input.read() }
        val deleting = request.startsWith("DELETE /api/account ")
        val status = if (deleting) "401 Unauthorized" else "404 Not Found"
        val body = if (deleting) refusal else ByteArray(0)
        socket.getOutputStream().write(
            "HTTP/1.1 $status\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray() + body
        )
    }
}
