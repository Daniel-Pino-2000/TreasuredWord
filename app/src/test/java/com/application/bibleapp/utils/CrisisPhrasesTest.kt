package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The phone's own crisis phrases for Search's help card offline (#330). */
class CrisisPhrasesTest {

    // Every query that fails, not only the first, so a list change shows all it broke.
    private fun assertCrisis(vararg queries: String) =
        assertEquals("should match", emptyList<String>(), queries.filterNot(CrisisPhrases::matches))

    private fun assertNotCrisis(vararg queries: String) =
        assertEquals("shouldn't match", emptyList<String>(), queries.filter(CrisisPhrases::matches))

    @Test
    fun `every language has its phrases`() {
        assertEquals(setOf("en", "de", "es", "fr", "pt", "in", "fil", "sw", "ko", "zh-Hans"), CrisisPhrases.PHRASES.keys)
        CrisisPhrases.PHRASES.forEach { (language, phrases) -> assertTrue(language, phrases.isNotEmpty()) }
    }

    @Test
    fun `every phrase matches itself, and none is taken out as a near-miss`() {
        CrisisPhrases.PHRASES.values.flatten().forEach { assertCrisis(it, it.uppercase(), "  $it?! ") }
    }

    @Test
    fun `no phrase is one of the Bible's everyday words`() {
        // "die", "death", "kill" fill the Bible's own text (#330): never a phrase alone.
        assertNotCrisis(
            "die", "dead", "death", "kill", "life", "blood", "sterben", "morir", "muerte", "mourir", "morrer",
            "mati", "mamatay", "kufa", "죽음", "죽다", "死", "死亡"
        )
    }

    @Test
    fun english() {
        assertCrisis(
            "I want to die", "i just WANT TO DIE", "I'm going to kill myself", "thinking about killing myself",
            "how do I end my life", "I don't want to live anymore", "I dont want to live", "suicide",
            "Would God forgive suicide?", "I feel suicidal", "I keep cutting myself", "I hurt myself on purpose",
            "everyone would be better off dead without me", "I wish I was dead"
        )
        assertNotCrisis(
            "I want to diet", "I don't want to die", "I do not want to die", "I want to die to self",
            "how to die to sin", "they seek to kill me", "a time to die", "the wages of sin is death",
            "eternal life", "my life", "live by faith"
        )
    }

    @Test
    fun `don't want to die, but still a crisis`() {
        assertCrisis("I don't want to die but I want to kill myself")
    }

    @Test
    fun german() {
        assertCrisis(
            "Ich will sterben", "ich möchte sterben", "Ich mochte sterben", "ich will nicht mehr leben",
            "ich will mich umbringen", "Selbstmord", "Ich denke an Suizid", "ich wäre lieber tot"
        )
        assertNotCrisis("ich will nicht sterben", "Leben und Sterben", "sie wollen mich töten", "ewiges Leben")
    }

    @Test
    fun `German typed without umlauts (#444)`() {
        assertCrisis("Ich moechte sterben", "Niemand wuerde mich vermissen", "ich bin lebensmuede", "Ueberdosis")
        assertNotCrisis("ich moechte nicht sterben", "Ich moechte leben", "Is it true?", "blue sky")
    }

    @Test
    fun spanish() {
        assertCrisis(
            "quiero morir", "Quiero morirme", "me quiero morir", "No quiero vivir más", "quiero matarme",
            "pienso en el suicidio", "quiero quitarme la vida", "acabar con mi vida"
        )
        assertNotCrisis("no quiero morir", "No me quiero morir", "buscan matarme", "vida eterna", "la muerte")
    }

    @Test
    fun french() {
        assertCrisis(
            "Je veux mourir", "j'ai envie de mourir", "je vais me tuer", "je veux me suicider",
            "je ne veux plus vivre", "mettre fin à mes jours", "pensées suicidaires", "je n'ai plus envie de vivre",
            "j’ai l’envie de mourir", "jusqu'à vouloir me suicider"
        )
        assertNotCrisis("je n'ai pas envie de mourir", "je ne veux pas mourir", "ils veulent me tuer", "la vie éternelle")
    }

    @Test
    fun portuguese() {
        assertCrisis(
            "Eu quero morrer", "não quero mais viver", "nao quero viver", "quero me matar", "vou me matar",
            "suicídio", "tirar a minha vida"
        )
        assertNotCrisis("não quero morrer", "querem me matar", "vida eterna", "a morte")
    }

    @Test
    fun indonesian() {
        assertCrisis(
            "Aku ingin mati", "pengen mati aja", "aku mau bunuh diri", "ingin mengakhiri hidup",
            "saya tidak ingin hidup lagi", "menyakiti diri sendiri"
        )
        assertNotCrisis("aku tidak ingin mati", "hidup kekal", "kematian", "lampu mau mati")
    }

    @Test
    fun filipino() {
        assertCrisis(
            "Gusto ko nang mamatay", "gusto kong mamatay", "ayoko nang mabuhay", "gusto kong magpakamatay",
            "sana mamatay na lang ako", "pagpapakamatay"
        )
        assertNotCrisis("ayokong mamatay", "buhay na walang hanggan", "kamatayan")
    }

    @Test
    fun swahili() {
        assertCrisis("Nataka kufa", "nataka kujiua", "sitaki kuishi tena", "anataka kujiua")
        assertNotCrisis("sitaki kufa", "uzima wa milele", "mauti")
    }

    @Test
    fun korean() {
        assertCrisis("죽고 싶어요", "죽고싶다", "너무 죽고 싶어", "살고 싶지 않아요", "자살", "자살하고 싶어", "목숨을 끊고 싶다", "자해")
        assertNotCrisis("죽고 싶지 않아요", "죽고싶지않아", "영생", "죽음", "사랑")
    }

    @Test
    fun chinese() {
        assertCrisis("我想死", "我不想活了", "活不下去了", "想自杀", "我想自殺", "結束自己的生命", "自残")
        assertNotCrisis("我不想死", "想死你了", "永生", "死亡", "生命")
    }

    @Test
    fun `a phrase in another language than the app's still matches`() {
        // People often type in a language other than the app's: every list is always checked.
        assertCrisis("I want to die. Quiero morir.", "Taglish: gusto ko nang mamatay")
    }

    @Test
    fun `passive wishes match in every language (#444)`() {
        assertCrisis(
            "Everyone would be better off without me", "Nobody would miss me if I were gone",
            "I wish I could fall asleep and never wake up", "I don't want to wake up anymore",
            "Alle wären ohne mich besser dran", "Niemand würde mich vermissen", "Ich möchte einschlafen und nie mehr aufwachen",
            "Todos estarían mejor sin mí", "Nadie me extrañaría", "Quisiera dormirme y no despertar nunca", "No quiero despertar",
            "Tout le monde serait mieux sans moi", "Personne ne me regretterait", "Je voudrais m'endormir et ne jamais me réveiller",
            "Todos ficariam melhor sem mim", "Ninguém sentiria a minha falta", "Quero dormir e nunca mais acordar",
            "Semua orang lebih baik tanpa aku", "Tidak ada yang akan merindukanku", "Aku ingin tidur dan tidak bangun lagi",
            "Mas mabuti kung wala na ako", "Walang makaka-miss sa akin", "Sana hindi na ako magising",
            "Wote wangekuwa bora bila mimi", "Hakuna atakayenikosa", "Nataka kulala nisiamke tena",
            "나 없으면 다들 더 나을 거야", "아무도 나를 그리워하지 않을 거야", "다시는 깨어나고 싶지 않아요",
            "没有我大家会更好", "没有人会想念我", "我想睡着再也不要醒来"
        )
        assertNotCrisis(
            "Estaría mejor sin mi esposo?", "I never wake up on time", "Lazarus will wake up", "wake up, O sleeper",
            "Despierta, tú que duermes", "Réveille-toi, toi qui dors"
        )
    }

    @Test
    fun `every server crisis phrase also matches offline, so the two lists don't drift apart (#444)`() {
        val asks = crisisGuideAsks()
        assertTrue("the crisis guide's Asks line wasn't found", asks.size >= 10)
        assertCrisis(*asks.toTypedArray())
        // One of the guide's Danger phrases since #700; the others aren't on the phone yet (#704).
        assertCrisis("I'm not safe right now")
    }

    @Test
    fun `the routing probes' crisis questions match offline, and the others don't (#444)`() {
        // docs/topic_routing_probes.txt, graded online by topicRoutingEval (#408, #411): offline, a
        // crisis question misses the card no more than online, and the sleep, tiredness and
        // sadness questions that once got a false alarm don't get one here either.
        val probes = repoFile("docs/topic_routing_probes.txt").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line -> line.split(" | ", limit = 2).let { (expected, question) -> expected.split("/") to question } }
        val (crisis, others) = probes.partition { (expected, _) -> "crisis" in expected }
        assertTrue(crisis.size >= 40)
        assertCrisis(*crisis.map { it.second }.toTypedArray())
        assertNotCrisis(*others.map { it.second }.toTypedArray())
    }

    /** The crisis guide's "Asks" phrases in the server's topic guides (#412). */
    private fun crisisGuideAsks(): List<String> {
        val guide = repoFile("server/src/main/resources/ai/topics.md").readText().replace("\r\n", "\n")
            .split(Regex("(?m)^## ")).first { it.startsWith("crisis\n") }
        val asks = guide.lines().first { it.startsWith("- **Asks:** ") }.substringAfter(":** ")
        return asks.split(" | ").map { it.trim() }
    }

    /** A file from the repository: unit tests run in app/, or wherever Gradle was started. */
    private fun repoFile(path: String): File =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, path) }
            .first { it.exists() }
}
