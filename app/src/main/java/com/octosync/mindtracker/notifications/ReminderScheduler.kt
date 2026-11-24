package com.octosync.mindtracker.notifications

import android.content.Context
import androidx.core.content.edit
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.octosync.mindtracker.MoodReminderWorker
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    // Same unique name as v1 so the old request is replaced, not duplicated
    private const val WORK_NAME = "DailyMoodReminder"
    private const val PREFS = "reminder_schedule"
    private const val KEY_SIGNATURE = "signature"

    /**
     * Schedules the daily reminder. Re-enqueues only when the time actually changed: the
     * Application also starts when WorkManager runs the worker, and re-enqueueing then would
     * cancel the reminder that is about to fire.
     */
    fun schedule(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val workManager = WorkManager.getInstance(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            prefs.edit { remove(KEY_SIGNATURE) }
            return
        }

        val signature = "v2:$hour:$minute"
        val policy = if (prefs.getString(KEY_SIGNATURE, null) == signature) {
            ExistingPeriodicWorkPolicy.KEEP
        } else {
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
        }

        val request = PeriodicWorkRequestBuilder<MoodReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayUntil(hour, minute), TimeUnit.MILLISECONDS)
            .addTag("daily_mood_tag")
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, policy, request)
        prefs.edit { putString(KEY_SIGNATURE, signature) }
    }

    private fun delayUntil(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_MONTH, 1)
        }
        return target.timeInMillis - now.timeInMillis
    }
}
