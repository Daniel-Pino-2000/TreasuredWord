package com.application.bibleapp.utils

import java.text.Normalizer
import kotlin.random.Random

/*
 * "Lamp" (#478): hangman with an oil lamp. Hidden words are guessed letter by letter, one word at
 * a time in reading order, with six drops of oil for lives. The rules live here, free of Android,
 * so they're unit-tested (LampGameTest); MemorizePracticeView draws them.
 */

/** Drops of oil a game starts with, and the most it can hold. */
const val LAMP_DROPS = 6

/** Words hidden at the easier of Lamp's two levels: about half. The harder one hides them all. */
const val LAMP_HALF_SHARE = 0.5

/** Words this short ("a", "the", "and") are hidden last: they're common and make a poor puzzle. */
const val LAMP_SHORT_WORD = 3

/**
 * One hidden word: [word] is its index in the passage, [letters] its visible characters, and
 * [keys] the letter key that solves each one, or null for one that shows from the start (an
 * apostrophe, a hyphen, a digit).
 */
data class LampWord(val word: Int, val letters: List<String>, val keys: List<Char?>) {
    /** Whether every letter slot is filled once [tried] letters have been guessed. */
    fun solvedBy(tried: Set<Char>): Boolean = keys.all { it == null || it in tried }

    /** Whether slot [k] shows its letter once [tried] letters have been guessed. */
    fun shows(k: Int, tried: Set<Char>): Boolean = keys[k].let { it == null || it in tried }

    fun has(key: Char): Boolean = key in keys
}

/** Whether the passage's version is Spanish, which gets a Ñ key of its own (#478). */
fun isSpanish(languageCode: String?): Boolean = languageCode?.lowercase() in setOf("spa", "es")

/** The letter keys, in order: A to Z, with Ñ after N in Spanish. Lowercase, as [lampKey] gives them. */
fun lampAlphabet(languageCode: String?): List<Char> {
    val latin = ('a'..'z').toList()
    if (!isSpanish(languageCode)) return latin
    val n = latin.indexOf('n')
    return latin.take(n + 1) + 'ñ' + latin.drop(n + 1)
}

/**
 * The key that solves the visible character [letter], or null if it isn't a letter (it then shows
 * from the start). Accents fold away, so "é" is E and "ü" is U, and "ß" is S; in Spanish "ñ" keeps
 * its own key. A letter outside [alphabet] even after folding (Greek, Cyrillic, Hangul) gives
 * [UNPLAYABLE], and the passage can't be played as Lamp.
 */
fun lampKey(letter: String, alphabet: List<Char>): Char? {
    if (letter.isEmpty() || !Character.isLetter(letter.codePointAt(0))) return null
    val lower = letter.lowercase()
    if (lower == "ñ" && 'ñ' in alphabet) return 'ñ'
    if (lower == "ß") return 's'
    val folded = Normalizer.normalize(lower, Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
    return folded.singleOrNull()?.takeIf { it in alphabet } ?: UNPLAYABLE
}

/** [lampKey]'s answer for a letter no key can solve. */
const val UNPLAYABLE = '\u0000'

private fun lampWord(words: List<PracticeWord>, index: Int, alphabet: List<Char>): LampWord {
    val letters = letterTiles(words[index].core)
    return LampWord(index, letters, letters.map { lampKey(it, alphabet) })
}

/**
 * Whether Lamp can be played on [words] in [languageCode]: a passage written in letters the keys
 * cover. Chinese has no alphabet and a Korean syllable is built from parts, so those versions (and
 * any other script) play Unscramble instead.
 */
fun lampPlayable(words: List<PracticeWord>, languageCode: String?): Boolean {
    val alphabet = lampAlphabet(languageCode)
    val playable = words.indices.filter { words[it].key.isNotEmpty() }
    return playable.isNotEmpty() && playable.all { i ->
        !words[i].isCharacter && lampWord(words, i, alphabet).keys.none { it == UNPLAYABLE }
    }
}

/**
 * The words Lamp hides, in reading order: every word with a letter when [hideAll], otherwise about
 * [LAMP_HALF_SHARE] of them. Longer words go first and words of [LAMP_SHORT_WORD] letters or fewer
 * last, at random within each, so "a", "the" and "and" stay shown unless every word is hidden.
 */
fun pickLampWords(words: List<PracticeWord>, languageCode: String?, hideAll: Boolean, random: Random): List<LampWord> {
    val alphabet = lampAlphabet(languageCode)
    val candidates = words.indices
        .map { lampWord(words, it, alphabet) }
        .filter { w -> w.keys.any { it != null } && w.keys.none { it == UNPLAYABLE } }
    if (candidates.isEmpty()) return emptyList()
    val count = if (hideAll) candidates.size
    else kotlin.math.round(candidates.size * LAMP_HALF_SHARE).toInt().coerceIn(1, candidates.size)
    val (short, long) = candidates.partition { w -> w.keys.count { it != null } <= LAMP_SHORT_WORD }
    return (long.shuffled(random) + short.shuffled(random)).take(count).sortedBy { it.word }
}

/** What one key press did. */
enum class LampGuess { RIGHT, SOLVED, WRONG, ALREADY_TRIED }

/**
 * Where a game of Lamp stands. [current] is the word being guessed (an index into the hidden
 * words), [tried] the keys pressed on it, [drops] the oil left, [shown] the words given away with
 * "Show word", [clean] whether the current word has had no wrong letter yet, and [burned] how many
 * drops have burned in all (refills don't undo it: a perfect game lost none).
 */
data class LampState(
    val current: Int = 0,
    val tried: Set<Char> = emptySet(),
    val drops: Int = LAMP_DROPS,
    val shown: Set<Int> = emptySet(),
    val clean: Boolean = true,
    val burned: Int = 0
) {
    /** Won without losing a single drop. */
    fun perfect(words: List<LampWord>): Boolean = passed(words) && burned == 0

    /** The last drop burned out. */
    val lost: Boolean get() = drops <= 0

    fun done(words: List<LampWord>): Boolean = lost || current >= words.size

    /**
     * Passed: every word done with the lamp still lit, and no more than a quarter of the words
     * given away with "Show word".
     */
    fun passed(words: List<LampWord>): Boolean = !lost && current >= words.size && shown.size * 4 <= words.size

    /** The hidden words that count as missed: given away, or not reached before the lamp went out. */
    fun missed(words: List<LampWord>): Set<Int> = shown + (current until words.size)

    /**
     * Presses [key] on the current word. A right letter fills every slot that has it; once the
     * word is complete it's solved, and solved without a wrong letter it wins a drop back (never
     * more than [LAMP_DROPS]). A wrong letter burns a drop.
     */
    fun guess(words: List<LampWord>, key: Char): Pair<LampGuess, LampState> {
        val word = words.getOrNull(current)
        if (word == null || lost) return LampGuess.ALREADY_TRIED to this
        if (key in tried) return LampGuess.ALREADY_TRIED to this
        val nowTried = tried + key
        if (!word.has(key)) {
            return LampGuess.WRONG to copy(tried = nowTried, drops = drops - 1, clean = false, burned = burned + 1)
        }
        if (!word.solvedBy(nowTried)) return LampGuess.RIGHT to copy(tried = nowTried)
        val refill = if (clean) (drops + 1).coerceAtMost(LAMP_DROPS) else drops
        return LampGuess.SOLVED to LampState(current + 1, emptySet(), refill, shown, clean = true, burned = burned)
    }

    /** "Show word": the current word is given away. It costs no oil, but counts as missed. */
    fun showWord(words: List<LampWord>): LampState =
        if (done(words)) this else LampState(current + 1, emptySet(), drops, shown + current, clean = true, burned = burned)

    /** Saved as plain values, so a game survives the phone being turned. */
    fun toSaved(): List<Any> = listOf(current, String(tried.toCharArray()), drops, shown.toIntArray(), clean, burned)

    companion object {
        fun fromSaved(saved: List<Any>): LampState = LampState(
            current = saved[0] as Int,
            tried = (saved[1] as String).toSet(),
            drops = saved[2] as Int,
            shown = (saved[3] as IntArray).toSet(),
            clean = saved[4] as Boolean,
            burned = saved[5] as Int
        )
    }
}
