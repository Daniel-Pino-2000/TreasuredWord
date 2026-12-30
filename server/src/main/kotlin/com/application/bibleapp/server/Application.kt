package com.application.bibleapp.server

import com.application.bibleapp.server.ai.AiProvider
import com.application.bibleapp.server.ai.OpenAiCompatibleProvider
import com.application.bibleapp.server.ai.TopicGuideMatcher
import com.application.bibleapp.server.ai.TopicRouter
import com.application.bibleapp.server.db.startRetentionCleanup
import com.application.bibleapp.server.email.EmailSender
import com.application.bibleapp.server.email.GmailEmailSender
import com.application.bibleapp.server.esv.EsvApiClient
import com.application.bibleapp.server.esv.EsvQuota
import com.application.bibleapp.server.esv.EsvSource
import com.application.bibleapp.server.plugins.configureDatabases
import com.application.bibleapp.server.plugins.configureMonitoring
import com.application.bibleapp.server.plugins.configureRateLimiting
import com.application.bibleapp.server.plugins.configureRouting
import com.application.bibleapp.server.plugins.configureSecurity
import com.application.bibleapp.server.plugins.configureSerialization
import com.application.bibleapp.server.search.EmbeddingProvider
import com.application.bibleapp.server.search.KeyPassages
import com.application.bibleapp.server.search.TopicTiles
import com.application.bibleapp.server.search.VerseSearch
import com.application.bibleapp.server.search.WorkersAiEmbeddingProvider
import io.ktor.server.application.Application
import io.ktor.server.application.log
import io.ktor.server.netty.EngineMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Clock

fun main(args: Array<String>) {
    EngineMain.main(args)
}

/** The module application.conf starts: the real server, sending email through Gmail when the
 *  GMAIL_* settings and EMAIL_FROM are set (#154), and asking Cloudflare Workers AI when the AI_*
 *  settings are (#124), for answers and for search by meaning's query vectors (#287). With
 *  AI_TOPIC_GUIDES on (off by default, #319), the Bible Helper also sends the topic guides a
 *  question matches; the guides and their vectors are read now, so a bad build fails to start.
 *  Search shows the matching guide's key passages either way (#320): they don't change what the
 *  Bible Helper answers, only which verses a search lists first. */
fun Application.module() {
    val topicGuides = environment.config.propertyOrNull("ai.topicGuides")?.getString()?.toBoolean() == true
    val router = try {
        TopicRouter.fromResources(VerseSearch.MODEL)
    } catch (e: Exception) {
        // With the guides on, a bad build must not start (#319); search alone only loses its key
        // passages, never sign-in or sync.
        if (topicGuides) throw e
        log.warn("Key passages off: {}", e.message)
        null
    }
    val aiProvider = OpenAiCompatibleProvider.fromConfig(environment.config)
    val embeddingProvider = WorkersAiEmbeddingProvider.fromConfig(environment.config, VerseSearch.MODEL)
    val guides = serverModule(
        emailSender = GmailEmailSender.fromConfig(environment.config),
        aiProvider = aiProvider,
        embeddingProvider = embeddingProvider,
        topicRouter = router?.takeIf { topicGuides },
        keyPassagesRouter = router,
        esv = EsvApiClient.fromConfig(environment.config)
    )
    // Warms both Cloudflare clients in the background, so the start isn't delayed (#347).
    launch(Dispatchers.IO) { aiProvider?.warmUp() }
    launch(Dispatchers.IO) { warmUpEmbeddings(guides) { embeddingProvider?.warmUp() } }
}

/**
 * The embedding client's warm-up at startup. With the topic guides on, one tiny embedding through
 * [guides] (#341), which opens the connection and reaches bge-m3 too; off, the free model list
 * ([warmUpClient], #347) is enough for search by meaning. Only one of the two runs.
 */
internal suspend fun warmUpEmbeddings(guides: TopicGuideMatcher?, warmUpClient: suspend () -> Unit) {
    if (guides != null) guides.warmUp() else warmUpClient()
}

/**
 * Everything [module] sets up, with the email sender passed in (#154): tests start the server
 * through this with a fake that records emails instead of sending them. Null means the server
 * can't send email, and the endpoints that would answer EMAIL_UNAVAILABLE. Likewise a null
 * [aiProvider] makes the Bible Helper answer AI_UNAVAILABLE (#124), and a null [embeddingProvider]
 * makes search by meaning answer SEARCH_UNAVAILABLE (#287). Tests pass a [clock] to move the daily
 * limits to the next day. A [topicRouter] turns the Bible Helper's topic guides on (#319); they
 * need [embeddingProvider] too, and without either every question gets v5's instructions.
 * [keyPassagesRouter] gives search its key passages (#320); null leaves them out. Returns the
 * topic guide matcher, or null when the guides are off, for [module]'s warm-up (#341). [esv] is
 * Crossway's ESV API when ESV_API_KEY is set (#377); null makes the ESV routes answer
 * ESV_UNAVAILABLE. Tests pass a fake, and an [esvQuota] that counts in memory.
 */
fun Application.serverModule(
    emailSender: EmailSender?,
    aiProvider: AiProvider? = null,
    clock: Clock = Clock.systemUTC(),
    embeddingProvider: EmbeddingProvider? = null,
    topicRouter: TopicRouter? = null,
    keyPassagesRouter: TopicRouter? = null,
    esv: EsvSource? = null,
    esvQuota: EsvQuota = EsvQuota(clock = clock)
): TopicGuideMatcher? {
    configureMonitoring()
    configureSerialization()
    configureSecurity()
    configureRateLimiting(clock)
    configureDatabases()
    startRetentionCleanup(clock)
    // Without the tiles' file the app's topic tiles are ordinary searches (#647); never a reason not to start.
    val tiles = runCatching { TopicTiles.fromResources(VerseSearch.MODEL) }
        .onFailure { log.warn("Topic tiles off: {}", it.message) }.getOrNull()
    val keyPassages = keyPassagesRouter?.let { KeyPassages(it, tiles) }
    val search = embeddingProvider?.let { VerseSearch(it, clock = clock, keyPassages = keyPassages) }
    // Matching a question spends one embedding from search's daily cap (#319).
    val guides = topicRouter?.let { router -> search?.let { TopicGuideMatcher(router, it::embedQuery) } }
    configureRouting(emailSender, aiProvider, search, clock, guides, esv, esvQuota)
    return guides
}
