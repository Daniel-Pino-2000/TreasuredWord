package com.application.bibleapp.viewmodel

import android.database.sqlite.SQLiteFullException
import com.application.bibleapp.R
import com.application.bibleapp.data.local.NoContentException
import com.application.bibleapp.data.local.NoInternetException
import com.application.bibleapp.data.remote.YouVersionBusyException
import com.application.bibleapp.data.remote.YouVersionNotLicensedException
import com.application.bibleapp.utils.UiText
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException

/** True when [error], or anything it wraps, is a request, connect or socket timeout. */
internal fun isTimeout(error: Throwable): Boolean =
    generateSequence(error) { it.cause }.take(8).any {
        it is HttpRequestTimeoutException || it is ConnectTimeoutException ||
            it is SocketTimeoutException || it is java.net.SocketTimeoutException
    }

/** True when [error], or anything it wraps, means the phone has no space left (#695): SQLite says
 *  so with its own exception, and a file write with an IOException that names the error, ENOSPC. */
internal fun isStorageFull(error: Throwable): Boolean =
    generateSequence(error) { it.cause }.take(8).any {
        it is SQLiteFullException || it.message?.contains("ENOSPC") == true
    }

/** What the version picker shows for a failed download. The failures a reader can act on get
 *  their own message; anything else is a generic one, never the exception's text, which can be
 *  English, technical and name the API host (#489). */
internal fun downloadErrorText(error: Throwable): UiText = when {
    // First: with the connection gone too, offlineOr wraps it, but space is what's missing.
    isStorageFull(error) -> UiText.Res(R.string.download_error_storage)
    error is NoInternetException -> UiText.Res(R.string.download_error_offline)
    error is NoContentException -> UiText.Res(R.string.download_error_no_content)
    error is YouVersionBusyException -> UiText.Res(R.string.youversion_busy)
    error is YouVersionNotLicensedException -> UiText.Res(R.string.youversion_unavailable)
    isTimeout(error) -> UiText.Res(R.string.download_error_timeout)
    else -> UiText.Res(R.string.download_error_unknown)
}
