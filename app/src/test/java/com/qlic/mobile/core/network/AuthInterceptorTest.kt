package com.qlic.mobile.core.network

import com.qlic.mobile.feature.auth.domain.AuthSession
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {
    private lateinit var server: HttpServer
    private val authorization = AtomicReference<String?>()
    private val language = AtomicReference<String?>()
    private val statusCode = AtomicInteger(200)
    private val beforeResponse = AtomicReference<(() -> Unit)?>(null)

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                authorization.set(exchange.requestHeaders.getFirst("Authorization"))
                language.set(exchange.requestHeaders.getFirst("Accept-Language"))
                beforeResponse.get()?.invoke()
                exchange.sendResponseHeaders(statusCode.get(), -1)
                exchange.close()
            }
            start()
        }
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `protected request includes session authorization and selected language`() {
        val snapshot = SessionSnapshot().apply {
            updateSession(AuthSession("jwt-token", "account-id", tokenType = "Bearer"))
            updateLanguageTag("es-419")
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(snapshot) {})
            .build()

        client.newCall(Request.Builder().url(serverUrl()).build()).execute().close()

        assertEquals("Bearer jwt-token", authorization.get())
        assertEquals("es-419", language.get())
    }

    @Test
    fun `request without session omits authorization`() {
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(SessionSnapshot()) {})
            .build()

        client.newCall(Request.Builder().url(serverUrl()).build()).execute().close()

        assertNull(authorization.get())
        assertEquals("en", language.get())
    }

    @Test
    fun `unauthorized response emits session expired signal`() {
        statusCode.set(401)
        val signals = AtomicInteger(0)
        val snapshot = SessionSnapshot().apply {
            updateSession(AuthSession("jwt-token", "account-id"))
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(snapshot) { signals.incrementAndGet() })
            .build()

        client.newCall(Request.Builder().url(serverUrl()).build()).execute().close()

        assertEquals(1, signals.get())
    }

    @Test
    fun `a delayed unauthorized response from the previous session is ignored`() {
        statusCode.set(401)
        val snapshot = SessionSnapshot().apply {
            updateSession(AuthSession("old-token", "account-id"))
        }
        beforeResponse.set { snapshot.updateSession(AuthSession("new-token", "account-id")) }
        val signals = AtomicInteger(0)
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(snapshot) { signals.incrementAndGet() })
            .build()

        client.newCall(Request.Builder().url(serverUrl()).build()).execute().close()

        assertEquals("Bearer old-token", authorization.get())
        assertEquals("new-token", snapshot.currentSession()?.accessToken)
        assertEquals(0, signals.get())
    }

    @Test
    fun `a queued request from a previous session does not use the new token`() {
        val previous = AuthSession("old-token", "old-account")
        val snapshot = SessionSnapshot().apply {
            updateSession(AuthSession("new-token", "new-account"))
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(snapshot, expectedSessionId = previous.sessionId) {})
            .build()

        assertThrows(IOException::class.java) {
            client.newCall(Request.Builder().url(serverUrl()).build()).execute().close()
        }
        assertNull(authorization.get())
    }

    private fun serverUrl(): String = "http://127.0.0.1:${server.address.port}/"
}
