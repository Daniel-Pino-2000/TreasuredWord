package com.application.bibleapp.data.model

import androidx.annotation.StringRes
import com.application.bibleapp.R
import com.application.bibleapp.data.remote.HttpClientProvider

/** Who made a set of recordings, which decides how the player credits them (#432). */
enum class AudioSource {
    /** The Berean Bible's own narrators (CC0): the player names the reader. */
    BEREAN,

    /** Wordproject's recordings: the player names Wordproject and links to its site and audio
     *  app on every chapter, as its copyright page asks. */
    WORDPROJECT,

    /** Crossway's own ESV recordings, through its ESV API (#422): the player shows Crossway's
     *  full ESV notice with a link to esv.org, as its audio permissions ask. */
    CROSSWAY
}

/**
 * Someone who recorded a whole Bible. [id] is what the app saves (the remembered narrator and the
 * player's media ids); [file] is the MP3's name in HelloAO's links, which isn't always the same
 * (its `wordproject_mandarin` voice is `wordproject.mp3`). [dialect] says which spoken language
 * when one version has recordings in two (Chinese: Mandarin and Cantonese).
 */
enum class AudioNarrator(
    val id: String,
    val displayName: String,
    val source: AudioSource,
    val file: String = id,
    @StringRes val dialect: Int? = null
) {
    SOUER("souer", "Bob Souer", AudioSource.BEREAN),
    HAYS("hays", "Barry Hays", AudioSource.BEREAN),
    WORDPROJECT("wordproject", "Wordproject", AudioSource.WORDPROJECT),
    WORDPROJECT_MANDARIN(
        "wordproject_mandarin", "Wordproject", AudioSource.WORDPROJECT,
        file = "wordproject", dialect = R.string.audio_dialect_mandarin
    ),
    WORDPROJECT_CANTONESE(
        "wordproject_cantonese", "Wordproject", AudioSource.WORDPROJECT,
        dialect = R.string.audio_dialect_cantonese
    ),
    CROSSWAY("crossway", EsvBible.PUBLISHER, AudioSource.CROSSWAY);

    companion object {
        fun byId(id: String?): AudioNarrator? = entries.firstOrNull { it.id == id }
    }
}

/** One chapter's recording: which version, chapter and narrator. */
data class ChapterAudioItem(
    val versionId: String,
    val bookId: Int,
    val chapter: Int,
    val narrator: AudioNarrator
) {
    /** The player's id for it, read back by [ChapterAudio.parseMediaId]. */
    val mediaId: String get() = "$versionId:$bookId:$chapter:${narrator.id}"
}

/**
 * Chapter audio the reader can play (#367, #432). Hand-checked data, like
 * [BookResources][com.application.bibleapp.data.model.BookResources]: HelloAO serves the MP3s,
 * at the address its chapter responses give in `thisChapterAudioLinks`, so the app builds the same
 * address instead of downloading every chapter's response just for the link.
 *
 * Checked 2026-11-19 (BSB) and 2026-12-22 (Wordproject), docs/bible-licensing.md has the details:
 * - Every one of the 1,189 chapters answers for each version and narrator below (a range request
 *   per file, by a script outside the unit tests).
 * - The BSB audio is public domain (CC0 1.0), as https://bereanbible.com/audio/ says, where its
 *   narrators are named as Bob Souer, Barry Hays and Jordan Gilbert. HelloAO's `souer` and
 *   `hays` files are byte for byte the publisher's own on openbible.com/audio.
 * - Wordproject's KJV, Reina-Valera 1909, Korean 1910 and Chinese Union (Mandarin and Cantonese)
 *   recordings stream from HelloAO's own copy, never Wordproject's servers (their copyright page's
 *   one rule for audio). Wordproject didn't answer the developer's 2026-12-05 email by 2026-12-19,
 *   so they ship with its credit and links in the player. Every file's length follows its
 *   chapter's, measured against the KJV recording, so the chapters line up with the text.
 * - Wordproject's Luther 1912 (`deu_l12`, added 2026-12-23, #537) follows Luther's own chapter
 *   breaks where the app's text follows the KJV's: the 76 chapters on either side of those breaks
 *   aren't played ([LutherChapterBreaks]), and listening through a book stops before them.
 * - Left out: HelloAO's `david` BSB voice (not named on the CC0 page), its Chinese `mandarin`
 *   voice (no license written down anywhere), the CUV Modern Punctuation texts
 *   (`cmn_cuvmps`/`cmn_cuvmpt`, CC BY-NC-ND).
 *
 * The ESV's recordings (#422) are Crossway's own, read by a person (never text-to-speech, which
 * Crossway bars). Their address isn't fixed: [url] points at our server's
 * `/esv/audio/{bookId}/{chapter}`, which looks up where Crossway streams the chapter from with the
 * key only the server has, and the player's [EsvAudioResolver][com.application.bibleapp.audio.EsvAudioResolver]
 * swaps that in before streaming. Streamed only, like every recording here: nothing is saved, so
 * the 500-verse storage limit isn't touched. Each chapter is one of the key's queries.
 *
 * If HelloAO ever stops serving a file, the player says it couldn't play it; the text is untouched.
 */
object ChapterAudio {

    private const val BASE_URL = "https://audio.bible.helloao.org/api"

    /** Where a version's recordings live: HelloAO's id for them ([source], which several of the
     *  app's versions can share) and their narrators, the first being the default. */
    private class Recordings(
        val source: String,
        val narrators: List<AudioNarrator>,
        /** Chapters (by USFM book code) whose recording doesn't read the chapter the app shows:
         *  they get no Listen button, and listening through a book stops before them (#537). */
        val unrecorded: Map<String, Set<Int>> = emptyMap()
    ) {
        fun records(bookId: Int, chapter: Int): Boolean =
            chapter !in unrecorded[UsfmBookCodes.code(bookId)].orEmpty()
    }

    private val wordprojectKjv = Recordings("eng_kjv", listOf(AudioNarrator.WORDPROJECT))
    private val wordprojectChinese =
        Recordings("cmn_cuv", listOf(AudioNarrator.WORDPROJECT_MANDARIN, AudioNarrator.WORDPROJECT_CANTONESE))

    /** By the app's version id. The bundled KJV (`kjv`) and the catalog's `eng_kjv` are the same
     *  text, and HelloAO serves the simplified CUV (`cmn_cu1`) the traditional one's recordings:
     *  it's the same text in another script. */
    private val recordingsByVersion: Map<String, Recordings> = mapOf(
        "BSB" to Recordings("BSB", listOf(AudioNarrator.SOUER, AudioNarrator.HAYS)),
        DEFAULT_VERSION.id to wordprojectKjv,
        "eng_kjv" to wordprojectKjv,
        "spa_r09" to Recordings("spa_r09", listOf(AudioNarrator.WORDPROJECT)),
        "kor_old" to Recordings("kor_old", listOf(AudioNarrator.WORDPROJECT)),
        "cmn_cuv" to wordprojectChinese,
        "cmn_cu1" to wordprojectChinese,
        "deu_l12" to Recordings("deu_l12", listOf(AudioNarrator.WORDPROJECT), LutherChapterBreaks.unrecorded),
        EsvBible.ID to Recordings(EsvBible.ID, listOf(AudioNarrator.CROSSWAY))
    )

    /** Our server's address for an ESV chapter's recording (#422); see the class comment. */
    const val ESV_AUDIO_PATH = "/esv/audio"

    /** The version's narrators, empty when it has no audio. */
    fun narrators(versionId: String): List<AudioNarrator> = recordingsByVersion[versionId]?.narrators.orEmpty()

    fun hasAudio(versionId: String): Boolean = recordingsByVersion.containsKey(versionId)

    /** [preferred] when it recorded [versionId], else that version's first narrator. */
    fun narratorFor(versionId: String, preferred: AudioNarrator?): AudioNarrator? {
        val narrators = narrators(versionId)
        return preferred?.takeIf { it in narrators } ?: narrators.firstOrNull()
    }

    /** Whether [versionId]'s recording reads [bookId] [chapter] as the app shows it: false for a
     *  version without audio, a chapter outside the 66 books, or one of Luther 1912's chapters
     *  that the recording splits differently ([LutherChapterBreaks], #537). */
    fun isRecorded(versionId: String, bookId: Int, chapter: Int): Boolean {
        val recordings = recordingsByVersion[versionId] ?: return false
        if (UsfmBookCodes.code(bookId) == null) return false
        return chapter in 1..BibleBooks.getChapterCount(bookId) && recordings.records(bookId, chapter)
    }

    /** True only for a real chapter of a version with audio whose recording doesn't read it as
     *  the app shows it (#537): the one case the player says "not recorded" instead of nothing. */
    fun isUnrecorded(versionId: String, bookId: Int, chapter: Int): Boolean {
        val recordings = recordingsByVersion[versionId] ?: return false
        if (UsfmBookCodes.code(bookId) == null || chapter !in 1..BibleBooks.getChapterCount(bookId)) return false
        return !recordings.records(bookId, chapter)
    }

    /** The MP3's address, or null for a chapter that isn't recorded ([isRecorded]) or a narrator
     *  who didn't read that version. */
    fun url(item: ChapterAudioItem): String? {
        val recordings = recordingsByVersion[item.versionId] ?: return null
        if (item.narrator !in recordings.narrators) return null
        if (!isRecorded(item.versionId, item.bookId, item.chapter)) return null
        if (EsvBible.isEsv(item.versionId)) {
            return "${HttpClientProvider.BASE_URL}$ESV_AUDIO_PATH/${item.bookId}/${item.chapter}"
        }
        val code = UsfmBookCodes.code(item.bookId) ?: return null
        return "$BASE_URL/${recordings.source}/$code/${item.chapter}/audio/${item.narrator.file}.mp3"
    }

    /** The chapter after [item]'s, by the same narrator, or null after Revelation 22. Every
     *  recording has the usual 1,189 chapters, so BibleBooks' counts hold. It may be one that
     *  isn't recorded ([url] null): the player then stops before it and says so (#537), rather
     *  than jumping past it. */
    fun next(item: ChapterAudioItem): ChapterAudioItem? = when {
        item.chapter < BibleBooks.getChapterCount(item.bookId) -> item.copy(chapter = item.chapter + 1)
        item.bookId < BibleBooks.allBooks.size -> item.copy(bookId = item.bookId + 1, chapter = 1)
        else -> null
    }

    /** The chapter to queue after [item]: [next], unless that one isn't recorded (#537). */
    fun playableNext(item: ChapterAudioItem): ChapterAudioItem? = next(item)?.takeIf { url(it) != null }

    /** The chapter after [item] when it isn't recorded, where listening through a book stops
     *  (#537) and the player says so; null when the next one plays, or after Revelation 22. */
    fun unrecordedNext(item: ChapterAudioItem): ChapterAudioItem? = next(item)?.takeIf { url(it) == null }

    fun parseMediaId(mediaId: String?): ChapterAudioItem? {
        val parts = mediaId?.split(':')?.takeIf { it.size == 4 } ?: return null
        val bookId = parts[1].toIntOrNull() ?: return null
        val chapter = parts[2].toIntOrNull() ?: return null
        val narrator = AudioNarrator.byId(parts[3]) ?: return null
        return ChapterAudioItem(parts[0], bookId, chapter, narrator).takeIf { url(it) != null }
    }

    /** Wordproject's site and its audio app, which its copyright page asks apps to link to
     *  instead of streaming from its servers. Checked 2026-12-22. */
    const val WORDPROJECT_URL = "https://www.wordproject.org/"
    const val WORDPROJECT_APP_ID = "com.WordProject.HolyBible"

    /** The speeds the player offers. */
    val speeds: List<Float> = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
}
