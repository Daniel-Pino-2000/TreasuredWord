package com.application.bibleapp.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Schedules the background jobs (the daily verse fetch, its reminder, and the Memorize reminder,
 * #464) as self-rescheduling one-time work requests anchored
 * to a specific time of day, rather than [androidx.work.PeriodicWorkRequest] — periodic
 * requests can't be pinned to a wall-clock time like "00:05" or "the user's chosen
 * time," only to an interval, and drift over repeated runs. Each worker re-enqueues
 * its own next run when it finishes — see [DailyVerseFetchWorker] and
 * [DailyVerseNotificationWorker].
 *
 * Deliberately WorkManager rather than exact alarms for both jobs: neither needs
 * to-the-minute precision (a devotional notification landing a few minutes late is
 * fine), and avoiding AlarmManager's exact-alarm APIs means no SCHEDULE_EXACT_ALARM
 * special permission, no user trip to system Settings to grant it, and none of the
 * extra Play Store policy scrutiny exact alarms attract.
 */
object DailyVerseScheduler {
    const val NOTIFICATION_CHANNEL_ID = "daily_verse"
    /** Its own channel (#464), so it can be turned off apart from the daily verse in Android's settings. */
    const val MEMORIZE_CHANNEL_ID = "memorize_reminder"

    private const val FETCH_WORK_NAME = "daily_verse_fetch"
    private const val NOTIFICATION_WORK_NAME = "daily_verse_notification"
    private const val MEMORIZE_WORK_NAME = "memorize_reminder"
    private const val TAG = "DailyVerseScheduler"

    // The "is the reminder job stuck?" limits (#493), see reminderJobRepair.
    internal val OVERDUE_GRACE_MILLIS = TimeUnit.MINUTES.toMillis(15)
    internal val CATCH_UP_WINDOW_MILLIS = TimeUnit.HOURS.toMillis(12)
    internal val TIME_MATCH_TOLERANCE_MILLIS = TimeUnit.MINUTES.toMillis(5)

    // A few minutes after midnight, not exactly 00:00 — gives the day boundary a
    // moment to settle, and comfortably precedes the earliest notification time any
    // user would realistically pick. Local midnight, although OurManna switches its verse
    // at about 00:00 UTC (#298): a verse fetched before its switchover that repeats
    // yesterday's is replaced by the curated one (BibleRepository.verseToKeepForToday).
    private const val FETCH_HOUR = 0
    private const val FETCH_MINUTE = 5

    /**
     * Ensures the daily fetch chain is running. [policy] defaults to [ExistingWorkPolicy.KEEP]
     * for the normal "make sure this is set up" call from app startup — that must never
     * cancel a run that's already in flight. The worker itself passes
     * [ExistingWorkPolicy.REPLACE] when re-enqueueing its own next occurrence after
     * finishing, since at that point superseding "this same unique work" is exactly the
     * intent.
     */
    fun scheduleDailyFetch(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
        val request = OneTimeWorkRequestBuilder<DailyVerseFetchWorker>()
            .setInitialDelay(delayUntilNext(FETCH_HOUR, FETCH_MINUTE), TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(FETCH_WORK_NAME, policy, request)
    }

    /**
     * [policy] defaults to REPLACE: used both when the user changes their reminder time
     * in Settings (must supersede the old schedule) and by the worker re-enqueueing
     * itself for tomorrow (same reasoning as [scheduleDailyFetch]'s REPLACE case). The
     * app-startup safety net goes through [ensureNotificationScheduled] instead, which
     * replaces the job only when it's missing or stuck (#493).
     */
    fun scheduleNotification(
        context: Context,
        hour: Int,
        minute: Int,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE,
        runNow: Boolean = false
    ) = scheduleReminder(context, Reminder.DAILY_VERSE, hour, minute, policy, runNow)

    /**
     * The startup safety net for the reminder (#493). KEEP alone trusted WorkManager's word
     * that a job was pending: a job still listed as ENQUEUED but never run (the 1.9 reports)
     * was kept forever, and only turning the reminder off and on replaced it. This reads the
     * job first and replaces it only when [reminderJobRepair] says it's missing or stuck.
     *
     * Asynchronous: the lookup reads WorkManager's database, which must not block
     * Application.onCreate or the boot receiver on the main thread.
     */
    fun ensureNotificationScheduled(context: Context, hour: Int, minute: Int) =
        ensureReminderScheduled(context, Reminder.DAILY_VERSE, hour, minute)

    fun cancelNotification(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(Reminder.DAILY_VERSE.workName)
    }

    /** The Memorize reminder (#464): the same self-rescheduling, self-healing job as the daily
     *  verse's, under its own name. See [scheduleNotification]. */
    fun scheduleMemorizeReminder(
        context: Context,
        hour: Int,
        minute: Int,
        policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE,
        runNow: Boolean = false
    ) = scheduleReminder(context, Reminder.MEMORIZE, hour, minute, policy, runNow)

    /** See [ensureNotificationScheduled]. */
    fun ensureMemorizeReminderScheduled(context: Context, hour: Int, minute: Int) =
        ensureReminderScheduled(context, Reminder.MEMORIZE, hour, minute)

    fun cancelMemorizeReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(Reminder.MEMORIZE.workName)
    }

    /** The two daily reminders: each its own unique work, so one never replaces the other. */
    private enum class Reminder(val workName: String) {
        DAILY_VERSE(NOTIFICATION_WORK_NAME),
        MEMORIZE(MEMORIZE_WORK_NAME)
    }

    private fun scheduleReminder(
        context: Context,
        reminder: Reminder,
        hour: Int,
        minute: Int,
        policy: ExistingWorkPolicy,
        runNow: Boolean
    ) {
        // runNow: a stuck reminder that was due a little while ago runs at once instead of
        // waiting a day (#493); the worker then schedules tomorrow's as usual.
        val delay = if (runNow) 0L else delayUntilNext(hour, minute)
        val builder = when (reminder) {
            Reminder.DAILY_VERSE -> OneTimeWorkRequestBuilder<DailyVerseNotificationWorker>()
            Reminder.MEMORIZE -> OneTimeWorkRequestBuilder<MemorizeReminderWorker>()
        }
        val request = builder.setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(reminder.workName, policy, request)
    }

    private fun ensureReminderScheduled(context: Context, reminder: Reminder, hour: Int, minute: Int) {
        val appContext = context.applicationContext
        val future = WorkManager.getInstance(appContext).getWorkInfosForUniqueWork(reminder.workName)
        future.addListener({
            val jobs = runCatching { future.get() }.getOrElse {
                Log.w(TAG, "Couldn't read the $reminder job; re-arming it with KEEP", it)
                scheduleReminder(appContext, reminder, hour, minute, ExistingWorkPolicy.KEEP, runNow = false)
                return@addListener
            }
            val repair = reminderJobRepair(
                jobs = jobs.map { ReminderJob(it.state, it.nextScheduleTimeMillis) },
                hour = hour,
                minute = minute
            )
            if (repair != ReminderJobRepair.NONE) {
                Log.i(TAG, "$reminder job needs repair: $repair (jobs=${jobs.map { it.state to it.nextScheduleTimeMillis }})")
                scheduleReminder(
                    appContext, reminder, hour, minute, ExistingWorkPolicy.REPLACE,
                    runNow = repair == ReminderJobRepair.RUN_NOW
                )
            }
        }, Runnable::run)
    }

    /** What [ensureNotificationScheduled] should do with the reminder job. */
    internal enum class ReminderJobRepair {
        /** The job is running, or pending at the user's time: leave it alone. */
        NONE,
        /** Missing, finished without a next one, or pending at the wrong time: schedule the next one. */
        SCHEDULE,
        /** Pending but overdue by more than a few minutes, recently: run it now. */
        RUN_NOW
    }

    /** One entry of `getWorkInfosForUniqueWork`, as plain values so the check is unit-testable. */
    internal data class ReminderJob(val state: WorkInfo.State, val nextRunMillis: Long)

    /**
     * The "is the job stuck?" check (#493). [jobs] is everything WorkManager lists under the
     * reminder's unique name. A healthy chain has exactly one ENQUEUED job whose next run is
     * the next [hour]:[minute] (WorkManager computes it as enqueue time + initial delay, so it
     * matches to the second), or a RUNNING one that's about to enqueue tomorrow's.
     *
     * Overdue jobs get [OVERDUE_GRACE_MILLIS] before counting as stuck: one due a moment ago
     * may simply not have been started by the system yet. A stuck job due within the last
     * [CATCH_UP_WINDOW_MILLIS] runs now (after a reboot WorkManager would have run it late
     * too); older than that, today's reminder is skipped and the next one is scheduled.
     */
    internal fun reminderJobRepair(
        jobs: List<ReminderJob>,
        hour: Int,
        minute: Int,
        now: Calendar = Calendar.getInstance()
    ): ReminderJobRepair {
        if (jobs.any { it.state == WorkInfo.State.RUNNING }) return ReminderJobRepair.NONE
        val pending = jobs.filter { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }
        // None pending (never enqueued, cancelled, or a run that ended without enqueuing the next).
        if (pending.size != 1) return ReminderJobRepair.SCHEDULE
        val nextRun = pending.single().nextRunMillis
        val nowMillis = now.timeInMillis
        // WorkManager reports Long.MAX_VALUE when it doesn't know the next run.
        if (nextRun == Long.MAX_VALUE) return ReminderJobRepair.SCHEDULE
        if (nextRun < nowMillis) {
            val overdue = nowMillis - nextRun
            return when {
                overdue <= OVERDUE_GRACE_MILLIS -> ReminderJobRepair.NONE
                overdue <= CATCH_UP_WINDOW_MILLIS -> ReminderJobRepair.RUN_NOW
                else -> ReminderJobRepair.SCHEDULE
            }
        }
        // Pending in the future, but not at the user's time: an old run time (a time zone or
        // clock change, a daylight-saving switch) or one more than a day away.
        val expected = nowMillis + delayUntilNext(hour, minute, now)
        return if (abs(nextRun - expected) > TIME_MATCH_TOLERANCE_MILLIS) {
            ReminderJobRepair.SCHEDULE
        } else {
            ReminderJobRepair.NONE
        }
    }

    /**
     * Milliseconds from [now] until the next occurrence of [hour]:[minute] in the
     * device's current time zone. Recomputed fresh on every call from the current wall
     * clock rather than ever storing an absolute instant, so this stays correct across
     * DST transitions and time zone changes with no special-casing needed.
     *
     * Cloning [now] (rather than a fresh `Calendar.getInstance()`) for the target
     * instant keeps it in the exact same time zone as [now]. Comparing with
     * `<=`, not "before," matters: if [now] landed exactly on [hour]:[minute] to the
     * millisecond, "before" would be false and this would return a delay of 0 —
     * rescheduling a self-repeating worker to run again immediately instead of
     * tomorrow.
     */
    internal fun delayUntilNext(hour: Int, minute: Int, now: Calendar = Calendar.getInstance()): Long {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (next.timeInMillis <= now.timeInMillis) next.add(Calendar.DAY_OF_YEAR, 1)
        return next.timeInMillis - now.timeInMillis
    }
}
