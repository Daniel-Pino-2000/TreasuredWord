package com.application.bibleapp.data.local

import android.content.Context
import com.application.bibleapp.data.model.Commentary
import com.application.bibleapp.data.repository.BibleRepository

/** Whose notes the reader last chose, in the study sheet's tabs or About this book's menu (#595); a fake stands in for it in tests. */
interface StudySourceChoice {
    /** Null for Tyndale's notes, the default. */
    fun load(): Commentary?
    fun save(commentary: Commentary?)
}

/** Kept with the other reading settings in bible_prefs.xml, so it's in the phone's backup like them. */
class StudySourceStore(context: Context) : StudySourceChoice {

    private val prefs = context.applicationContext.getSharedPreferences(BibleRepository.PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): Commentary? = Commentary.fromApiId(prefs.getString(KEY_STUDY_COMMENTARY, null))

    override fun save(commentary: Commentary?) {
        prefs.edit().putString(KEY_STUDY_COMMENTARY, commentary?.apiId).apply()
    }

    private companion object {
        const val KEY_STUDY_COMMENTARY = "study_commentary"
    }
}
