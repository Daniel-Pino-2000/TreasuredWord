package com.application.bibleapp.utils

/** The [maxSize] entries used last; an older one is dropped for each new one. For one thread, like the view models'. */
class RecentCache<K : Any, V : Any>(private val maxSize: Int) {

    // accessOrder: reading an entry makes it the newest.
    private val entries = LinkedHashMap<K, V>(16, 0.75f, true)

    operator fun get(key: K): V? = entries[key]

    operator fun set(key: K, value: V) {
        entries[key] = value
        if (entries.size > maxSize) entries.remove(entries.keys.first())
    }

    fun clear() = entries.clear()
}
