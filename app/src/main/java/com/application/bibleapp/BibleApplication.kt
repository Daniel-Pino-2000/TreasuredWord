package com.application.bibleapp

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.application.bibleapp.data.remote.HttpClientProvider
import com.application.bibleapp.worker.DailyVerseScheduler
import com.application.bibleapp.worker.SyncScheduler
import android.content.Context
import com.application.bibleapp.utils.AppLanguage

/**
 * Runs the app-startup jobs the daily-verse feature and highlight/note/reading-progress sync
 * (Phase E) need:
 * - Create the notification channels (a no-op pre-API 26, required from O onward before
 *   any notification can show).
 * - [ensureDailyVerseJobsScheduled] re-arms the fetch job and, if enabled, the
 *   reminder notification job — see its doc for why this needs to run here (every
 *   normal process start) *and* from [com.application.bibleapp.receiver.BootCompletedReceiver]
 *   (so it also happens after a reboot the user hasn't opened the app since).
 * - [SyncScheduler.schedulePeriodicSync]/[SyncScheduler.triggerImmediateSync] re-arm and kick off
 *   [com.application.bibleapp.worker.SyncWorker] — a no-op while signed out.
 */
class BibleApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // Must happen before anything touches HttpClientProvider.client — it reads this at
        // client-creation time to wire up encrypted token storage for the backend's auth.
        HttpClientProvider.init(this)
        createNotificationChannels(AppLanguage.localizedContext(this))
        ensureDailyVerseJobsScheduled(this)
        SyncScheduler.schedulePeriodicSync(this)
        // A no-op if signed out (SyncWorker checks first thing) — otherwise syncs promptly on
        // launch instead of waiting up to 12 hours for the periodic job's next run (#305).
        SyncScheduler.triggerImmediateSync(this)
    }
}

/** Creates the notification channels, or renames them (their names show in the system's
 *  notification settings) — [context] decides the language. Safe to call repeatedly; the user's
 *  own channel settings stay. The Memorize reminder has its own (#464), so it can be turned off
 *  apart from the daily verse. */
fun createNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(
            DailyVerseScheduler.NOTIFICATION_CHANNEL_ID,
            context.getString(R.string.notification_channel_daily_verse),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_daily_verse_description)
        }
    )
    manager.createNotificationChannel(
        NotificationChannel(
            DailyVerseScheduler.MEMORIZE_CHANNEL_ID,
            context.getString(R.string.notification_channel_memorize),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_memorize_description)
        }
    )
}
