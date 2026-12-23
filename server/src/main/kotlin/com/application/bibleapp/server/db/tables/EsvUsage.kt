package com.application.bibleapp.server.db.tables

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.timestamp

/**
 * How many ESV API queries the server made in each UTC [minute] (#377), mirroring
 * V14__esv_usage.sql: counts only, never which chapter, which search or who asked.
 */
object EsvUsage : Table("esv_usage") {
    val minute = timestamp("minute")
    val count = integer("count")

    override val primaryKey = PrimaryKey(minute)
}
