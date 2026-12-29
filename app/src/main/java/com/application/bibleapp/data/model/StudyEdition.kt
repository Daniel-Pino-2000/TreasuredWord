package com.application.bibleapp.data.model

import com.application.bibleapp.utils.AppLanguage
import java.util.Locale

/** One file of a study edition, as its publisher released it: always the same bytes, checked by [sha256]. */
data class StudyFile(val kind: Kind, val url: String, val sha256: String, val bytes: Long) {
    enum class Kind {
        TYNDALE_DATABASE, NOTES, INTROS, SUMMARIES, PROFILES, THEMES,
        /** Biblica Study Notes (#614), for the chapters [NOTES] doesn't reach. */
        BIBLICA_NOTES
    }
}

/**
 * The study notes in one language. English is Tyndale Open Study Notes (#487); the others are
 * Aquifer Open Study Notes (#613), Mission Mutual's adaptation of the same notes, © 2026 Mission
 * Mutual, CC BY-SA 4.0. Sources, coverage and duties: docs/study-notes.md.
 *
 * Where Aquifer hasn't finished a language, Biblica Study Notes (#614), © 2023 Biblica Inc., CC BY-SA
 * 4.0, fill the chapters it doesn't reach: they come in the same download.
 *
 * [tag] is the app language, as in [AppLanguage.supportedTags]. [psalmsInEnglish] when most of the
 * Psalms have no notes from either: those show in English, and the download says so.
 */
enum class StudyEdition(val tag: String, val files: List<StudyFile>, val psalmsInEnglish: Boolean = false) {
    /** The app's Tyndale file, built by .github/scripts/build_study_notes.py. */
    ENGLISH(
        "en",
        listOf(
            StudyFile(
                StudyFile.Kind.TYNDALE_DATABASE,
                "https://github.com/Daniel-Pino-2000/TreasuredWord/releases/download/study-notes-v1/study-notes-v1.sqlite.gz",
                "105ffd785c3a06a6d6d591fc9330a4245829778c82e01b7caef8a895d45431fb",
                3_092_552
            )
        )
    ),
    SPANISH(
        "es",
        aquifer(
            "Spanish",
            notes = "04a9a2d885ea6fbb20a6357a63ba39cfeac82cb379b9581e37aa827a0c901718" to 4_120_973,
            intros = "3bfca52741e6f4fe8c117cf353a228439fd1352f36a04f5c647e3c97951e7702" to 340_610,
            summaries = "9b7da275d8408fb2d3999b6f33561baf6636f650c6839461befcea871d42c019" to 52_400,
            profiles = "5c72ea77b2bc4d7dbf32744948b4f03e022ff3730aa28a3e470d04268c70e5f3" to 241_503,
            themes = null, // none in Spanish yet
            biblica = "45c719900878509772259d1a872778549a40ee4632b290c41f19163931165a6d" to 535_544
        )
    ),
    PORTUGUESE(
        "pt-BR",
        aquifer(
            "Portuguese",
            notes = "1bf79517375b9df130e0bfacfb0a21ea46a2713ac524bae018d3e0dfd0760ef2" to 5_225_011,
            intros = "d2cbc5b44071bc00f833ac5b5f2304041f93d6bbd3e9f1d094265c8bc9ec5a2e" to 336_217,
            summaries = "b82ca5287f00873f3176c1fea45e689857ca62a79318d540cb04331b118b224f" to 50_844,
            profiles = "8001089238aeee1bdd11a0f6f4b174f0d53a80f820bfb1dfd73d7d558e52cd2f" to 239_742,
            themes = "1889f73e71331774377c3454d482c6ca203f28b3284cc2321808e65c8a43308f" to 591_347
        )
    ),
    FRENCH(
        "fr",
        aquifer(
            "French",
            notes = "a6355545c0bc8e8a1b54b4d76b65fd99772831d01b0397b3cff9cca2fd18598a" to 5_354_452,
            intros = "812e2b36eaa6fba238611613fa4e7f657afac9e1ad1c95b151e4c4199ab524ae" to 358_881,
            summaries = "852edae3b30d48fdc288173f3df6725e5e2a743a81f171553639f06e156e3c8c" to 51_757,
            profiles = "0765c77a83073ba4bef8caf4e6a88c6db5262a4c1b6cd35e821ef13cb3d956fa" to 252_675,
            themes = "11edd1389b50fffba00d19167867ec31f291fc46b6b0c2f74d9e85047a4f3ae9" to 308_620
        )
    ),
    INDONESIAN(
        "id",
        aquifer(
            "Indonesian",
            notes = "b47ac3ca6893bb059eada59896731cfd47d17961e26b273321477cb267e2acc6" to 4_892_988,
            intros = "9f630d09333af097c8c1b82bf4dfd46c82ff5d180afc772837284710b6fac1f9" to 327_119,
            summaries = "de5b25a0bf0499d1fe294c7b76effdcbc616f7a950f8980cde536449d2ec883a" to 50_082,
            profiles = "5c9430cb89ee0874aa890bff7443690f82ad412eddb3f41401011e6430cf0a5a" to 234_345,
            themes = "860e913545e0d9bfc7cae2af130b2a63a2ea1e68b905fcb77cc9ffc79d2506fe" to 21_603
        )
    ),
    /** Published in Traditional characters only; the app converts them ([com.application.bibleapp.utils.ChineseSimplifier]). */
    CHINESE(
        "zh-Hans",
        aquifer(
            "Chinese.Traditional.",
            notes = "43a6802588a3a73a0b7c22899302214dac797febea859ef6a2ab211c2257bb57" to 5_393_256,
            intros = "f4324ba2c8e4a18ce79145f0e0f91b6a52a85f244648acc8688634eb03852d15" to 345_758,
            summaries = "b24f6afd9eb07e2e3895b57f44d04a163c9a13de9af932e34ffafc5ac370d263" to 53_159,
            profiles = "a9796b2dd417a38c21b05f78d0cf8116ea9e46700ee793b17c075954a0c4626d" to 265_587,
            themes = "433218dcd23e1457a7c04688e2e22db1e3fac7af1f98f6dacbdb0900e54d9775" to 673_026
        )
    ),
    SWAHILI(
        "sw",
        aquifer(
            "Swahili",
            notes = "fdfcf82ce0118065378a49b6e4e15bd9f39e671abd766fcbe1cd10a570e82b91" to 1_606_139,
            intros = "84d73d191d0ed7c625f2eae46f744b6cddc4c096a702246bd0e8a0434c6a6d0f" to 314_686,
            summaries = "d3041fdd510496020313fd1cbcae54027cf3eb3a9356de48795cf03ddc8fe215" to 49_819,
            profiles = "8cb9c57b8afee3aaf98975997a7e2d29900c2d73822c4e8281e3570511f2a260" to 227_674,
            themes = "ae615b4d4e9ce30d07a545c4de079a6b9c520a25cf166cccacb9129157738a5b" to 566_865,
            biblica = "45e934db67d727ee80a8b759e070ffc8d0774063fb7c85b01fa966ae8dd7934b" to 509_808
        ),
        psalmsInEnglish = true
    );

    /** What the download costs, shown before it starts. */
    val downloadBytes: Long get() = files.sumOf { it.bytes }

    /** The source's name in the study sheet's tab and About this book. */
    val sourceName: String get() = if (this == ENGLISH) "Tyndale" else "Aquifer"

    /**
     * Added to a note's number, so an id says which edition it's from and a link opens in the same
     * language. Articles need no such thing: one has the same id in every edition.
     */
    val noteIdBase: Long get() = ordinal * NOTE_IDS_PER_EDITION

    /** As [noteIdBase], for the edition's Biblica notes: after all of its own. */
    val biblicaIdBase: Long get() = noteIdBase + BIBLICA_IDS

    /** Biblica's notes fill this edition's gaps (#614). */
    val hasBiblica: Boolean get() = files.any { it.kind == StudyFile.Kind.BIBLICA_NOTES }

    companion object {
        /** Well over the 16,923 notes an edition has. */
        private const val NOTE_IDS_PER_EDITION = 100_000L
        private const val BIBLICA_IDS = 50_000L

        /** Whether the note is Biblica's, not the edition's own: it has its own credit. */
        fun isBiblica(noteId: Long): Boolean = noteId % NOTE_IDS_PER_EDITION > BIBLICA_IDS

        fun ofNote(id: Long): StudyEdition? = entries.getOrNull((id / NOTE_IDS_PER_EDITION).toInt())

        /** The notes for the app shown in [locale]: English where its language has none. */
        fun forLocale(locale: Locale): StudyEdition {
            val tag = AppLanguage.answerLanguageTag(locale)
            return entries.firstOrNull { it.tag == tag } ?: ENGLISH
        }
    }
}

/** Aquifer's own releases on GitHub, a repository per kind; each file as its SHA-256 and size. */
private fun aquifer(
    language: String,
    notes: Pair<String, Int>,
    intros: Pair<String, Int>,
    summaries: Pair<String, Int>,
    profiles: Pair<String, Int>,
    themes: Pair<String, Int>?,
    biblica: Pair<String, Int>? = null
): List<StudyFile> {
    fun file(kind: StudyFile.Kind, repository: String, release: String, checked: Pair<String, Int>) = StudyFile(
        kind,
        "https://github.com/BibleAquifer/$repository/releases/download/$release/$language-json.zip",
        checked.first,
        checked.second.toLong()
    )
    return listOfNotNull(
        file(StudyFile.Kind.NOTES, "AquiferOpenStudyNotes", "v2026-12-17", notes),
        file(StudyFile.Kind.INTROS, "AquiferOpenStudyNotesBookIntros", "v2026-09-18", intros),
        file(StudyFile.Kind.SUMMARIES, "AquiferOpenStudyNotesBookIntroSummaries", "v2026-09-18", summaries),
        file(StudyFile.Kind.PROFILES, "AquiferOpenStudyNotesProfiles", "v2026-10-23", profiles),
        themes?.let { file(StudyFile.Kind.THEMES, "AquiferOpenStudyNotesThemes", "v2026-09-18", it) },
        biblica?.let { file(StudyFile.Kind.BIBLICA_NOTES, "BiblicaStudyNotes", "v2026-11-02", it) }
    )
}
