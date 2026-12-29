package com.application.bibleapp.server.search

/**
 * Whether a search is written in a language other than English (#635). The keywords list reads the
 * BSB's English text, so another language's words only match it by accident: Spanish "el" (the) put
 * El-bethel and El-paran on the page for a search about grief, and German "Kind" (child) finds the
 * verses about being kind. Such a search is left to the vectors, which are multilingual.
 *
 * The app doesn't send the language, and the reader's may differ from what they type, so it's read
 * off the words: any letter English doesn't use, or a common word of the app's other languages
 * ([foreignWords]), unless a common English word is there too ([englishWords]). When unsure it
 * says English, and the search is ranked as it always was.
 */
object QueryLanguage {
    /** A hyphenated name is one word: En-gedi and El-bethel aren't Spanish. */
    private val word = Regex("""\p{L}+(?:-\p{L}+)*""")
    private val notEnglish = Regex("""[\p{L}&&[^a-zA-Z]]""")

    /** God's names and places that start with "El", which people look up in English too. */
    private val hebrewNames = Regex("""(?i)\bel[ -](shaddai|elyon|olam|roi|elohe|elohim|gibbor|bethel|berith|paran)\b""")

    /** Without "was", "will" and "he", which German and Spanish use as well. */
    private val englishWords = words(
        "the and of to is are were be been my your his our their i you she we they it this that these those what how " +
            "why who whom when where which with for from not about into if can does did do have has had would should shall"
    )

    /**
     * Common words of each language that are not also words or names in an English Bible search:
     * no Spanish "sin" or "son", French "ai", German "die" or "den", French "comment", Indonesian "dan" or
     * Swahili "wake".
     */
    private val foreignWords = words(
        // es
        "de el la los las un una unos unas del al en y que mi mis tu tus su sus se te es estoy esta muy por para como cuando donde quien porque pero " +
            "yo ella nos dios tengo siento quiero puedo perdi murio " +
            // pt
            "um uma os nao meu minha meus minhas eu voce ele em na com deus estou sou tenho quero muito quando onde quem perdi morreu " +
            // fr
            "le les une du au aux et est je il elle ne mon ma mes ton ta tes dans avec qui quoi quand suis pourquoi j l qu dieu " +
            // de
            "der das dem ein eine einen einem einer und ich sie wir ihr ist bin mein meine meinen meinem meiner mich mir nicht kein keine mit " +
            "von zu auf wie warum wer wenn habe gott " +
            // id
            "yang di ke dari untuk dengan tidak saya aku kami kita anda ini itu adalah apa apakah bagaimana mengapa cara dalam pada sudah karena bukan tuhan " +
            // fil
            "ang ng mga sa ako ko ka mo siya kami tayo ay hindi paano bakit ano sino ba po aking nang naman diyos " +
            // sw
            "wa kwa ni nina katika mimi yangu wangu langu zangu yako wako jinsi gani kwamba nini nani sana mungu yesu"
    )

    /** False only when [query] is clearly in another language. */
    fun mayBeEnglish(query: String): Boolean {
        val text = hebrewNames.replace(query, " ")
        val words = word.findAll(text.lowercase()).map { it.value }.toList()
        if (words.any { it in englishWords }) return true
        return !notEnglish.containsMatchIn(text) && words.none { it in foreignWords }
    }

    private fun words(text: String): Set<String> = text.split(' ').toSet()
}
