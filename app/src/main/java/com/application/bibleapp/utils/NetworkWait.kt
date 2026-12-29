package com.application.bibleapp.utils

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The phone's default network as Android reports it: [id] tells networks apart (an
 * `android.net.Network` on the phone), and [validated] says Android checked that it
 * reaches the internet. One that isn't validated may work all the same (#586).
 */
data class DefaultNetwork(val id: Any, val validated: Boolean)

/**
 * Lets a request that broke tell a phone that's really offline from one that's moving from Wi-Fi
 * to mobile data (#558). In that switch Android has no default network for a moment, and DNS
 * fails until mobile data takes over, so neither "is it online right now" nor an instant retry
 * gives the right answer.
 */
interface NetworkWatch {
    /** The default network now, or null when there's none. */
    fun current(): Any?

    /** Waits until a network is ready to retry on: true if one is, false if none came in time. */
    suspend fun awaitUsable(previous: Any?): Boolean
}

/**
 * True as soon as [states] (the default network, null when there's none) shows a network to retry
 * on, false if none does within [timeoutMillis] (#558).
 *
 * A validated network other than [previous], the one the broken request went out on, is ready at
 * once. The same network is trusted only after it has stayed the default for [settleMillis]:
 * right after the Wi-Fi socket breaks, Android can still report the dying Wi-Fi as validated for
 * a fraction of a second, before it's lost and mobile data takes over. A network that isn't
 * validated gets the same wait: Android may still be checking it, or may never be able to (#586).
 */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun awaitUsableNetwork(
    states: Flow<DefaultNetwork?>,
    previous: Any?,
    settleMillis: Long = NETWORK_SETTLE_MILLIS,
    timeoutMillis: Long = NETWORK_WAIT_MILLIS
): Boolean = withTimeoutOrNull(timeoutMillis) {
    states.transformLatest { network ->
        if (network != null) {
            // A newer state cancels this wait, so a network that's lost meanwhile never counts.
            if (network.id == previous || !network.validated) delay(settleMillis)
            emit(Unit)
        }
    }.first()
    true
} ?: false

/** How long a broken request waits for a network before it's "offline" (#558). */
const val NETWORK_WAIT_MILLIS = 5_000L

/** How long the network a request broke on must stay up before it's trusted again (#558). */
const val NETWORK_SETTLE_MILLIS = 1_500L
