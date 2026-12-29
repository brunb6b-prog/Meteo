package com.example.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.AtmosDatabase
import com.example.data.local.AtmosPreferencesStore
import com.example.data.repository.WeatherRepository
import com.example.domain.model.AlertSeverity
import com.example.domain.model.PreventiveAlertEvaluator
import com.example.domain.model.RainSoonEvaluator
import com.example.notifications.AtmosNotifier
import com.example.widget.AtmosWidgetUpdater
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Lightweight background weather refresh powered by WorkManager.
 * Uses only the user's saved primary city — never accesses GPS in the background.
 */
class WeatherSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val isMorningTrigger = inputData.getBoolean(KEY_MORNING_SUMMARY_TRIGGER, false)
        val prefsStore = AtmosPreferencesStore(applicationContext)
        val prefs = prefsStore.preferencesFlow.first()
        val dao = AtmosDatabase.getInstance(applicationContext).atmosDao()
        val repository = WeatherRepository(dao)
        val notifier = AtmosNotifier(applicationContext)

        val location = repository.ensureDefaultLocation()
        val fetchResult = repository.fetchWeather(location, prefs.forecastModel, forceRefresh = true)
        repository.pruneOrphanCaches()
        val snapshot = fetchResult.getOrNull()?.snapshot

        if (snapshot == null) {
            if (isMorningTrigger && prefs.alertThresholds.notificationsEnabled && prefs.alertThresholds.dailySummaryEnabled) {
                WeatherSyncScheduler.scheduleNextMorningSummary(applicationContext, prefs.alertThresholds.morningSummaryHour)
            }
            return if (runAttemptCount < 2) Result.retry() else Result.success()
        }

        // Refresh both compact and hourly widgets with the latest snapshot and translucency setting
        runCatching {
            AtmosWidgetUpdater.saveSnapshotAndRefreshAll(
                context = applicationContext,
                snapshot = snapshot,
                tempUnit = prefs.temperatureUnit,
                translucent = prefs.translucentWidgets
            )
        }

        // Keep ongoing notification bar fresh if active
        notifier.updateOngoingLiveNotification(
            snapshot = snapshot,
            tempUnit = prefs.temperatureUnit,
            enabled = prefs.alertThresholds.ongoingLiveEnabled
        )

        val thresholds = prefs.alertThresholds
        val nowMs = System.currentTimeMillis()
        if (thresholds.notificationsEnabled && notifier.hasNotificationPermission()) {
            // 1. Morning summary (once per day around the chosen hour)
            if (thresholds.dailySummaryEnabled) {
                val cal = Calendar.getInstance()
                val currentHour = cal.get(Calendar.HOUR_OF_DAY)
                val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(nowMs))
                val lastSentDate = prefsStore.getLastMorningSummaryDate()
                val inMorningWindow = isMorningTrigger ||
                    (currentHour >= thresholds.morningSummaryHour && currentHour <= thresholds.morningSummaryHour + 3)

                if (inMorningWindow && lastSentDate != todayIso) {
                    if (notifier.showDailyWeatherNotification(snapshot, prefs.temperatureUnit)) {
                        prefsStore.markMorningSummarySent(todayIso)
                    }
                }
            }

            // 2. Discreet "rain arriving soon" notice (60–90 min lookahead, 3h cooldown)
            if (thresholds.rainSoonEnabled) {
                val lastRainSoonMs = prefsStore.getLastRainSoonNotifiedMs()
                if (nowMs - lastRainSoonMs >= RainSoonEvaluator.COOLDOWN_MS) {
                    val notice = RainSoonEvaluator.evaluate(snapshot)
                    if (notice != null && notifier.notifyRainSoon(notice)) {
                        prefsStore.markRainSoonNotified(nowMs)
                    }
                }
            }

            // 3. High/extreme preventive alerts (3h cooldown per alert type)
            val alerts = PreventiveAlertEvaluator.evaluate(snapshot, thresholds)
            val topAlert = alerts.firstOrNull {
                it.severity == AlertSeverity.HIGH || it.severity == AlertSeverity.EXTREME
            }
            if (topAlert != null) {
                val key = "${snapshot.locationKey}_${topAlert.type.name}_${topAlert.severity.name}"
                val (lastKey, lastMs) = prefsStore.getLastPreventiveNotification()
                if (key != lastKey || nowMs - lastMs >= RainSoonEvaluator.COOLDOWN_MS) {
                    if (notifier.notifyPreventiveAlert(snapshot.location.name, topAlert)) {
                        prefsStore.markPreventiveNotified(key, nowMs)
                    }
                }
            }
        }

        // Reschedule next day's morning summary if this run was triggered by the daily morning task
        if (isMorningTrigger && thresholds.notificationsEnabled && thresholds.dailySummaryEnabled) {
            WeatherSyncScheduler.scheduleNextMorningSummary(applicationContext, thresholds.morningSummaryHour)
        }

        return Result.success()
    }

    companion object {
        const val KEY_MORNING_SUMMARY_TRIGGER = "morning_summary_trigger"
    }
}
