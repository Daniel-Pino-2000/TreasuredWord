package com.application.bibleapp.data.model

/**
 * The Luther 1912 chapters (`deu_l12`) that Wordproject's recording doesn't read as the app shows
 * them (#537). HelloAO's Luther text uses the KJV's chapter breaks, but the recording follows
 * Luther's own, so at each break below some verses are read at the end of one chapter's file or
 * the start of the next one's. Both chapters on either side of such a break are left out: they
 * get no Listen button, and listening through a book stops before them instead of reading the
 * wrong verses or jumping past them.
 *
 * Built from data on 2026-12-23, by a script outside the unit tests: each chapter's recording
 * length was compared with the KJV recording's, scaled by the two texts' lengths. A break that
 * moved verses shows up as one chapter too long next to one too short, and every such pair in the
 * Bible lies on one of Luther's known breaks (the clearest: Numbers 16/17 0.68×/2.15×, 1 Kings 4/5
 * 0.55×/1.74×, Leviticus 5/6 1.57×/0.77×, Job 40/41 1.15×/0.60×, Nehemiah 3/4, Exodus 7/8,
 * 1 Chronicles 5/6, Zechariah 1/2, Hosea 1/2, Malachi 3/4). A break that moves a single verse is
 * too small to measure, so every break where Luther's chapters differ from the KJV's is listed,
 * whether or not it showed: a chapter in doubt stays out. Joel 3 as the app shows it has no file
 * of its own (HelloAO's "Joel 3" reads only 2:28–32, and Luther's Joel 4 answers 403).
 *
 * The New Testament's differences (Acts 19:40–41, Romans 16:25–27, 2 Corinthians 13:12–14,
 * 3 John 14–15) only number verses differently inside one chapter, so those chapters play;
 * Revelation 12:18/13:1 moves half a verse across the break, so it's listed.
 */
object LutherChapterBreaks {

    /** By USFM book code. A comment names the verses (KJV numbering) the recording moves. */
    val unrecorded: Map<String, Set<Int>> = mapOf(
        "GEN" to setOf(31, 32),             // 31:55 is Luther's 32:1
        "EXO" to setOf(7, 8, 21, 22),       // 8:1–4 is 7:26–29; 22:1 is 21:37
        "LEV" to setOf(5, 6),               // 6:1–7 is 5:20–26
        "NUM" to setOf(16, 17, 29, 30),     // 16:36–50 is 17:1–15; 30:1 is 29:40
        "DEU" to setOf(12, 13, 22, 23, 28, 29), // 12:32 is 13:1; 22:30 is 23:1; 29:1 is 28:69
        "1SA" to setOf(20, 21, 23, 24),     // 20:42b is 21:1; 23:29 is 24:1
        "2SA" to setOf(18, 19),             // 18:33 is 19:1
        "1KI" to setOf(4, 5),               // 4:21–34 is 5:1–14
        "2KI" to setOf(11, 12),             // 11:21 is 12:1
        "1CH" to setOf(5, 6),               // 6:1–15 is 5:27–41
        "2CH" to setOf(1, 2, 13, 14),       // 2:1 is 1:18; 14:1 is 13:23
        "NEH" to setOf(3, 4, 9, 10),        // 4:1–6 is 3:33–38; 9:38 is 10:1
        "JOB" to setOf(40, 41),             // 41:1–8 is 40:25–32
        "ECC" to setOf(4, 5),               // 5:1 is 4:17
        "SNG" to setOf(6, 7),               // 6:13 is 7:1
        "ISA" to setOf(8, 9, 63, 64),       // 9:1 is 8:23; 64:1a is 63:19b
        "JER" to setOf(8, 9),               // 9:1 is 8:23
        "EZK" to setOf(20, 21),             // 20:45–49 is 21:1–5
        "DAN" to setOf(3, 4, 5, 6),         // 4:1–3 is 3:31–33; 5:31 is 6:1
        "HOS" to setOf(1, 2, 11, 12, 13, 14), // 1:10–11 is 2:1–2; 11:12 is 12:1; 13:16 is 14:1
        "JOL" to setOf(2, 3),               // 2:28–32 is 3:1–5, and 3 (Luther's 4) has no file
        "JON" to setOf(1, 2),               // 1:17 is 2:1
        "MIC" to setOf(4, 5),               // 5:1 is 4:14
        "NAM" to setOf(1, 2),               // 1:15 is 2:1
        "ZEC" to setOf(1, 2),               // 1:18–21 is 2:1–4
        "MAL" to setOf(3, 4),               // 4:1–6 is 3:19–24 in Luther's count
        "REV" to setOf(12, 13)              // 13:1a is 12:18
    )
}
