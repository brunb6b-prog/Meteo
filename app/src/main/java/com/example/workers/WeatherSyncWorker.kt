package com.example.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.AtmosDatabase
import com.example.data.local.AtmosPreferencesStore
import com.example.data.repository.WeatherRepository
import com.example.domain.model.AlertSeverity
import com.example.domain.model.ExtremeRiskEvaluator
import com.example.domain.model.PreventiveAlertEvaluator
import com.example.domain.model.RainSoonEvaluator
import com.example.domain.model.WeatherSnapshot
import com.example.notifications.AtmosNotifier
import com.example.widget.AtmosWidgetUpdater
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Resilient background weather & safety refresh powered by WorkManager.
 * - Uses only saved cities — never accesses GPS in the background.
 * - Checks official INMET/NWS EXTREME alerts independently even if Open-Meteo is temporarily down.
 * - Also checks up to 4 additional saved cities for official EXTREME warnings.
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

        val thresholds = prefs.alertThresholds
        val nowMs = System.currentTimeMillis()
        val canNotify = thresholds.notificationsEnabled && notifier.hasNotificationPermission()

        val location = repository.ensureDefaultLocation()
        val fetchResult = repository.fetchWeather(location, prefs.forecastModel, forceRefresh = true)
        val snapshot = fetchResult.getOrNull()?.snapshot

        // Always check official extreme alerts for primary location even if Open-Meteo fails
        var sentCriticalThisRun = false
        if (canNotify) {
            val primaryOfficialAlerts = runCatching {
                repository.fetchOfficialAlerts(location, forceRefresh = true).alerts
            }.getOrDefault(emptyList())

            sentCriticalThisRun = dispatchOfficialExtremeIfAny(
                prefsStore = prefsStore,
                notifier = notifier,
                snapshot = snapshot,
                location = location,
                officialAlerts = primaryOfficialAlerts,
                nowMs = nowMs
            )

            // Also monitor saved secondary cities (up to 4) for official EXTREME life-safety alerts
            if (!sentCriticalThisRun) {
                val secondaryLocations = runCatching {
                    dao.getSavedLocations()
                        .filter { it.id != location.id }
                        .take(4)
                        .map { entity ->
                            com.example.domain.model.WeatherLocation(
                                id = entity.id,
                                name = entity.name,
                                region = entity.region,
                                country = entity.country,
                                countryCode = entity.countryCode,
                                latitude = entity.latitude,
                                longitude = entity.longitude,
                                timezone = entity.timezone,
                                isFromGps = entity.isFromGps
                            )
                        }
                }.getOrDefault(emptyList())

                for (secondary in secondaryLocations) {
                    val alerts = runCatching {
                        repository.fetchOfficialAlerts(secondary, forceRefresh = false).alerts
                    }.getOrDefault(emptyList())
                    val sent = dispatchOfficialExtremeIfAny(
                        prefsStore = prefsStore,
                        notifier = notifier,
                        snapshot = null,
                        location = secondary,
                        officialAlerts = alerts,
                        nowMs = nowMs
                    )
                    if (sent) {
                        sentCriticalThisRun = true
                        break
                    }
                }
            }
        }

        if (snapshot == null) {
            if (isMorningTrigger && canNotify && thresholds.dailySummaryEnabled) {
                WeatherSyncScheduler.scheduleNextMorningSummary(applicationContext, thresholds.morningSummaryHour)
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
            enabled = thresholds.ongoingLiveEnabled
        )

        if (canNotify) {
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
            if (thresholds.rainSoonEnabled && !sentCriticalThisRun) {
                val lastRainSoonMs = prefsStore.getLastRainSoonNotifiedMs()
                if (nowMs - lastRainSoonMs >= RainSoonEvaluator.COOLDOWN_MS) {
                    val notice = RainSoonEvaluator.evaluate(snapshot)
                    if (notice != null && notifier.notifyRainSoon(notice)) {
                        prefsStore.markRainSoonNotified(nowMs)
                    }
                }
            }

            // 3. High/extreme preventive alerts (3h cooldown per alert type)
            if (!sentCriticalThisRun) {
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
        }

        // Reschedule next day's morning summary if this run was triggered by the daily morning task
        if (isMorningTrigger && canNotify && thresholds.dailySummaryEnabled) {
            WeatherSyncScheduler.scheduleNextMorningSummary(applicationContext, thresholds.morningSummaryHour)
        }

        runCatching { repository.pruneOrphanCaches() }
        return Result.success()
    }

    private suspend fun dispatchOfficialExtremeIfAny(
        prefsStore: AtmosPreferencesStore,
        notifier: AtmosNotifier,
        snapshot: WeatherSnapshot?,
        location: com.example.domain.model.WeatherLocation,
        officialAlerts: List<com.example.domain.model.OfficialAlert>,
        nowMs: Long
    ): Boolean {
        val evalSnapshot = snapshot ?: WeatherSnapshot(
            locationKey = com.example.core.security.WeatherSecurityValidator.locationKey(
                location.latitude,
                location.longitude
            ),
            location = location,
            current = com.example.domain.model.CurrentConditions(
                temperatureC = 0.0, feelsLikeC = 0.0, humidityPercent = 50,
                precipitationMm = 0.0, weatherCode = 0, cloudCoverPercent = 0,
                pressureHpa = 1013.0, windSpeedKmh = 0.0, windGustsKmh = 0.0,
                windDirectionDeg = 0, isDay = true
            ),
            hourly = emptyList(),
            daily = emptyList(),
            airQuality = null,
            fetchedAtEpochMs = nowMs
        )
        val assessment = ExtremeRiskEvaluator.evaluate(evalSnapshot, officialAlerts) ?: return false
        val (lastCriticalKey, lastCriticalMs) = prefsStore.getLastCriticalNotification()
        val shouldNotify = assessment.dedupeKey != lastCriticalKey ||
            nowMs - lastCriticalMs >= ExtremeRiskEvaluator.COOLDOWN_MS
        if (shouldNotify && notifier.notifyCriticalExtremeRisk(assessment)) {
            prefsStore.markCriticalNotified(assessment.dedupeKey, nowMs)
            return true
        }
        return false
    }

    companion object {
        const val KEY_MORNING_SUMMARY_TRIGGER = "morning_summary_trigger"
    }
}
