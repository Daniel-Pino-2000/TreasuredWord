package com.application.bibleapp.data.remote

import com.application.bibleapp.utils.ProfilePicture
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.util.Log
import com.application.bibleapp.data.local.TokenStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.RefreshTokensParams
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.pluginOrNull
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.AttributeKey
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import java.util.concurrent.TimeUnit

/**
 * Provides a single shared HttpClient instance for the whole app.
 *
 * Why we use an object:
 *  - 'object' makes this a singleton (only one instance exists)
 *  - prevents memory leaks
 *  - prevents creating multiple clients unnecessarily
 *
 * Why this matters:
 *  - HttpClient is expensive to create
 *  - Reusing one instance improves performance and battery usage
 */
object HttpClientProvider {

    /** The deployed TreasuredWord server on Render; [BASE_URL] and [HEALTH_URL] live under it. */
    private const val SERVER_ROOT = "https://treasuredword.onrender.com"

    /**
     * The backend server's API root — see server/docs/api_contract.md for what lives under it.
     * Points at the deployed TreasuredWord backend on Render (server/DEPLOY.md, Phase 5), reachable
     * from an emulator, a real device, or anywhere else — HTTPS, no network_security_config
     * cleartext exception needed. The local-dev alternative
     * (http://10.0.2.2:8080, the emulator's alias for the host machine's own
     * ./gradlew :server:run) still works for offline backend iteration; point [SERVER_ROOT] there
     * temporarily if debugging against a local server, but don't commit that swap.
     */
    const val BASE_URL = "$SERVER_ROOT/api/v1"

    /** The server's unauthenticated health check, outside [BASE_URL]. Requested only to wake a
     *  sleeping server ahead of a sign-in (#87, see [ServerWakeUp]). */
    const val HEALTH_URL = "$SERVER_ROOT/health"

    /**
     * Requests to our own backend wait this long instead of the shared 15 s: Render's free tier
     * spins the server down when idle, and the first request after that takes ~30–50 s while it
     * starts — exactly the "just reinstalled and signed in" moment, whose sign-in and restoring
     * sync used to time out (#80).
     */
    private const val BACKEND_TIMEOUT_MILLIS = 90_000L

    /** How long an unused connection is kept for the next request (#576): long enough for a
     *  screen's requests to share one, short enough that mobile data hasn't dropped it yet. */
    private const val IDLE_CONNECTION_SECONDS = 60L

    /** Applies [BACKEND_TIMEOUT_MILLIS] to every request to [BASE_URL]'s host — sign-in, token
     *  refresh and sync alike — leaving the third-party Bible APIs on the shorter default. */
    private val BackendTimeouts = createClientPlugin("BackendTimeouts") {
        val backendHost = Url(BASE_URL).host
        onRequest { request, _ ->
            if (request.url.host == backendHost) {
                // A request's own setting wins, like the Bible Helper stream's shorter "no data"
                // timeout (#495).
                val own = request.getCapabilityOrNull(HttpTimeout)
                request.timeout {
                    requestTimeoutMillis = own?.requestTimeoutMillis ?: BACKEND_TIMEOUT_MILLIS
                    socketTimeoutMillis = own?.socketTimeoutMillis ?: BACKEND_TIMEOUT_MILLIS
                    // Render's edge accepts the connection straight away and holds the request
                    // while the server starts, so connecting itself needs no extra time.
                    connectTimeoutMillis = own?.connectTimeoutMillis ?: 30_000
                }
            }
        }
        // Any answer from our server means it's awake: the Bible Helper skips waking it (#280).
        onResponse { response ->
            if (response.call.request.url.host == backendHost) BackendContact.heard()
        }
    }

    private lateinit var tokenStore: TokenStore
    private lateinit var appContext: Context

    /**
     * Must be called once, before [client] is first accessed anywhere in the app.
     * [com.application.bibleapp.BibleApplication.onCreate] does this as the very first thing
     * it runs, the same way it already wires up the daily-verse jobs.
     */
    fun init(context: Context) {
        appContext = context.applicationContext
        tokenStore = TokenStore(appContext)
        dropConnectionsOnNetworkChange(appContext)
    }

    /**
     * The client's OkHttp connections, kept to drop them: a connection opened on Wi-Fi can be
     * reused after the phone moved to mobile data, and then hangs until its timeout (#495).
     * An unused one is closed after [IDLE_CONNECTION_SECONDS], not OkHttp's 5 minutes: mobile
     * networks forget quiet connections without telling the phone, and a question sent on one
     * waited 30 s for nothing before it was asked again (#576).
     */
    private val connectionPool = ConnectionPool(5, IDLE_CONNECTION_SECONDS, TimeUnit.SECONDS)

    /**
     * Closes every pooled connection, so the next request opens a fresh one (#495). Closing a TLS
     * socket writes to the network: never call this on the main thread (#576).
     */
    fun dropPooledConnections() {
        connectionPool.evictAll()
    }

    /**
     * Drops the pooled connections whenever the phone's default network changes (Wi-Fi to mobile
     * data or back), since those were opened on the old one (#495). The first callback is the
     * network the phone is on now, so it's only remembered.
     */
    private fun dropConnectionsOnNetworkChange(context: Context) {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return
        try {
            connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                private var current: Network? = null

                override fun onAvailable(network: Network) {
                    val previous = current
                    current = network
                    if (previous != null && previous != network) dropPooledConnections()
                }
            })
        } catch (e: RuntimeException) {
            // Some phones limit how many callbacks an app may register; this is only a speed-up.
            Log.w("HttpClientProvider", "Couldn't watch network changes: ${e.message}")
        }
    }

    /**
     * Shared JSON config — reused both for Ktor's automatic content negotiation
     * and for manual `json.decodeFromString(...)` calls (e.g. HelloAoBibleDataSource
     * decoding a manually-buffered response body) so behavior stays consistent.
     */
    val json = Json {
        // If API returns extra fields your models don't have, your app will NOT crash
        ignoreUnknownKeys = true

        // Allows slightly non-strict JSON (e.g., missing quotes)
        isLenient = true
    }

    /**
     * Lazily-initialized Ktor HTTP client.
     *
     * 'by lazy' means:
     *  - client is created ONLY when first accessed
     *  - not created at app startup
     *  - thread-safe
     */
    private val lazyClient = lazy {

        // OkHttp, not CIO - see the dependency comment in app/build.gradle.kts for why:
        // CIO's TLS handshake breaks HTTPS to any host once the app's network security
        // config has a <domain-config> block, which ours does (see src/debug's
        // network_security_config.xml).
        HttpClient(OkHttp) {
            engine {
                config { connectionPool(connectionPool) }
            }

            // Install automatic content negotiation
            install(ContentNegotiation) {
                // Tell Ktor to use kotlinx.serialization for JSON
                json(json)
            }

            // Prevents a hung/slow request from blocking a bulk download indefinitely.
            // Large single-request downloads (e.g. a translation's complete.json) override
            // requestTimeoutMillis per-call since a multi-MB body can legitimately take
            // longer than this default on a slow connection.
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
            }
            install(BackendTimeouts)

            // Automatically attaches "Authorization: Bearer <accessToken>" to every request
            // to the backend, and on a 401, transparently calls /auth/refresh and retries
            // once with the new token — callers (AuthRepository, HighlightRepository, etc.)
            // never have to think about the access token's 15-minute expiry themselves.
            install(Auth) {
                backendBearer(
                    backendHost = Url(BASE_URL).host,
                    storedTokens = {
                        val access = tokenStore.accessToken
                        val refresh = tokenStore.refreshToken
                        if (access != null && refresh != null) BearerTokens(access, refresh) else null
                    },
                    refresh = {
                        val currentRefreshToken = tokenStore.refreshToken ?: return@backendBearer null

                        // Uses this callback's own `client` (not HttpClientProvider.client)
                        // and marks the request as a refresh so the Auth plugin doesn't try
                        // to intercept/retry it too — Ktor's own documented pattern for
                        // avoiding infinite recursion here.
                        val response = client.post("$BASE_URL/auth/refresh") {
                            markAsRefreshTokenRequest()
                            contentType(ContentType.Application.Json)
                            setBody(RefreshRequestDto(refreshToken = currentRefreshToken))
                        }

                        if (!response.status.isSuccess()) {
                            // The refresh token itself is invalid, expired, or was already
                            // rotated away by an earlier refresh — there's no way to recover
                            // silently. Clear the session so the app treats the user as
                            // logged out instead of retrying a refresh that will never work.
                            tokenStore.clear()
                            // Signed out, so the Google picture leaves the phone too (#335).
                            ProfilePicture.forget(appContext)
                            return@backendBearer null
                        }

                        val refreshed = response.body<AuthResponseDto>()
                        tokenStore.updateTokens(refreshed.accessToken, refreshed.refreshToken)
                        BearerTokens(refreshed.accessToken, refreshed.refreshToken)
                    }
                )
            }
        }
    }

    val client: HttpClient by lazyClient

    /**
     * Makes the next backend request read the session from [TokenStore] again. Ktor's bearer
     * provider keeps the tokens it loaded and only reloads them after a refresh, so without this a
     * sign-in to a different account kept sending the previous account's token (#86).
     * [com.application.bibleapp.data.repository.AuthRepository] calls it whenever the session
     * changes. A no-op before the client exists — it loads fresh tokens when it's created.
     */
    fun forgetCachedTokens() {
        if (lazyClient.isInitialized()) client.forgetCachedBearerTokens()
    }
}

/**
 * Our backend's bearer auth: [storedTokens] supplies the session (read again only after
 * [forgetCachedBearerTokens] or a refresh — Ktor caches what it returns), [refresh] runs on a 401.
 * Only requests to [backendHost] carry the token: by default the Auth plugin attaches it to EVERY
 * request through the shared client, including the third-party Bible/verse APIs
 * (bible.helloao.org, OurManna), which would leak the user's access token to unrelated services.
 * Requests marked [anonymousBackendRequest] don't carry it either.
 * Kept outside [HttpClientProvider] so a test can build a client with it (#86).
 */
internal fun Auth.backendBearer(
    backendHost: String,
    storedTokens: () -> BearerTokens?,
    refresh: suspend RefreshTokensParams.() -> BearerTokens?
) {
    bearer {
        sendWithoutRequest { request ->
            request.url.host == backendHost && !request.attributes.contains(AnonymousBackendRequest)
        }
        loadTokens { storedTokens() }
        refreshTokens { refresh() }
    }
}

private val AnonymousBackendRequest = AttributeKey<Unit>("AnonymousBackendRequest")

/**
 * Sends this request to our backend without the signed-in account's token, for endpoints that
 * need no account, so what they receive isn't linked to who sent it: search by meaning (#287).
 * Such an endpoint never answers 401, so the Auth plugin never adds the token on a retry either.
 */
fun HttpRequestBuilder.anonymousBackendRequest() {
    attributes.put(AnonymousBackendRequest, Unit)
}

/** Drops the bearer tokens Ktor cached, so the next request loads the current ones (#86). */
internal fun HttpClient.forgetCachedBearerTokens() {
    pluginOrNull(Auth)?.providers?.filterIsInstance<BearerAuthProvider>()?.forEach { it.clearToken() }
}
