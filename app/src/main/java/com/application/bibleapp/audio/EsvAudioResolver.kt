package com.application.bibleapp.audio

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import com.application.bibleapp.data.model.ChapterAudio
import com.application.bibleapp.data.remote.HttpClientProvider
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Where an ESV chapter's recording streams from (#422). [ChapterAudio.url] gives an ESV chapter
 * our server's `/esv/audio/{bookId}/{chapter}`; this asks it, on the player's loading thread,
 * for Crossway's MP3 address and hands that to the player instead. The address is kept a few
 * minutes, so a pause, a seek or a dropped connection opens the stream again without another
 * of the key's queries. Only the address is kept, never the audio.
 */
class EsvAudioLinks(
    private val prefix: String = HttpClientProvider.BASE_URL + ChapterAudio.ESV_AUDIO_PATH + "/",
    private val now: () -> Long = System::currentTimeMillis,
    private val lookUp: (String) -> String = ::askServer
) {
    private class Kept(val url: String, val at: Long)

    private val kept = ConcurrentHashMap<String, Kept>()

    /** Whether [uri] is one of our server's ESV recording addresses. */
    fun handles(uri: String): Boolean = uri.startsWith(prefix)

    /** Crossway's address for our server's [uri]: kept, or asked for (blocking). Throws IOException. */
    fun resolve(uri: String): String {
        val time = now()
        kept[uri]?.takeIf { time - it.at < KEEP_MS }?.let { return it.url }
        val url = lookUp(uri)
        if (URI(url).scheme != "https") throw IOException("ESV audio address isn't https")
        kept[uri] = Kept(url, time)
        return url
    }

    companion object {
        /** Like the server's own (EsvAudioLinks.KEEP_FOR there), so the two run out together. */
        const val KEEP_MS = 10 * 60 * 1000L

        /** Long enough for Render's free plan to wake (30–50 s), which a first listen may meet. */
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 60_000

        private val json = Json { ignoreUnknownKeys = true }

        /** `GET` [uri] on our server, without the account's token (as for the ESV's text), and
         *  read `url` from its answer. Anything but 200 (busy, not available) is an IOException,
         *  which the player shows as "Couldn't play the audio". */
        private fun askServer(uri: String): String {
            val connection = URL(uri).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.setRequestProperty("Accept", "application/json")
                val status = connection.responseCode
                if (status != HttpURLConnection.HTTP_OK) throw IOException("ESV audio lookup answered $status")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                return json.parseToJsonElement(body).jsonObject["url"]?.jsonPrimitive?.content
                    ?: throw IOException("ESV audio lookup had no url")
            } catch (e: IllegalArgumentException) {
                throw IOException("ESV audio lookup answer unreadable", e)
            } finally {
                connection.disconnect()
            }
        }
    }
}

/** [EsvAudioLinks] as the player's resolver: every other address passes through unchanged. */
@OptIn(UnstableApi::class)
class EsvAudioResolver(private val links: EsvAudioLinks = EsvAudioLinks()) : ResolvingDataSource.Resolver {
    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val uri = dataSpec.uri.toString()
        return if (links.handles(uri)) dataSpec.withUri(Uri.parse(links.resolve(uri))) else dataSpec
    }
}
