package com.application.bibleapp.viewmodel

import com.application.bibleapp.R
import com.application.bibleapp.data.local.NoContentException
import com.application.bibleapp.data.local.NoInternetException
import com.application.bibleapp.utils.UiText
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.takeFrom
import org.junit.Assert.assertEquals
import org.junit.Test

/** (#489) A failed download shows a translated message, never the exception's own text. */
class DownloadErrorsTest {

    private fun idOf(error: Throwable): Int = (downloadErrorText(error) as UiText.Res).id

    @Test
    fun `a request timeout shows the timeout message`() {
        val e = HttpRequestTimeoutException(HttpRequestBuilder().apply { url.takeFrom("https://example.test/x") })
        assertEquals(R.string.download_error_timeout, idOf(e))
    }

    @Test
    fun `connect and socket timeouts show the timeout message`() {
        assertEquals(R.string.download_error_timeout, idOf(ConnectTimeoutException("slow", null)))
        assertEquals(R.string.download_error_timeout, idOf(java.net.SocketTimeoutException("Read timed out")))
    }

    @Test
    fun `a wrapped timeout is still recognised`() {
        assertEquals(R.string.download_error_timeout, idOf(RuntimeException("boom", java.net.SocketTimeoutException())))
    }

    @Test
    fun `known failures keep their own messages`() {
        assertEquals(R.string.download_error_offline, idOf(NoInternetException()))
        assertEquals(R.string.download_error_no_content, idOf(NoContentException()))
    }

    @Test
    fun `anything else is generic and never the exception text`() {
        val text = downloadErrorText(IllegalStateException("https://api.example.test/secret"))
        assertEquals(R.string.download_error_unknown, (text as UiText.Res).id)
    }
}
