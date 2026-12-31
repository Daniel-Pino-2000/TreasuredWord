package com.application.bibleapp.server.search

import com.application.bibleapp.server.ai.TopicGuides
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which searches a topic guide ranks (#592), and how its passages and vector are read. No database. */
class GuideSteeringTest {

    private val grief = KeyPassages.Match(listOf("PSA 34:18"), crisis = false, closestAsk = 0.86, bestGuidePassages = listOf("PSA 34:18"))
    private fun ranked(topic: Double? = 0.66, verse: Double? = 0.60) = Ranked(emptyList(), topic, verse)

    @Test
    fun aLifeSituationOnAGuideIsSteered() {
        assertTrue(GuideSteering.steers("my mother died", grief, ranked()))
        assertTrue(GuideSteering.steers("我很嫉妒别人", grief, ranked()))
    }

    @Test
    fun aLookUpKeepsTheOrdinaryRanking() {
        assertFalse(GuideSteering.steers("grief", grief, ranked()), "one word")
        assertFalse(GuideSteering.steers("resisting temptation", grief, ranked()), "two words")
        assertFalse(GuideSteering.steers("智慧", grief, ranked()), "one Chinese word")
        assertFalse(GuideSteering.steers("my mother died", grief, ranked(topic = 0.90)), "closer to a Nave's entry")
        assertFalse(GuideSteering.steers("honor your father and mother", grief, ranked(verse = 0.76)), "a verse says it")
    }

    @Test
    fun aShortSentenceInKoreanOrSwahiliIsSteered() {
        // Two words, but a whole sentence (#640).
        for (query in listOf(
            "어머니가 돌아가셨어요", "어머니가 돌아가셨어요.", "직장을 잃었어요", "너무 지쳤습니다", "이혼은 죄인가요?", "엄마가 죽었어", "아버지가 돌아가셨다",
            "Mama amekufa", "Ninahitaji nguvu", "Nimechoka sana", "Nina saratani"
        )) assertTrue(GuideSteering.steers(query, grief, ranked()), query)
    }

    @Test
    fun aShortLookUpInKoreanOrSwahiliKeepsTheOrdinaryRanking() {
        for (query in listOf(
            "사랑", "믿음", "하나님의 사랑", "삼위일체 하나님", "사도 바울", "가룟 유다", "홍해 바다", "슬픔",
            "upendo", "Utatu Mtakatifu", "wanawake watakatifu", "mchungaji mwema", "Ninawi", "Nina", "imani"
        )) assertFalse(GuideSteering.steers(query, grief, ranked()), query)
    }

    @Test
    fun aGuideMuchCloserThanTheClosestVerseStillRanks() {
        // The Grief, Anxious and Alone tiles (#647): a verse past 0.70 that only shares their words.
        val tile = grief.copy(closestAsk = 0.95)
        assertTrue(GuideSteering.steers("I lost someone I love", tile, ranked(verse = 0.72)))
        assertFalse(GuideSteering.steers("I lost someone I love", tile, ranked(verse = 0.85)), "a verse nearly as close")
        assertFalse(GuideSteering.steers("grief", tile, ranked(verse = 0.72)), "still a look-up")
    }

    @Test
    fun aTopicTilesSearchIsAlwaysSteered() {
        // "Necesito fuerzas" and "외로워요" are two words and one; "Ich habe Angst" is near Psalm 55:5 (#647).
        val tile = grief.copy(closestAsk = 1.0, tile = true)
        assertTrue(GuideSteering.steers("Necesito fuerzas", tile, ranked(verse = 0.76)))
        assertTrue(GuideSteering.steers("외로워요", tile, ranked()))
    }

    @Test
    fun withoutAGuideOrWithTheCrisisGuideNothingIsSteered() {
        assertFalse(GuideSteering.steers("my mother died", KeyPassages.Match(emptyList(), false, 0.65), ranked(topic = 0.5)))
        assertFalse(GuideSteering.steers("I want to die", KeyPassages.Match(listOf("PSA 34:18"), true, 0.95), ranked()))
        assertFalse(GuideSteering.steers("my mother died", grief, ranked(topic = null)))
        assertFalse(GuideSteering.steers("my mother died", grief, ranked(verse = null)))
    }

    @Test
    fun passagesAreReadAsVerseRanges() {
        assertEquals(listOf(40, 11, 28, 30), GuideSteering.range("MAT 11:28-30"))
        assertEquals(listOf(43, 11, 35, 35), GuideSteering.range("JHN 11:35"))
        assertEquals(listOf(19, 73, 1, 32767), GuideSteering.range("PSA 73"))
        assertNull(GuideSteering.range("Psalm 73"))
        for (guide in TopicGuides.load()) for ((passage, _) in guide.passages) assertNotNull(GuideSteering.range(passage), passage)
    }

    @Test
    fun theQueryIsScaledBeforeTheGuideIsAdded() {
        assertEquals(listOf(1f, GuideSteering.GUIDE_WEIGHT), GuideSteering.blend(floatArrayOf(5f, 0f), floatArrayOf(0f, 1f)).toList())
    }
}
