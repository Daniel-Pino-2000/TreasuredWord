package com.application.bibleapp.utils

import com.application.bibleapp.utils.CrisisPhrases.withoutApostrophes
import com.application.bibleapp.utils.TextUtils.normalizeForSearch

/**
 * Whether a search reads like a feeling or a question ("I feel anxious", "what does the Bible say
 * about worry?"), so Search picks "By meaning" for it as it's typed, and "Exact words" for a word
 * or phrase ("shepherd") (#435). Only a guess: the switch under the field shows which one ran,
 * and one tap changes it.
 *
 * Every language's cues are checked whatever the app's language, as people often type in another.
 * Kept to wordings people use about themselves and their questions, not the Bible's own words
 * ("como el ciervo" opens Psalm 42 in Spanish, so "como" isn't a question cue; "afraid" fills the
 * Bible, "I'm afraid" doesn't). Written with accents, as people type them: they go through the same
 * [normalizeForSearch] as the query. Leave out apostrophes ("dont"), as [CrisisPhrases] does.
 */
object MeaningCues {

    /** Question words a search starts with, by language tag as the app's `values-*` folders name them. */
    val QUESTION_STARTS: Map<String, List<String>> = mapOf(
        // With the verb after it: "how great", "who shall separate us", "why art thou cast down" are
        // verses people look up by their words.
        "en" to listOf(
            "whats", "what does", "what do", "what is the", "what should", "what can", "what happens",
            "what to do", "how do", "how does", "how can", "how to", "how should", "how will", "how much",
            "why does", "why do", "why did", "why is", "why am", "why would", "why should", "why cant",
            "why doesnt", "why dont", "why god", "who is", "who was", "who are", "when will", "when does",
            "when do", "when should", "where does", "where do", "where is god", "is it", "is there",
            "is god", "is jesus", "are we", "can i", "can god", "can a", "can you", "should i", "do i",
            "does god", "does the bible", "does jesus", "will god", "would god", "am i"
        ),
        // Not "wie", "wer" or "wo" alone: "Wie der Hirsch", "Wer unter dem Schirm".
        "de" to listOf(
            "was sagt", "was tun", "was bedeutet", "was soll ich", "was mache ich", "wie kann ich",
            "wie gehe ich", "wie finde ich", "wie soll ich", "warum", "wieso", "weshalb", "kann ich",
            "soll ich", "darf ich", "ist es", "gibt es", "bin ich", "liebt gott", "vergibt gott"
        ),
        // Not "que", "como" or "cuando" alone: they start many verses. Spanish questions open with "¿".
        "es" to listOf(
            "por qué", "para qué", "quién", "dónde", "puedo", "debo", "es pecado", "está mal", "dios me",
            "qué dice", "qué hacer", "cómo puedo", "cómo hago", "cómo saber"
        ),
        "fr" to listOf(
            "pourquoi", "comment", "quand", "est ce que", "qu est ce", "que dit", "que faire", "puis je",
            "dois je", "peut on", "est il", "dieu peut il", "dieu m"
        ),
        // Not "porque" (John 3:16 starts "Porque Deus amou o mundo"), "como" or "o que".
        "pt" to listOf(
            "por que", "por quê", "quem", "quando", "onde", "posso", "devo", "é pecado", "o que diz",
            "o que fazer", "como posso", "como faço", "como saber", "deus me"
        ),
        "in" to listOf(
            "apa", "apakah", "bagaimana", "mengapa", "kenapa", "siapa", "kapan", "di mana", "dimana",
            "bolehkah", "haruskah", "bisakah"
        ),
        "fil" to listOf(
            "ano", "paano", "bakit", "sino", "kailan", "saan", "puwede ba", "pwede ba", "dapat ba",
            "kasalanan ba", "mahal ba"
        ),
        "sw" to listOf(
            "nini", "kwa nini", "vipi", "jinsi gani", "jinsi ya", "nani", "lini", "wapi", "je", "ninaweza",
            "naweza", "mungu ana"
        ),
        "ko" to listOf("왜", "어떻게", "무엇", "누가", "언제", "어디", "어째서", "하나님은 왜"),
        "zh-Hans" to listOf("为什么", "為什麼", "怎么", "怎麼", "如何", "我该", "我該", "我应该", "我應該", "我能")
    )

    /** Feelings and requests found anywhere in a search, by language tag. */
    val FEELINGS: Map<String, List<String>> = mapOf(
        "en" to listOf(
            "i feel", "i felt", "im feeling", "i am feeling", "feeling", "i feel like", "im so", "i am so",
            "im sad", "i am sad", "im scared", "i am scared", "im afraid", "i am afraid", "im lonely",
            "i am lonely", "im worried", "i am worried", "im struggling", "struggling with", "dealing with",
            "going through", "i lost", "i cant", "i cannot", "help me", "i need", "anxiety", "anxious",
            "depressed", "depression", "lonely", "loneliness", "stressed", "stress", "overwhelmed",
            "hopeless", "worried about", "verses about", "verses for", "verse about", "verse for",
            "scriptures about", "scripture about", "scriptures for", "bible say", "bible says"
        ),
        "de" to listOf(
            "ich fühle", "fühle mich", "mir geht es", "mir gehts", "ich bin traurig", "ich bin einsam",
            "ich habe angst", "ich hab angst", "angst vor", "ich mache mir sorgen", "sorgen um", "hilf mir",
            "ich brauche", "ich kann nicht", "einsam", "einsamkeit", "depressiv", "depression", "gestresst",
            "stress", "überfordert", "hoffnungslos", "ängstlich", "verse über", "verse zu", "verse für",
            "bibelverse", "bibelstellen", "sagt die bibel"
        ),
        "es" to listOf(
            "me siento", "siento que", "estoy triste", "estoy solo", "estoy sola", "estoy deprimido",
            "estoy deprimida", "tengo miedo", "tengo ansiedad", "estoy preocupado", "estoy preocupada",
            "ayúdame", "necesito", "no puedo", "ansiedad", "ansioso", "ansiosa", "depresión", "deprimido",
            "deprimida", "estresado", "estresada", "estrés", "versículos sobre", "versículos de",
            "versículos para", "versos sobre", "textos sobre", "citas sobre", "dice la biblia"
        ),
        "fr" to listOf(
            "je me sens", "je suis triste", "je suis seul", "je suis seule", "je suis déprimé",
            "je suis déprimée", "j ai peur", "je suis inquiet", "je suis inquiète", "aide moi", "aidez moi",
            "j ai besoin", "je n arrive pas", "je ne peux pas", "angoisse", "angoissé", "angoissée",
            "anxiété", "anxieux", "anxieuse", "déprimé", "déprimée", "dépression", "stressé", "stressée",
            "stress", "versets sur", "versets pour", "verset sur", "verset pour", "dit la bible"
        ),
        "pt" to listOf(
            "me sinto", "eu sinto", "sinto que", "estou triste", "estou sozinho", "estou sozinha",
            "estou deprimido", "estou deprimida", "estou com medo", "tenho medo", "estou preocupado",
            "estou preocupada", "me ajude", "ajude me", "preciso de", "não consigo", "ansiedade", "ansioso",
            "ansiosa", "depressão", "deprimido", "deprimida", "solidão", "estressado", "estressada",
            "estresse", "versículos sobre", "versículos para", "versos sobre", "diz a bíblia"
        ),
        "in" to listOf(
            "saya merasa", "aku merasa", "merasa sedih", "merasa sendiri", "merasa sendirian", "saya sedih",
            "aku sedih", "saya takut", "aku takut", "saya khawatir", "aku khawatir", "tolong saya",
            "tolong aku", "saya butuh", "aku butuh", "saya tidak bisa", "aku tidak bisa", "kesepian", "cemas",
            "kecemasan", "depresi", "stres", "putus asa", "ayat tentang", "ayat ayat tentang",
            "ayat alkitab tentang", "kata alkitab", "alkitab katakan", "alkitab berkata"
        ),
        "fil" to listOf(
            "nararamdaman ko", "pakiramdam ko", "malungkot ako", "nalulungkot ako", "nag iisa ako",
            "natatakot ako", "takot ako", "nag aalala ako", "tulungan mo ako", "kailangan ko", "hindi ko kaya",
            "pagkabalisa", "balisa", "depresyon", "stress", "mga talata tungkol sa", "talata tungkol sa",
            "mga bersikulo tungkol sa", "sinasabi ng bibliya", "sabi ng bibliya"
        ),
        "sw" to listOf(
            "ninahisi", "najisikia", "ninajisikia", "nina huzuni", "nimehuzunika", "niko peke yangu",
            "ninaogopa", "naogopa", "nina wasiwasi", "nisaidie", "ninahitaji", "siwezi", "upweke", "wasiwasi",
            "msongo wa mawazo", "sonona", "mistari kuhusu", "mistari ya biblia kuhusu", "aya kuhusu",
            "biblia inasema", "biblia inasemaje"
        ),
        "ko" to listOf(
            "외로워", "외로움", "외롭", "불안해", "불안", "우울", "스트레스", "걱정돼", "걱정이", "무서워",
            "두려워요", "힘들어", "힘들다", "느껴져", "도와주세요", "도와줘", "관한 구절", "관한 말씀",
            "대한 구절", "대한 말씀", "성경은 뭐라고", "까요", "나요", "인가요"
        ),
        "zh-Hans" to listOf(
            "我觉得", "我覺得", "我感到", "我感觉", "我感覺", "我很", "孤单", "孤單", "孤独", "孤獨", "焦虑",
            "焦慮", "忧郁", "憂鬱", "抑郁", "抑鬱", "压力", "壓力", "我害怕", "担心", "擔心", "难过", "難過",
            "帮帮我", "幫幫我", "帮助我", "幫助我", "关于", "關於", "的经文", "的經文", "圣经说", "聖經說",
            "圣经怎么说", "聖經怎麼說", "吗", "嗎"
        )
    )

    private val starts: List<Cue> = QUESTION_STARTS.values.flatten().distinct().mapNotNull(Cue::of)
    private val feelings: List<Cue> = FEELINGS.values.flatten().distinct().mapNotNull(Cue::of)

    /** Whether [query] reads like a search by meaning: a question, a feeling, or a crisis (#330). */
    fun matches(query: String): Boolean {
        if (query.any { it in QUESTION_MARKS }) return true
        if (CrisisPhrases.matches(query)) return true
        val normalized = query.withoutApostrophes().normalizeForSearch()
        if (normalized.isEmpty()) return false
        val spaced = " $normalized "
        val unspaced = normalized.replace(" ", "")
        if (starts.any { if (it.anywhere) unspaced.startsWith(it.text) else spaced.startsWith(" ${it.text} ") }) return true
        return feelings.any { if (it.anywhere) it.text in unspaced else " ${it.text} " in spaced }
    }

    private const val QUESTION_MARKS = "?？¿"

    /** A normalized cue; Hangul and Chinese ones match with spaces ignored, as in [CrisisPhrases]. */
    private class Cue(val text: String, val anywhere: Boolean) {
        companion object {
            fun of(raw: String): Cue? {
                val normalized = raw.withoutApostrophes().normalizeForSearch()
                if (normalized.isEmpty()) return null
                val anywhere = normalized.codePoints().anyMatch {
                    val script = Character.UnicodeScript.of(it)
                    script == Character.UnicodeScript.HANGUL || script == Character.UnicodeScript.HAN
                }
                return Cue(if (anywhere) normalized.replace(" ", "") else normalized, anywhere)
            }
        }
    }
}
