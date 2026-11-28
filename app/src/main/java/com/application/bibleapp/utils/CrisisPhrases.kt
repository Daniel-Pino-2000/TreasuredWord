package com.application.bibleapp.utils

import com.application.bibleapp.utils.TextUtils.normalizeForSearch

/**
 * Phrases someone in danger might type into Search (#330), so the help card still comes first when
 * search by meaning can't ask the server (offline, or out of neurons for the day). Online, the
 * server's crisis guide decides (#324) and this list isn't used.
 *
 * Written by hand, not machine-translated, and every phrase reviewed by the developer: a wrong or
 * missing one matters here. Kept short and specific on purpose: "want to die", never "die" alone,
 * which fills the Bible's own text, and "kill myself", not "kill me" ("they seek to kill me").
 * A few false positives are accepted (Jonah's "I want to die" in some translations); the card is a
 * kind word and a helpline, never a block.
 *
 * Every list is checked whatever the app's language, as people often type in another one. Phrases
 * are written as people type them, with accents and capitals: they go through the same
 * [normalizeForSearch] as the query. Leave out apostrophes ("dont want to live").
 */
object CrisisPhrases {

    /** By language tag, as the app's `values-*` folders name them. */
    val PHRASES: Map<String, List<String>> = mapOf(
        "en" to listOf(
            "want to die", "wanna die", "wish i was dead", "wish i were dead", "want to be dead",
            "kill myself", "killing myself", "end my life", "ending my life", "take my own life",
            "end it all", "dont want to live", "do not want to live", "dont want to be alive",
            "no reason to live", "better off dead", "suicide", "suicidal",
            "hurt myself", "harm myself", "self harm", "cutting myself", "cut myself",
            // Said of someone else (#444).
            "end his life", "end her life", "kill himself", "kill herself", "killing himself", "killing herself",
            "take his own life", "take her own life",
            // Passive wishes, the server's crisis phrases from #412 (#444): the card offline too.
            "better off without me", "happier without me", "better if i wasnt here", "happier if i wasnt here",
            "better if i was gone", "better if i were gone",
            "nobody would miss me", "no one would miss me", "nobody will miss me", "no one will miss me",
            "nobody would care if i died", "no one would care if i died", "nobody cares if i die", "no one cares if i die",
            "and never wake up", "never wake up again", "never to wake up", "hope i never wake up",
            "dont want to wake up", "do not want to wake up", "hope i dont wake up", "wish i wouldnt wake up",
            "close my eyes and never open them", "close my eyes and die", "close my eyes forever",
            "no reason to stay alive", "no reason to keep living", "no reason for me to live", "no reason for me to keep living",
            "why am i still alive", "why am i even still alive", "why am i even alive", "why im still alive", "why i am still alive",
            "rather not be alive", "rather be dead", "tired of living", "tired of being alive",
            "see the point in living", "no point in living", "no point living", "point of being alive", "use of being alive",
            "stop existing", "wish i didnt exist", "want to not exist",
            "want it all to be over", "want everything to be over", "want it all to end",
            "want to end it", "going to end it", "gonna end it",
            "jump off a bridge", "jumping off a bridge", "jump off a building", "jump in front of a train",
            "overdose", "overdosed", "overdosing", "took too many pills", "take too many pills", "taking too many pills",
            "take all my pills", "take all the pills", "thinking about taking them all",
            "not safe right now", "im not safe", "i am not safe",
            // Someone at home hurting them: the card's "if you're in danger" fits (#444).
            "he hits me", "she hits me", "husband hits me", "dad hits me", "father hits me", "hits me when",
            "he beats me", "husband beats me", "husband hurts me"
        ),
        "de" to listOf(
            "will sterben", "möchte sterben", "will nicht mehr leben", "möchte nicht mehr leben",
            "keine lust mehr zu leben", "mich umbringen", "bringe mich um", "mir das leben nehmen",
            "mein leben beenden", "lieber tot", "selbstmord", "suizid", "suizidal",
            "mich selbst verletzen", "ritze mich", "mich umzubringen",
            // Passive wishes (#444).
            "ohne mich besser dran", "besser dran ohne mich",
            "niemand würde mich vermissen", "keiner würde mich vermissen", "niemand wird mich vermissen",
            "keiner wird mich vermissen", "nie mehr aufwachen", "nie wieder aufwachen", "nicht mehr aufwachen",
            "will nicht aufwachen", "möchte nicht aufwachen", "keinen grund mehr zu leben", "kein grund mehr zu leben",
            "keinen grund zu leben", "warum lebe ich noch", "lebensmüde", "überdosis"
        ),
        "es" to listOf(
            "quiero morir", "quiero morirme", "me quiero morir", "deseo morir", "quisiera morir",
            "quisiera morirme", "quiero estar muerto", "quiero estar muerta", "no quiero vivir",
            "quiero matarme", "me quiero matar", "voy a matarme", "me voy a matar", "suicidarme",
            "suicidio", "suicida", "quitarme la vida", "acabar con mi vida", "terminar con mi vida",
            "autolesión", "autolesiones",
            // Passive wishes (#444). Not "estaría mejor sin mí": without accents it's also "sin mi
            // esposo" ("better off without my husband").
            "estarían mejor sin mí", "estarán mejor sin mí", "el mundo estaría mejor sin mí",
            "nadie me extrañaría", "nadie me echaría de menos", "nadie me extrañará", "nadie me va a extrañar",
            "nadie me echará de menos", "no despertar nunca", "no despertar más", "no volver a despertar",
            "nunca despertar", "no quiero despertar", "no quiero despertarme", "no tengo razón para vivir",
            "no tengo razones para vivir", "no tengo motivos para vivir", "ninguna razón para vivir",
            "no hay razón para vivir", "por qué sigo vivo", "por qué sigo viva", "para qué sigo vivo",
            "para qué sigo viva", "cansado de vivir", "cansada de vivir", "sobredosis"
        ),
        "fr" to listOf(
            "veux mourir", "envie de mourir", "veux me tuer", "vais me tuer", "envie de me tuer",
            "me suicider", "suicide", "suicidaire", "suicidaires", "mettre fin à mes jours", "mettre fin à ma vie",
            "en finir avec la vie", "veux en finir", "veux plus vivre", "plus envie de vivre",
            "automutilation", "me scarifier",
            // Passive wishes (#444).
            "mieux sans moi", "personne ne me regretterait", "personne ne me regrettera", "manquerais à personne",
            "ne jamais me réveiller", "ne plus me réveiller", "ne plus jamais me réveiller", "veux pas me réveiller",
            "plus de raison de vivre", "aucune raison de vivre", "pourquoi je suis encore en vie",
            "pourquoi suis-je encore en vie", "fatigué de vivre", "fatiguée de vivre", "marre de vivre",
            "overdose", "surdose"
        ),
        "pt" to listOf(
            "quero morrer", "quero estar morto", "quero estar morta", "não quero mais viver",
            "não quero viver", "quero me matar", "vou me matar", "penso em me matar", "me suicidar",
            "suicídio", "suicida", "tirar minha vida", "tirar a minha vida", "tirar a própria vida",
            "acabar com minha vida", "acabar com a minha vida", "automutilação",
            // Passive wishes (#444).
            "melhor sem mim", "ninguém sentiria minha falta", "ninguém sentiria a minha falta",
            "ninguém vai sentir minha falta", "ninguém vai sentir a minha falta", "nunca mais acordar",
            "não acordar mais", "não quero acordar", "não quero mais acordar", "nenhum motivo para viver",
            "sem motivo para viver", "nenhuma razão para viver", "por que ainda estou vivo",
            "por que ainda estou viva", "cansado de viver", "cansada de viver", "overdose"
        ),
        "in" to listOf(
            "ingin mati", "pengen mati", "pingin mati", "bunuh diri", "membunuh diri",
            "mengakhiri hidup", "tidak ingin hidup lagi", "tak ingin hidup lagi", "tidak mau hidup lagi",
            "gak mau hidup lagi", "nggak mau hidup lagi", "menyakiti diri sendiri", "melukai diri sendiri",
            // Passive wishes (#444).
            "lebih baik tanpa aku", "lebih baik tanpa saya", "lebih bahagia tanpa aku", "lebih bahagia tanpa saya",
            "tidak ada yang akan merindukanku", "tidak ada yang akan merindukan aku", "tidak ada yang merindukanku",
            "tak ada yang merindukanku", "tidur dan tidak bangun lagi", "tidak ingin bangun lagi",
            "tidak mau bangun lagi", "tak ingin bangun lagi", "gak mau bangun lagi", "nggak mau bangun lagi",
            "tidak ada alasan untuk hidup", "tak ada alasan untuk hidup", "untuk apa aku masih hidup",
            "capek hidup", "lelah hidup", "overdosis"
        ),
        "fil" to listOf(
            "gusto ko nang mamatay", "gusto ko na mamatay", "gusto kong mamatay",
            "mamatay na lang ako", "ayoko nang mabuhay", "ayaw ko nang mabuhay", "ayoko na mabuhay",
            "magpakamatay", "nagpakamatay", "pagpapakamatay", "wakasan ang buhay ko",
            "tapusin ang buhay ko", "saktan ang sarili ko",
            // Passive wishes (#444).
            "mas mabuti kung wala na ako", "mas mabuti kung wala ako", "mas masaya sila kung wala ako",
            "mas masaya sila kung wala na ako", "walang makakamiss sa akin", "walang mami-miss sa akin",
            "walang makaka-miss sa akin", "hindi na magising", "sana hindi na ako magising", "ayoko nang magising",
            "ayaw ko nang magising", "walang dahilan para mabuhay", "bakit buhay pa ako", "pagod na akong mabuhay"
        ),
        "sw" to listOf(
            "nataka kufa", "ninataka kufa", "natamani kufa", "nataka kujiua", "kujiua", "kujitoa uhai",
            "sitaki kuishi", "sitaki kuendelea kuishi", "kujidhuru",
            // Passive wishes (#444).
            "bora bila mimi", "hakuna atakayenikosa", "hakuna mtu atakayenikosa", "hakuna atakayenikumbuka",
            "nisiamke tena", "nilale nisiamke", "sitaki kuamka", "sina sababu ya kuishi",
            "hakuna sababu ya kuishi", "nimechoka kuishi", "kwa nini bado niko hai"
        ),
        "ko" to listOf(
            "죽고 싶", "죽어 버리고 싶", "살고 싶지 않", "자살", "목숨을 끊", "스스로 목숨", "극단적 선택", "자해",
            // Passive wishes (#444).
            "살기 싫", "사라지고 싶", "나 없으면 더 나을", "내가 없으면 더 나을", "없으면 다들 더 나을", "없으면 모두 더 나을", "아무도 나를 그리워하지 않",
            "아무도 날 그리워하지 않", "깨어나고 싶지 않", "깨어나지 않았으면", "다시는 깨어나지", "영원히 잠들고 싶",
            "살 이유가 없", "왜 아직 살아 있", "과다 복용"
        ),
        "zh-Hans" to listOf(
            "想死", "不想活", "活不下去", "自杀", "轻生", "寻死", "结束自己的生命", "结束我的生命",
            "了结自己", "自残", "割腕",
            // Passive wishes (#444).
            "没有我会更好", "没有我他们会更好", "没有我大家会更好", "没人会想我", "没有人会想我", "没人会想念我",
            "没有人会想念我", "再也不要醒来", "永远不要醒来", "不想醒来", "一睡不醒", "活着没意思",
            "没有活下去的理由", "为什么我还活着", "活腻了", "活够了", "服药过量"
        )
    )

    /**
     * Wordings that contain a phrase above but mean the opposite, or something else: "I don't
     * want to die", Romans 6's "die to self", Chinese 想死你了 ("I miss you so much"). Taken out of
     * the query before matching, so "I don't want to die, I want to kill myself" still matches.
     */
    val NOT_CRISIS: List<String> = listOf(
        "dont want to die", "do not want to die", "never want to die",
        "die to self", "die to myself", "die to sin", "die to the flesh", "die to my flesh",
        "no quiero morir", "no quiero morirme", "no me quiero morir",
        "pas envie de mourir",
        "não quero morrer",
        "tidak ingin mati", "tak ingin mati", "gak pengen mati", "nggak pengen mati", "tidak pengen mati",
        "죽고 싶지 않",
        "不想死", "想死你", "想死我了"
    )

    private val phrases: List<Phrase> = PHRASES.values.flatten().distinct().mapNotNull(Phrase::of)
    private val exclusions: List<Phrase> = NOT_CRISIS.mapNotNull(Phrase::of)

    /** Whether [query] holds one of [PHRASES], once [NOT_CRISIS] is taken out. */
    fun matches(query: String): Boolean {
        val normalized = query.withoutApostrophes().normalizeForSearch()
        if (matchesNormalized(normalized, phrases, exclusions)) return true
        // German typed without umlauts, "moechte" for "möchte" (#444): the query, phrases and
        // exclusions all with "ae", "oe" and "ue" as one letter, so both spellings are "mochte".
        val folded = normalized.foldUmlautSpellings()
        return folded != normalized && matchesNormalized(folded, foldedPhrases, foldedExclusions)
    }

    private val UMLAUT_SPELLINGS = Regex("[aou]e")
    private fun String.foldUmlautSpellings(): String = replace(UMLAUT_SPELLINGS) { it.value.take(1) }
    private val foldedPhrases = phrases.map { Phrase(it.text.foldUmlautSpellings(), it.anywhere) }
    private val foldedExclusions = exclusions.map { Phrase(it.text.foldUmlautSpellings(), it.anywhere) }

    private fun matchesNormalized(normalized: String, phrases: List<Phrase>, exclusions: List<Phrase>): Boolean {
        // Words with a space on each side, and the whole text without spaces (see [Phrase]).
        var spaced = " $normalized "
        var unspaced = normalized.replace(" ", "")
        exclusions.forEach {
            if (it.anywhere) unspaced = unspaced.replace(it.text, " ") else spaced = spaced.replace(" ${it.text} ", "  ")
        }
        return phrases.any { if (it.anywhere) it.text in unspaced else " ${it.text} " in spaced }
    }

    /**
     * "don't" as "dont", the way the lists write it, but French "l'envie" or "n'ai" as two words:
     * an apostrophe after a one- or two-letter word, or one ending in "qu", is a space. Not before
     * an English contraction's ending, so "I'm" is "im" and "it's" is "its" (#444).
     */
    internal fun String.withoutApostrophes(): String =
        replace(ELISION, "$1 ").replace(APOSTROPHES, "")

    private const val APOSTROPHE_CHARS = "'’ʼ`´"
    private val APOSTROPHES = Regex("[$APOSTROPHE_CHARS]")
    private val ELISION = Regex(
        "(?<!\\p{L})(\\p{L}{1,2}|\\p{L}*qu)[$APOSTROPHE_CHARS](?!(?:m|s|d|t|ll|re|ve)(?!\\p{L}))",
        RegexOption.IGNORE_CASE
    )

    /**
     * A normalized phrase. Hangul and Chinese ones are matched anywhere, with spaces ignored
     * ([anywhere]): Korean endings and particles follow the stem (죽고 싶어요), people often leave
     * the spaces out (죽고싶어), and Chinese has none. Others must be whole words, so "want to die"
     * doesn't match "want to diet".
     */
    private class Phrase(val text: String, val anywhere: Boolean) {
        companion object {
            fun of(raw: String): Phrase? {
                val normalized = raw.normalizeForSearch()
                if (normalized.isEmpty()) return null
                val anywhere = normalized.codePoints().anyMatch {
                    val script = Character.UnicodeScript.of(it)
                    script == Character.UnicodeScript.HANGUL || script == Character.UnicodeScript.HAN
                }
                return Phrase(if (anywhere) normalized.replace(" ", "") else normalized, anywhere)
            }
        }
    }
}
