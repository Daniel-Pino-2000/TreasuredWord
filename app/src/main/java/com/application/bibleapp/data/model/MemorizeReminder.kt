package com.application.bibleapp.data.model

import java.util.TimeZone

/*
 * The Memorize reminder's decision (#464), kept free of Android so it's unit-tested
 * (MemorizeReminderTest): whether tonight's reminder goes out, and what it names.
 */

/** What the reminder says: today's passage (#502) and the streak to keep (#462), 0 for none. */
data class MemorizeReminder(val verse: MemoryVerse, val streakDays: Int)

/**
 * Tonight's reminder, or null when it would only be noise:
 * - an empty list (no [pick]), or today's passage gone from it;
 * - today's passage already done ([DailyMemoryPick.done]), or any practice counted today
 *   ([practiceToday] in [practiceDays]);
 * - today's passage isn't due. It's picked from the due ones first, so it's only not due when
 *   nothing (except perhaps yesterday's passage) is.
 * [pick] is today's, from [pickDailyMemoryVerse]; [today] is its day key.
 */
fun memorizeReminderFor(
    verses: List<MemoryVerse>,
    pick: DailyMemoryPick?,
    today: String,
    practiceDays: PracticeDays,
    practiceToday: String,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): MemorizeReminder? {
    if (pick == null || pick.day != today) return null
    if (pick.done || practiceToday in practiceDays.all) return null
    val verse = verses.firstOrNull { it.localId == pick.localId } ?: return null
    if (!isDueToday(verse, nowMillis, timeZone)) return null
    return MemorizeReminder(verse, practiceDays.streak(practiceToday))
}
