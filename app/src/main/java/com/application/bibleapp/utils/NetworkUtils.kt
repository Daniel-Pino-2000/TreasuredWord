package com.application.bibleapp.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** What Android knows about the phone's connection (#586). */
enum class Connection {
    /** No network at all: offline, said at once without trying a request. */
    NONE,

    /**
     * A network that should reach the internet, but Android's own check hasn't confirmed it. The
     * check asks Google's servers, so it also fails where only those are blocked (mainland China,
     * some firewalls and proxies) and hasn't finished right after joining a network. Requests are
     * tried; only their failure says whether the phone is offline.
     */
    UNCONFIRMED,

    /** Android's check reached the internet. */
    CONFIRMED;

    companion object {
        /** From a network's `INTERNET` and `VALIDATED` capabilities. */
        fun of(hasInternet: Boolean, validated: Boolean): Connection = when {
            !hasInternet -> NONE
            !validated -> UNCONFIRMED
            else -> CONFIRMED
        }
    }
}

private fun NetworkCapabilities.connection() = Connection.of(
    hasInternet = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
    validated = hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
)

object NetworkUtils {

    /**
     * False only when there's no network to try, so callers can say "offline" at once instead of
     * waiting for a doomed request. A network Android couldn't confirm counts as online (#586).
     */
    fun isOnline(context: Context): Boolean = connection(context) != Connection.NONE

    /** For wording a request that failed: only [Connection.CONFIRMED] rules out "you're offline". */
    fun isConfirmedOnline(context: Context): Boolean = connection(context) == Connection.CONFIRMED

    fun connection(context: Context): Connection {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return Connection.NONE
        val network = connectivityManager.activeNetwork ?: return Connection.NONE
        return connectivityManager.getNetworkCapabilities(network)?.connection() ?: Connection.NONE
    }

    /**
     * Android's Data Saver is on for this app's connection: metered, and background data
     * restricted. Apps are asked to use less data in the foreground too, so Home shows its video
     * tile instead of loading YouTube thumbnails (#365).
     */
    fun isDataSaverOn(context: Context): Boolean {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        return connectivityManager.isActiveNetworkMetered &&
            connectivityManager.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    }
}

/**
 * The phone's default network through [ConnectivityManager]'s callback (#558): a
 * [DefaultNetwork] each time it or its validation changes, null when it's lost. Nothing comes
 * while there's no network at all, which [awaitUsableNetwork] then reads as offline.
 */
fun defaultNetworkStates(context: Context): Flow<DefaultNetwork?> = callbackFlow {
    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    // Like rememberIsOnline: trust each callback, not a re-read of the system (#208).
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) { trySend(null) }
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            val connection = capabilities.connection()
            trySend(
                if (connection == Connection.NONE) null
                else DefaultNetwork(network, validated = connection == Connection.CONFIRMED)
            )
        }
    }
    // Some phones limit how many callbacks an app may register: then only "online now" is known.
    val registered = runCatching { connectivityManager?.registerDefaultNetworkCallback(callback) }.isSuccess
    if (!registered && NetworkUtils.isOnline(context)) {
        trySend(DefaultNetwork(Unit, validated = NetworkUtils.isConfirmedOnline(context)))
    }
    awaitClose { if (registered) runCatching { connectivityManager?.unregisterNetworkCallback(callback) } }
}

/** [NetworkWatch] on the phone's [ConnectivityManager] (#558). */
class AndroidNetworkWatch(context: Context) : NetworkWatch {
    private val appContext = context.applicationContext

    override fun current(): Any? =
        (appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.activeNetwork

    override suspend fun awaitUsable(previous: Any?): Boolean =
        awaitUsableNetwork(defaultNetworkStates(appContext), previous)
}

/**
 * Whether the phone is online, kept up to date while on screen — for screens that change as the
 * connection comes and goes, like the Bible Helper's offline banner (#128).
 */
@Composable
fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    var online by remember { mutableStateOf(NetworkUtils.isOnline(context)) }
    DisposableEffect(context) {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        // Trust what each callback says rather than re-reading the system: in onLost,
        // activeNetwork can still return the network just lost, and with no network left no later
        // callback would correct it (#208). onAvailable is followed by onCapabilitiesChanged,
        // which says whether the new network offers internet; confirmed or not (#586).
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) { online = false }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                online = capabilities.connection() != Connection.NONE
            }
        }
        val registered = runCatching { connectivityManager?.registerDefaultNetworkCallback(callback) }.isSuccess
        online = NetworkUtils.isOnline(context)
        onDispose { if (registered) runCatching { connectivityManager?.unregisterNetworkCallback(callback) } }
    }
    return online
}
