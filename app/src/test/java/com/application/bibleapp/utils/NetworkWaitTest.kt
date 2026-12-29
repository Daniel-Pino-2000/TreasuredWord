package com.application.bibleapp.utils

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a broken request may be asked again: Wi-Fi to mobile data vs. no network at all (#558). */
class NetworkWaitTest {

    private val wifi = DefaultNetwork("wifi", validated = true)
    private val mobile = DefaultNetwork("mobile", validated = true)

    @Test
    fun `network lost, then another network within the wait, is ready as soon as it comes`() = runTest {
        // The emulator's log: Wi-Fi still the default when its socket breaks, lost ~60 ms later,
        // mobile data the app's default ~200 ms after the break.
        val states = MutableStateFlow<DefaultNetwork?>(wifi)
        val ready = async { awaitUsableNetwork(states, previous = "wifi") }
        advanceTimeBy(60); states.value = null
        advanceTimeBy(140); states.value = mobile
        runCurrent()

        assertTrue(ready.await())
        assertEquals(200L, currentTime)
    }

    @Test
    fun `no network at all is offline after the wait`() = runTest {
        val states = MutableStateFlow<DefaultNetwork?>(null)

        assertFalse(awaitUsableNetwork(states, previous = "wifi"))
        assertEquals(NETWORK_WAIT_MILLIS, currentTime)
    }

    @Test
    fun `the dying Wi-Fi isn't trusted while it still looks validated`() = runTest {
        val states = MutableStateFlow<DefaultNetwork?>(wifi)
        val ready = async { awaitUsableNetwork(states, previous = "wifi") }
        advanceTimeBy(NETWORK_SETTLE_MILLIS - 100); states.value = null
        advanceTimeBy(NETWORK_WAIT_MILLIS)

        assertFalse(ready.await())
    }

    @Test
    fun `the same network that stays up is trusted after it settles`() = runTest {
        // The connection dropped, but the phone kept its network: ask again on it.
        assertTrue(awaitUsableNetwork(MutableStateFlow(wifi), previous = "wifi"))
        assertEquals(NETWORK_SETTLE_MILLIS, currentTime)
    }

    @Test
    fun `a network that isn't validated yet is waited for`() = runTest {
        val states = MutableStateFlow<DefaultNetwork?>(DefaultNetwork("mobile", validated = false))
        val ready = async { awaitUsableNetwork(states, previous = "wifi") }
        advanceTimeBy(800); states.value = mobile
        runCurrent()

        assertTrue(ready.await())
        assertEquals(800L, currentTime)
    }

    @Test
    fun `a working network Android can't validate is ready after it settles (#586)`() = runTest {
        val states = MutableStateFlow<DefaultNetwork?>(DefaultNetwork("wifi", validated = false))

        assertTrue(awaitUsableNetwork(states, previous = "wifi"))
        assertEquals(NETWORK_SETTLE_MILLIS, currentTime)
    }

    @Test
    fun `internet that isn't validated is unconfirmed, not offline (#586)`() {
        assertEquals(Connection.UNCONFIRMED, Connection.of(hasInternet = true, validated = false))
        assertEquals(Connection.CONFIRMED, Connection.of(hasInternet = true, validated = true))
        assertEquals(Connection.NONE, Connection.of(hasInternet = false, validated = false))
        assertEquals(Connection.NONE, Connection.of(hasInternet = false, validated = true))
    }

    @Test
    fun `a network that comes too late doesn't count`() = runTest {
        val states = MutableStateFlow<DefaultNetwork?>(null)
        val ready = async { awaitUsableNetwork(states, previous = "wifi") }
        advanceTimeBy(NETWORK_WAIT_MILLIS + 1); states.value = mobile

        assertFalse(ready.await())
    }
}
