package com.application.bibleapp.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.application.bibleapp.MainActivity
import com.application.bibleapp.R
import com.application.bibleapp.data.model.DEFAULT_VERSION
import com.application.bibleapp.data.model.MemorizeReminder
import com.application.bibleapp.data.model.memorizeReminderFor
import com.application.bibleapp.data.model.pickDailyMemoryVerse
import com.application.bibleapp.data.model.practiceDayKey
import com.application.bibleapp.data.remote.HelloAoBibleDataSource
import com.application.bibleapp.data.remote.OurMannaBibleDataSource
import com.application.bibleapp.data.repository.BibleRepository
import com.application.bibleapp.data.repository.dailyVerseDateKey
import com.application.bibleapp.utils.AppLanguage
import com.application.bibleapp.utils.bookNameInVersion
import com.application.bibleapp.utils.formatVerseRefs
import com.application.bibleapp.widget.EXTRA_PRACTICE_DAILY_VERSE

/** The Memorize reminder's notification id (#464). */
internal const val MEMORIZE_REMINDER_NOTIFICATION_ID = 1003

/**
 * The Memorize reminder (#464). Runs at the person's chosen time (7 pm by default, see
 * [DailyVerseScheduler.scheduleMemorizeReminder]) and posts one notification naming today's
 * verse to memorize (#502) when it's due and nothing was practiced today
 * ([memorizeReminderFor]). Reads only the phone's own data; no network.
 */
class MemorizeReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = BibleRepository(
            context = applicationContext,
            remote = HelloAoBibleDataSource(),
            daily = OurMannaBibleDataSource()
        )
        if (!repository.isMemorizeReminderEnabled()) return Result.success()
        // Post first, reschedule last: rescheduling REPLACEs this same unique work, which would
        // cancel this run (see DailyVerseNotificationWorker).
        runCatching { postIfDue(repository) }.onFailure { Log.w(TAG, "Memorize reminder failed", it) }
        val time = repository.loadMemorizeReminderTime()
        DailyVerseScheduler.scheduleMemorizeReminder(applicationContext, time.hour, time.minute)
        return Result.success()
    }

    private suspend fun postIfDue(repository: BibleRepository) {
        if (ActivityCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS revoked after the reminder was enabled — skipping")
            return
        }
        val now = System.currentTimeMillis()
        val verses = repository.getAllActiveMemoryVerses()
        // Today's verse to memorize, picked here first if the app and widget haven't yet today,
        // and saved, so the practice the tap opens starts on the passage the notification named.
        val stored = repository.loadDailyMemoryPick()
        val today = dailyVerseDateKey()
        val pick = pickDailyMemoryVerse(verses, today, stored, now)
        if (pick != null && pick != stored) repository.saveDailyMemoryPick(pick)
        val reminder = memorizeReminderFor(verses, pick, today, repository.loadPracticeDays(), practiceDayKey(), now)
            ?: return
        post(reminder, referenceOf(reminder, repository))
    }

    /** "Psalm 119:105" in the translation it was added in, or in English when that one's gone. */
    private suspend fun referenceOf(reminder: MemorizeReminder, repository: BibleRepository): String {
        val verse = reminder.verse
        val versionId = verse.versionId.takeIf {
            it == DEFAULT_VERSION.id || runCatching { repository.isVersionDownloaded(it) }.getOrDefault(false)
        } ?: DEFAULT_VERSION.id
        val bookNames = runCatching { repository.getBookNames(versionId) }.getOrDefault(emptyMap())
        return formatVerseRefs(verse.verses, { bookNameInVersion(versionId, it, mapOf(versionId to bookNames)) }) { ref, _ -> ref }
    }

    private fun post(reminder: MemorizeReminder, reference: String) {
        // Workers run without an activity, so below Android 13 the app language is applied here.
        val localized = AppLanguage.localizedContext(applicationContext)
        // Like the Memorize widget's Practice (#463): the daily feed, today's verse first.
        val practice = Intent(applicationContext, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(EXTRA_PRACTICE_DAILY_VERSE, true)
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            MEMORIZE_REMINDER_NOTIFICATION_ID,
            practice,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (reminder.streakDays > 0) {
            localized.resources.getQuantityString(R.plurals.memorize_reminder_streak, reminder.streakDays, reminder.streakDays)
        } else {
            localized.getString(R.string.memorize_reminder_text)
        }
        val notification = NotificationCompat.Builder(applicationContext, DailyVerseScheduler.MEMORIZE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_daily_verse)
            .setColor(BRAND_COLOR)
            .setContentTitle(localized.getString(R.string.memorize_reminder_title, reference))
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT) // channel importance governs API 26+
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        // Checked again right here (lint's MissingPermission wants it beside notify).
        if (ActivityCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(applicationContext).notify(MEMORIZE_REMINDER_NOTIFICATION_ID, notification)
        }
    }

    private companion object {
        const val TAG = "MemorizeReminderWorker"
        // The daily verse notification's brand color (ui/theme's LightPrimary).
        const val BRAND_COLOR = 0xFFA6743A.toInt()
    }
}
