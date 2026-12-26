package com.application.bibleapp.data.model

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
 *   ([practiceToday] in [practiceDays]).
 * Today's passage is due until then, whatever its review date (#583).
 * [pick] is today's, from [pickDailyMemoryVerse]; [today] is its day key.
 */
fun memorizeReminderFor(
    verses: List<MemoryVerse>,
    pick: DailyMemoryPick?,
    today: String,
    practiceDays: PracticeDays,
    practiceToday: String
): MemorizeReminder? {
    if (pick == null || pick.day != today) return null
    if (pick.done || practiceToday in practiceDays.all) return null
    val verse = verses.firstOrNull { it.localId == pick.localId } ?: return null
    return MemorizeReminder(verse, practiceDays.streak(practiceToday))
}
