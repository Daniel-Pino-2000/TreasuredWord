package com.application.bibleapp.utils

/**
 * Turns Traditional Chinese text into Simplified for reading (#613): the Chinese study notes only
 * come in Traditional. Each character goes through OpenCC's table ([ChineseFolding]), after the
 * few words where that table alone gives the wrong character. On Aquifer's whole Chinese text
 * (2.2 million characters, 2026-12-29) the result differs from OpenCC's own Taiwan-to-Simplified
 * conversion (tw2s) only in a handful of rare phrases. Quotation marks become the ones Simplified
 * text uses. Wording stays as it's used in Taiwan.
 */
object ChineseSimplifier {

    private val WORDS = listOf(
        "反覆" to "反复", "計畫" to "计划", "彷彿" to "仿佛", "明瞭" to "明了", "復甦" to "复苏", "甦醒" to "苏醒",
        "金鍊" to "金链", "銀鍊" to "银链", "銅鍊" to "铜链", "鐵鍊" to "铁链", "鎖鍊" to "锁链", "顎" to "腭",
        "沈淪" to "沉沦", "沈睡" to "沉睡", "麻痺" to "麻痹", "茵蔯" to "茵陈",
        "「" to "“", "」" to "”", "『" to "‘", "』" to "’"
    )

    /** 著 stays in words about writing and being known (著作, 顯著); everywhere else it's 着 (看着). */
    private val ZHE = Regex("(?<![顯昭名卓原巨編])著(?![作名稱述錄])")

    /** 藉 stays only in 慰藉, 狼藉 and 蘊藉; elsewhere it's 借 (借着). */
    private val JIE = Regex("(?<![慰狼蘊])藉")

    fun simplify(text: String): String {
        var result = text
        for ((traditional, simplified) in WORDS) if (traditional in result) result = result.replace(traditional, simplified)
        if ('著' in result) result = ZHE.replace(result, "着")
        if ('藉' in result) result = JIE.replace(result, "借")
        return buildString(result.length) {
            // The table holds no characters outside the Basic Multilingual Plane, so chars will do.
            result.forEach { append(ChineseFolding.toSimplified(it.code).toChar()) }
        }
    }
}
