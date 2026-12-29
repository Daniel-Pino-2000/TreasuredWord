package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentCacheTest {

    @Test
    fun `the entry used longest ago is dropped`() {
        val cache = RecentCache<String, Int>(2)
        cache["a"] = 1
        cache["b"] = 2
        assertEquals(1, cache["a"])
        cache["c"] = 3
        assertEquals(null, cache["b"])
        assertEquals(1, cache["a"])
        assertEquals(3, cache["c"])
    }
}
