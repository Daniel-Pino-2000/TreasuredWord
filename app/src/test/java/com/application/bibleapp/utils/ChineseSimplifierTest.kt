package com.application.bibleapp.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/** Traditional to Simplified for reading (#613). */
class ChineseSimplifierTest {

    private fun check(traditional: String, simplified: String) = assertEquals(simplified, ChineseSimplifier.simplify(traditional))

    @Test
    fun `characters become Simplified`() = check("神愛世人，賜下獨生子", "神爱世人，赐下独生子")

    @Test
    fun `著 is 着 except in words about writing and being known`() {
        check("看著他，按著他的話", "看着他，按着他的话")
        check("他的著作很顯著，是著名的", "他的著作很显著，是著名的")
    }

    @Test
    fun `藉 is 借 except in 慰藉 and 狼藉`() = check("藉著恩典得慰藉", "借着恩典得慰藉")

    @Test
    fun `words the character table alone gets wrong`() =
        check("反覆提到神的計畫，彷彿復甦；覆蓋圖畫", "反复提到神的计划，仿佛复苏；覆盖图画")

    @Test
    fun `quotation marks are the ones Simplified text uses`() = check("「他說『來』」", "“他说‘来’”")

    @Test
    fun `tags and links are left alone`() =
        check("<p><b>3:16</b> <a href=\"ref:43.3.16\">約翰</a></p>", "<p><b>3:16</b> <a href=\"ref:43.3.16\">约翰</a></p>")
}
