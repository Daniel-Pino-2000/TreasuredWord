package com.application.bibleapp.worker

import androidx.work.WorkInfo.State
import com.application.bibleapp.worker.DailyVerseScheduler.ReminderJob
import com.application.bibleapp.worker.DailyVerseScheduler.ReminderJobRepair
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** The "is the reminder job stuck?" check behind the startup safety net (#493). */
class ReminderJobRepairTest {

    // A fixed zone, so the daylight-saving case below is the same on every machine.
    private val zone = TimeZone.getTimeZone("America/New_York")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Calendar =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }

    // 2026-06-10 07:00, with the reminder set for 08:00.
    private val now = at(2026, Calendar.JUNE, 10, 7, 0)
    private val todayAt8 = at(2026, Calendar.JUNE, 10, 8, 0).timeInMillis

    private fun repair(vararg jobs: ReminderJob, now: Calendar = this.now) =
        DailyVerseScheduler.reminderJobRepair(jobs.toList(), hour = 8, minute = 0, now = now)

    private fun hours(h: Long) = TimeUnit.HOURS.toMillis(h)
    private fun minutes(m: Long) = TimeUnit.MINUTES.toMillis(m)

    @Test
    fun `healthy job at the user's next time is left alone`() {
        assertEquals(ReminderJobRepair.NONE, repair(ReminderJob(State.ENQUEUED, todayAt8)))
    }

    @Test
    fun `running job is left alone, it enqueues tomorrow's itself`() {
        assertEquals(ReminderJobRepair.NONE, repair(ReminderJob(State.RUNNING, todayAt8)))
    }

    @Test
    fun `no job at all is scheduled`() {
        assertEquals(ReminderJobRepair.SCHEDULE, repair())
    }

    @Test
    fun `a chain that ended without a next job is scheduled`() {
        assertEquals(
            ReminderJobRepair.SCHEDULE,
            repair(ReminderJob(State.SUCCEEDED, Long.MAX_VALUE), ReminderJob(State.CANCELLED, Long.MAX_VALUE))
        )
    }

    @Test
    fun `enqueued job whose run time is days in the past is stuck and rescheduled`() {
        // The 1.9 reports: still ENQUEUED, but its run came and went long ago.
        val threeDaysAgo = todayAt8 - TimeUnit.DAYS.toMillis(3)
        assertEquals(ReminderJobRepair.SCHEDULE, repair(ReminderJob(State.ENQUEUED, threeDaysAgo)))
    }

    @Test
    fun `enqueued job overdue by a few minutes gets time to start`() {
        val nowAfter = at(2026, Calendar.JUNE, 10, 8, 10)
        assertEquals(ReminderJobRepair.NONE, repair(ReminderJob(State.ENQUEUED, todayAt8), now = nowAfter))
    }

    @Test
    fun `enqueued job overdue past the grace runs now`() {
        val nowAfter = at(2026, Calendar.JUNE, 10, 9, 0)
        assertEquals(ReminderJobRepair.RUN_NOW, repair(ReminderJob(State.ENQUEUED, todayAt8), now = nowAfter))
    }

    @Test
    fun `grace and catch-up limits are inclusive`() {
        val grace = Calendar.getInstance(zone).apply { timeInMillis = todayAt8 + DailyVerseScheduler.OVERDUE_GRACE_MILLIS }
        assertEquals(ReminderJobRepair.NONE, repair(ReminderJob(State.ENQUEUED, todayAt8), now = grace))
        val window = Calendar.getInstance(zone).apply { timeInMillis = todayAt8 + DailyVerseScheduler.CATCH_UP_WINDOW_MILLIS }
        assertEquals(ReminderJobRepair.RUN_NOW, repair(ReminderJob(State.ENQUEUED, todayAt8), now = window))
        window.timeInMillis += 1
        assertEquals(ReminderJobRepair.SCHEDULE, repair(ReminderJob(State.ENQUEUED, todayAt8), now = window))
    }

    @Test
    fun `job more than a day away is rescheduled`() {
        assertEquals(ReminderJobRepair.SCHEDULE, repair(ReminderJob(State.ENQUEUED, todayAt8 + hours(26))))
    }

    @Test
    fun `job at a different time than the user's is rescheduled`() {
        // e.g. scheduled before a time zone change: due at 10:00 local instead of 08:00.
        assertEquals(ReminderJobRepair.SCHEDULE, repair(ReminderJob(State.ENQUEUED, todayAt8 + hours(2))))
    }

    @Test
    fun `a run time a minute or two off still counts as the user's time`() {
        assertEquals(ReminderJobRepair.NONE, repair(ReminderJob(State.ENQUEUED, todayAt8 + minutes(2))))
    }

    @Test
    fun `unknown next run time is rescheduled`() {
        assertEquals(ReminderJobRepair.SCHEDULE, repair(ReminderJob(State.ENQUEUED, Long.MAX_VALUE)))
    }

    @Test
    fun `two pending jobs under one name are replaced by one`() {
        assertEquals(
            ReminderJobRepair.SCHEDULE,
            repair(ReminderJob(State.ENQUEUED, todayAt8), ReminderJob(State.ENQUEUED, todayAt8))
        )
    }

    @Test
    fun `job scheduled across a daylight-saving switch matches the user's time`() {
        // 2026-03-08 is the spring-forward day in New York: from 09:00 on the 7th, the next
        // 08:00 is 23 hours of wall clock but 22 hours of real time away.
        val saturday = at(2026, Calendar.MARCH, 7, 9, 0)
        val sundayAt8 = at(2026, Calendar.MARCH, 8, 8, 0).timeInMillis
        assertEquals(ReminderJobRepair.NONE, repair(ReminderJob(State.ENQUEUED, sundayAt8), now = saturday))
        // A job still timed to the old offset lands at 09:00 local: rescheduled.
        assertEquals(ReminderJobRepair.SCHEDULE, repair(ReminderJob(State.ENQUEUED, sundayAt8 + hours(1)), now = saturday))
    }
}
