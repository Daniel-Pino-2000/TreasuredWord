package com.application.bibleapp.server.db.tables

import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.date

/**
 * A day someone practiced Memorize (#462): the phone's local date when today's verse passed a
 * game (#502). The streak is worked out from these on the phone, so two devices merge by union.
 */
object PracticeDays : Table("practice_days") {
    val userId = reference("user_id", Users.id, onDelete = ReferenceOption.CASCADE)
    val day = date("day")

    override val primaryKey = PrimaryKey(userId, day)
}
