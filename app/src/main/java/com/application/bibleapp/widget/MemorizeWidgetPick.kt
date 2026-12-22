package com.application.bibleapp.widget

/*
 * The first-letter hint of the Memorize widget (#364) and Home's tile (#365). Which passage they
 * show is today's verse to memorize (#502, #463, #525), in data/model/DailyMemoryVerse.kt.
 */

/**
 * The widget's hint mode (#364): each word cut to its first letter, keeping the punctuation
 * around it and any verse number, so "For God so loved the world," reads "F G s l t w,". A word
 * is whatever sits between spaces, so in a language written without spaces (Chinese) each
 * clause keeps its first character.
 */
internal fun firstLettersHint(text: String): String =
    text.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { word ->
        val first = word.indexOfFirst { it.isLetterOrDigit() }
        if (first < 0) return@joinToString word // a verse number (superscript) or a dash
        val trailing = word.takeLastWhile { !it.isLetterOrDigit() }
        word.substring(0, first + 1) + trailing
    }
