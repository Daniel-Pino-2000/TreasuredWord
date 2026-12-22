package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The rules of Lamp (#478), the hangman game with an oil lamp. */
class LampGameTest {

    private fun word(text: String, languageCode: String? = "eng"): LampWord {
        val alphabet = lampAlphabet(languageCode)
        val letters = letterTiles(text)
        return LampWord(0, letters, letters.map { lampKey(it, alphabet) })
    }

    /** Presses each of [keys] in turn, returning the guesses and the state after. */
    private fun play(words: List<LampWord>, keys: String, from: LampState = LampState()): Pair<List<LampGuess>, LampState> {
        var state = from
        val guesses = keys.map { key -> state.guess(words, key).also { state = it.second }.first }
        return guesses to state
    }

    @Test
    fun `a right letter fills every slot that has it, and the word is solved once all are in`() {
        val words = listOf(word("good"), word("word"))
        val (guesses, state) = play(words, "og")
        assertEquals(listOf(LampGuess.RIGHT, LampGuess.RIGHT), guesses)
        assertTrue(words[0].shows(1, state.tried) && words[0].shows(2, state.tried))
        assertFalse(words[0].shows(3, state.tried))
        val (last, after) = play(words, "d", state)
        assertEquals(LampGuess.SOLVED, last.single())
        assertEquals(1, after.current)
        // Keys reset for each word.
        assertTrue(after.tried.isEmpty())
    }

    @Test
    fun `a wrong letter burns a drop, a clean word wins one back, never more than six`() {
        val words = listOf(word("lamp"), word("feet"), word("word"))
        // A clean first word at six drops stays at six.
        val (_, clean) = play(words, "lamp")
        assertEquals(LAMP_DROPS, clean.drops)
        // Two wrong letters, then the word: no refill, since it wasn't clean.
        val (guesses, messy) = play(words, "xzfet", clean)
        assertEquals(LampGuess.WRONG, guesses[0])
        assertEquals(LAMP_DROPS - 2, messy.drops)
        assertEquals(2, messy.current)
        // A clean word wins one back.
        val (_, refilled) = play(words, "word", messy)
        assertEquals(LAMP_DROPS - 1, refilled.drops)
        assertTrue(refilled.passed(words))
        assertFalse(refilled.perfect(words))
        assertTrue(clean.copy(current = 3).perfect(words))
    }

    @Test
    fun `pressing a key twice does nothing`() {
        val words = listOf(word("lamp"))
        val (guesses, state) = play(words, "xx")
        assertEquals(listOf(LampGuess.WRONG, LampGuess.ALREADY_TRIED), guesses)
        assertEquals(LAMP_DROPS - 1, state.drops)
    }

    @Test
    fun `the last drop burning out ends the game, and the words left count as missed`() {
        val words = listOf(word("lamp"), word("feet"))
        val (_, state) = play(words, "bcdefg")
        assertTrue(state.lost)
        assertTrue(state.done(words))
        assertFalse(state.passed(words))
        assertEquals(setOf(0, 1), state.missed(words))
        // Nothing more can be pressed.
        assertEquals(LampGuess.ALREADY_TRIED, state.guess(words, 'l').first)
    }

    @Test
    fun `Show word costs no oil but counts as missed, and more than a quarter shown doesn't pass`() {
        val words = List(4) { word("word") }
        val shown = LampState().showWord(words)
        assertEquals(LAMP_DROPS, shown.drops)
        assertEquals(1, shown.current)
        assertEquals(setOf(0), shown.shown)
        // One of four shown: still passes.
        val (_, oneShown) = play(words, "word" + "word" + "word", shown)
        assertTrue(oneShown.passed(words))
        assertEquals(setOf(0), oneShown.missed(words))
        // Two of four: done with the lamp lit, but not passed.
        val (_, twoShown) = play(words, "word" + "word", shown.showWord(words))
        assertTrue(twoShown.done(words))
        assertFalse(twoShown.passed(words))
    }

    @Test
    fun `Spanish accents fold, but its Ñ is a key of its own`() {
        val alphabet = lampAlphabet("spa")
        assertEquals(27, alphabet.size)
        assertEquals('ñ', alphabet[alphabet.indexOf('n') + 1])
        val words = listOf(word("corazón", "spa"), word("señor", "spa"))
        assertEquals('o', words[0].keys[5])
        val (_, afterHeart) = play(words, "corazn")
        assertEquals(1, afterHeart.current)
        // N doesn't fill "ñ"; Ñ does.
        val (guesses, done) = play(words, "seorñ", afterHeart)
        assertEquals(LampGuess.SOLVED, guesses.last())
        assertTrue(done.passed(words))
        assertEquals('n', lampKey("ñ", lampAlphabet("eng")))
    }

    @Test
    fun `German umlauts are solved by A, O and U, and ß by S`() {
        val words = listOf(word("Füße", "deu"), word("hören", "deu"), word("Väter", "deu"))
        val (_, state) = play(words, "fuse" + "horen" + "vater")
        assertEquals(3, state.current)
        assertTrue(state.perfect(words))
    }

    @Test
    fun `apostrophes and hyphens show from the start and need no key`() {
        val lords = word("LORD's")
        assertEquals(null, lords.keys[4])
        assertTrue(lords.shows(4, emptySet()))
        val (guesses, _) = play(listOf(lords), "lords")
        assertEquals(LampGuess.SOLVED, guesses.last())
    }

    @Test
    fun `half the words are hidden at level 3, short common ones last, and all at level 4`() {
        val words = practiceWords("For God so loved the world, that he gave his only begotten Son")
        val half = pickLampWords(words, "eng", hideAll = false, random = Random(7))
        assertEquals(6, half.size)
        // Reading order, and the long words go first: no word of three letters or fewer is hidden
        // while six longer ones are there.
        assertEquals(half.sortedBy { it.word }, half)
        assertTrue(half.all { it.letters.size > LAMP_SHORT_WORD })
        val all = pickLampWords(words, "eng", hideAll = true, random = Random(7))
        assertEquals(words.size, all.size)
    }

    @Test
    fun `Chinese and Korean passages can't be played as Lamp`() {
        assertTrue(lampPlayable(practiceWords("Thy word is a lamp unto my feet."), "eng"))
        assertTrue(lampPlayable(practiceWords("Lámpara es a mis pies tu palabra, y lumbrera a mi camino."), "spa"))
        assertFalse(lampPlayable(practiceWords("你的话是我脚前的灯，是我路上的光。"), "cmn"))
        assertFalse(lampPlayable(practiceWords("주의 말씀은 내 발에 등이요 내 길에 빛이니이다"), "kor"))
    }
}
