package com.application.bibleapp.data.local

import android.database.SQLException
import android.database.sqlite.SQLiteDatabase

/**
 * Runs [block] in a transaction: all of its writes are kept, or none if it throws.
 *
 * When a write fills the disk, SQLite rolls the transaction back itself. [SQLiteDatabase.endTransaction]
 * then fails too ("cannot rollback - no transaction is active"), and from a plain `finally` that
 * error replaces the one that says the disk is full (#695). Here [block]'s own error always wins.
 */
internal inline fun <T> SQLiteDatabase.runInTransaction(block: () -> T): T {
    beginTransaction()
    var failure: Throwable? = null
    try {
        val result = block()
        setTransactionSuccessful()
        return result
    } catch (e: Throwable) {
        failure = e
        throw e
    } finally {
        try {
            endTransaction()
        } catch (e: SQLException) {
            // With no earlier failure, this is the commit itself failing.
            failure?.addSuppressed(e) ?: throw e
        }
    }
}
