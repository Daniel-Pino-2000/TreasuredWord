package com.application.bibleapp.data.remote

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException as KtorSocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import com.application.bibleapp.data.local.NoInternetException
import com.application.bibleapp.utils.Connection
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.net.SocketException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import javax.net.ssl.SSLException

/**
 * True for transient, retriable network failures (DNS resolution blips, connect/read
 * timeouts, connection resets) as opposed to permanent conditions (bad request params,
 * malformed response) that retrying won't fix.
 */
fun isRetriableNetworkError(e: Throwable): Boolean = when (e) {
    // Covers UnknownHostException, SocketException, java.net.SocketTimeoutException,
    // "connection reset by peer", etc.
    is IOException -> true
    // DNS resolution failure — notably does NOT extend IOException.
    is UnresolvedAddressException -> true
    is HttpRequestTimeoutException -> true
    is ConnectTimeoutException -> true
    is KtorSocketTimeoutException -> true
    else -> false
}

/**
 * True when the request reached the server but no answer came back in time: usually our
 * server still waking up on Render's free tier (#87), not a problem with the phone's
 * connection. A connect timeout doesn't count, since Render's edge accepts connections
 * straight away even while the server sleeps. Ktor's own socket timeout extends
 * [java.net.SocketTimeoutException] on the JVM, and its connect timeout doesn't.
 */
fun isServerResponseTimeout(e: Throwable): Boolean =
    e is HttpRequestTimeoutException || (e is java.net.SocketTimeoutException && e !is ConnectTimeoutException)

/**
 * True when a connection was open but nothing came through in time: the socket timeout, not the
 * whole request's. On the Bible Helper's stream, which the server pings, that means the
 * connection died quietly (#495).
 */
fun isSilentConnection(e: Throwable): Boolean =
    generateSequence(e) { it.cause }.take(4).any {
        it is java.net.SocketTimeoutException && it !is ConnectTimeoutException
    }

/**
 * True when the request couldn't connect: no DNS answer, refused, unreachable or dropped, or no
 * secure connection (a Wi-Fi sign-in page in the way). Narrower than [isRetriableNetworkError],
 * whose IOExceptions include our own "the server returned 500": a server that answered means the
 * phone isn't offline (#586).
 */
fun isConnectionError(e: Throwable): Boolean =
    generateSequence(e) { it.cause }.take(8).any {
        it is UnknownHostException || it is UnresolvedAddressException || it is SocketException ||
            it is ConnectTimeoutException || it is SSLException
    }

/**
 * Whether [e], a request that failed on [connection], means the phone is offline (#586). With no
 * network left it always does, and on a confirmed one it never does. On one Android couldn't
 * confirm, only a [connection error][isConnectionError] does.
 */
fun meansOffline(e: Throwable, connection: Connection): Boolean = when (connection) {
    Connection.NONE -> true
    Connection.UNCONFIRMED -> isConnectionError(e)
    Connection.CONFIRMED -> false
}

/** [e], or [NoInternetException] in its place when it [means the phone is offline][meansOffline]. */
fun offlineOr(e: Exception, connection: Connection): Exception = when {
    e is CancellationException || e is NoInternetException -> e
    meansOffline(e, connection) -> NoInternetException().apply { initCause(e) }
    else -> e
}
