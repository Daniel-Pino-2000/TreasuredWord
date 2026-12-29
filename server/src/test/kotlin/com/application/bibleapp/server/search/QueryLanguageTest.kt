package com.application.bibleapp.server.search

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which searches feed the English keywords list (#635). */
class QueryLanguageTest {

    @Test
    fun `a search in another language is not English`() {
        for (query in listOf(
            "cómo sobrellevar el duelo", "como sobrellevar el duelo", "¿Cómo sobrellevar el duelo?", "el duelo", "perdí a mi madre",
            "comment surmonter le deuil", "J’ai perdu ma mère", "wie gehe ich mit Trauer um", "mein Kind glaubt nicht", "Was ist die Dreieinigkeit?",
            "como lidar com o luto", "cara menghadapi dukacita", "paano haharapin ang pagdadalamhati", "jinsi ya kukabiliana na msiba",
            "슬픔을 이겨내는 방법", "如何面对失去亲人的悲伤"
        )) assertFalse(QueryLanguage.mayBeEnglish(query), query)
    }

    @Test
    fun `English searches keep their keywords, with Hebrew names and borrowed words too`() {
        for (query in listOf(
            "grief", "how to cope with grief", "El Shaddai", "El-bethel", "En-gedi", "Eli Eli lama sabachthani", "sin", "the lions den",
            "Daniel", "the pueblo of El Paso and la Virgen", "he was lost and is found", "Beth-el"
        )) assertTrue(QueryLanguage.mayBeEnglish(query), query)
    }
}
