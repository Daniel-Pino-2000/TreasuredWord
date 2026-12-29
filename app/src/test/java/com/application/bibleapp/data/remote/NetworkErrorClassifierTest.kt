package com.application.bibleapp.data.remote

import com.application.bibleapp.data.local.NoInternetException
import com.application.bibleapp.utils.Connection
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import javax.net.ssl.SSLHandshakeException

class NetworkErrorClassifierTest {

    @Test
    fun `IOException family is retriable`() {
        assertTrue(isRetriableNetworkError(UnknownHostException()))
        assertTrue(isRetriableNetworkError(SocketTimeoutException()))
        assertTrue(isRetriableNetworkError(ConnectException()))
        assertTrue(isRetriableNetworkError(IOException("connection reset")))
    }

    @Test
    fun `DNS resolution failure is retriable even though it does not extend IOException`() {
        // This is the exact exception from the field report: UnresolvedAddressException
        // extends IllegalArgumentException, not IOException — it needs its own branch.
        assertTrue(isRetriableNetworkError(UnresolvedAddressException()))
    }

    @Test
    fun `validation and parsing errors are not retried`() {
        assertFalse(isRetriableNetworkError(IllegalArgumentException("bad book slug")))
        assertFalse(isRetriableNetworkError(SerializationException("malformed json")))
    }

    @Test
    fun `waiting too long for the server's answer is a server timeout`() {
        assertTrue(isServerResponseTimeout(HttpRequestTimeoutException("https://example.test/health", 90_000)))
        assertTrue(isServerResponseTimeout(io.ktor.client.network.sockets.SocketTimeoutException("read timed out")))
    }

    @Test
    fun `no connection is not a server timeout`() {
        // Render accepts connections straight away even while asleep, so these mean the phone
        // couldn't reach it at all: "check your connection" is the right message (#87).
        assertFalse(isServerResponseTimeout(ConnectTimeoutException("connect timed out")))
        assertFalse(isServerResponseTimeout(UnknownHostException()))
        assertFalse(isServerResponseTimeout(ConnectException()))
    }

    @Test
    fun `on a network Android can't confirm, only a connection error means offline (#586)`() {
        listOf(
            UnknownHostException(), UnresolvedAddressException(), ConnectException(),
            ConnectTimeoutException("connect timed out"), SSLHandshakeException("sign-in page"),
            IOException("wrapped", UnknownHostException())
        ).forEach { assertTrue("$it", meansOffline(it, Connection.UNCONFIRMED)) }
        // A server that answered, or is only slow, means there's a connection.
        listOf(
            IOException("Server returned 500"), SerializationException("malformed json"),
            HttpRequestTimeoutException("https://example.test/", 15_000)
        ).forEach { assertFalse("$it", meansOffline(it, Connection.UNCONFIRMED)) }
    }

    @Test
    fun `no network is always offline and a confirmed one never is (#586)`() {
        assertTrue(meansOffline(IOException("Software caused connection abort"), Connection.NONE))
        assertFalse(meansOffline(UnknownHostException(), Connection.CONFIRMED))
    }

    @Test
    fun `an offline failure becomes NoInternetException and keeps its cause (#586)`() {
        val dns = UnknownHostException()
        val offline = offlineOr(dns, Connection.UNCONFIRMED)
        assertTrue(offline is NoInternetException)
        assertSame(dns, offline.cause)
        assertSame(dns, offlineOr(dns, Connection.CONFIRMED))
        val cancelled = CancellationException("closed")
        assertSame(cancelled, offlineOr(cancelled, Connection.NONE))
    }
}
