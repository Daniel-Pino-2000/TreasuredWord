package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Search's guess between "Exact words" and "By meaning" as you type (#435). */
class MeaningCuesTest {

    // Every query that fails, not only the first, so a list change shows all it broke.
    private fun assertMeaning(vararg queries: String) =
        assertEquals("should read as by meaning", emptyList<String>(), queries.filterNot(MeaningCues::matches))

    private fun assertWords(vararg queries: String) =
        assertEquals("should read as exact words", emptyList<String>(), queries.filter(MeaningCues::matches))

    @Test
    fun `every language has its cues`() {
        val languages = setOf("en", "de", "es", "fr", "pt", "in", "fil", "sw", "ko", "zh-Hans")
        assertEquals(languages, MeaningCues.QUESTION_STARTS.keys)
        assertEquals(languages, MeaningCues.FEELINGS.keys)
    }

    @Test
    fun `a question mark is always a question`() {
        assertMeaning("love?", "¿amor?", "爱？")
    }

    @Test
    fun `a crisis is always by meaning`() {
        assertMeaning("I want to die", "quiero morir", "죽고 싶어")
    }

    @Test
    fun `plain words and phrases stay exact words`() {
        assertWords(
            "shepherd", "the lord is my shepherd", "love", "faith hope love", "how great", "who shall separate us",
            "why art thou cast down", "afraid", "fear not", "Hirte", "Wie der Hirsch", "Wer unter dem Schirm",
            "pastor", "como el ciervo", "Porque Deus amou o mundo", "berger", "gembala", "jangan takut", "pastol",
            "mchungaji", "목자", "사랑", "牧人", "爱", "不要怕"
        )
    }

    @Test
    fun english() {
        assertMeaning(
            "I feel anxious", "i feel like nobody cares", "I'm so tired", "feeling lost", "verses about anxiety",
            "what does the Bible say about worry", "how do I forgive my father", "why does God allow suffering",
            "is it a sin to drink", "can I lose my salvation", "lonely", "dealing with grief", "help me sleep"
        )
    }

    @Test
    fun german() {
        assertMeaning(
            "Ich fühle mich allein", "mir geht es schlecht", "ich habe Angst vor der Zukunft", "Bibelverse über Hoffnung",
            "Was sagt die Bibel über Sorgen", "warum lässt Gott Leid zu", "wie kann ich vergeben", "einsam"
        )
    }

    @Test
    fun spanish() {
        assertMeaning(
            "me siento solo", "tengo miedo", "versículos sobre la ansiedad", "qué dice la biblia del perdón",
            "por qué Dios permite el sufrimiento", "cómo puedo perdonar", "estoy triste"
        )
    }

    @Test
    fun french() {
        assertMeaning(
            "je me sens seul", "j'ai peur de l'avenir", "versets sur le pardon", "que dit la Bible sur l'argent",
            "pourquoi Dieu permet la souffrance", "comment pardonner", "je suis déprimée"
        )
    }

    @Test
    fun portuguese() {
        assertMeaning(
            "me sinto sozinho", "estou com medo", "versículos sobre ansiedade", "o que diz a bíblia sobre perdão",
            "por que Deus permite o sofrimento", "como posso perdoar", "não consigo dormir"
        )
    }

    @Test
    fun indonesian() {
        assertMeaning(
            "saya merasa sendirian", "aku sedih", "ayat tentang kecemasan", "apa kata Alkitab tentang uang",
            "mengapa Tuhan mengizinkan penderitaan", "bagaimana cara mengampuni", "kesepian"
        )
    }

    @Test
    fun filipino() {
        assertMeaning(
            "pakiramdam ko nag-iisa ako", "natatakot ako", "mga talata tungkol sa pag-asa",
            "ano ang sinasabi ng Bibliya tungkol sa pera", "bakit may paghihirap", "paano magpatawad"
        )
    }

    @Test
    fun swahili() {
        assertMeaning(
            "ninahisi upweke", "naogopa", "mistari kuhusu msamaha", "Biblia inasema nini kuhusu pesa",
            "kwa nini Mungu anaruhusu mateso", "jinsi ya kusamehe"
        )
    }

    @Test
    fun korean() {
        assertMeaning("외로워요", "너무 불안해", "용서에 관한 말씀", "왜 고난이 있나요", "어떻게 용서하나요", "우울해")
    }

    @Test
    fun chinese() {
        assertMeaning("我觉得很孤单", "我很焦虑", "关于饶恕的经文", "为什么有苦难", "怎么饶恕别人", "圣经怎么说金钱")
    }

    @Test
    fun `the topic tiles on the empty screen read as by meaning in every language`() {
        // Their searches are typed into the field when tapped, and must land in "By meaning" (#435, #440).
        val topics = listOf("anxious", "alone", "forgiveness", "hope", "grief", "strength")
        val res = File("src/main/res")
        val folders = res.listFiles { f -> f.isDirectory && f.name.startsWith("values") && File(f, "strings.xml").exists() }!!
        val examples = folders.flatMap { folder ->
            val xml = File(folder, "strings.xml").readText()
            topics.mapNotNull { topic ->
                Regex("""<string name="search_topic_${topic}_query">(.*?)</string>""").find(xml)?.groupValues?.get(1)
                    ?.replace("\\'", "'")
            }.also { assertEquals(folder.name, topics.size, it.size) }
        }
        assertEquals(60, examples.size)
        assertMeaning(*examples.toTypedArray())
    }
}
