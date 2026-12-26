package com.example.workers

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.domain.model.UserPreferences
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Schedules battery-friendly periodic background sync and optional daily morning summary
 * using WorkManager (zero exact-alarm permissions, zero background location access).
 */
object WeatherSyncScheduler {
    private const val PERIODIC_SYNC_WORK = "atmos_periodic_weather_sync"
    private const val MORNING_SUMMARY_WORK = "atmos_morning_summary_sync"

    fun syncSchedules(context: Context, prefs: UserPreferences) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        if (prefs.backgroundSyncEnabled) {
            val periodic = PeriodicWorkRequestBuilder<WeatherSyncWorker>(
                30, TimeUnit.MINUTES,
                10, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniquePeriodicWork(
                PERIODIC_SYNC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                periodic
            )
        } else {
            workManager.cancelUniqueWork(PERIODIC_SYNC_WORK)
        }

        if (prefs.alertThresholds.notificationsEnabled && prefs.alertThresholds.dailySummaryEnabled) {
            scheduleNextMorningSummary(context, prefs.alertThresholds.morningSummaryHour)
        } else {
            workManager.cancelUniqueWork(MORNING_SUMMARY_WORK)
        }
    }

    fun scheduleNextMorningSummary(context: Context, hourOfDay: Int) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        val safeHour = hourOfDay.coerceIn(5, 11)
        val delayMs = computeDelayUntilNextHourMs(safeHour)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<WeatherSyncWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setInputData(workDataOf(WeatherSyncWorker.KEY_MORNING_SUMMARY_TRIGGER to true))
            .build()

        workManager.enqueueUniqueWork(
            MORNING_SUMMARY_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    internal fun computeDelayUntilNextHourMs(hourOfDay: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMs }
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 60_000L) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}
