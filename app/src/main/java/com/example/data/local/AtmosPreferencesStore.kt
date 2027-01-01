package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AlertThresholds
import com.example.domain.model.ForecastModel
import com.example.domain.model.PressureUnit
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.VisibilityUnit
import com.example.domain.model.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.atmosDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "atmos_user_prefs"
)

class AtmosPreferencesStore(private val context: Context) {

    private object Keys {
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val WIND_UNIT = stringPreferencesKey("wind_unit")
        val PRESSURE_UNIT = stringPreferencesKey("pressure_unit")
        val VISIBILITY_UNIT = stringPreferencesKey("visibility_unit")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val COMPACT_TODAY_LAYOUT = booleanPreferencesKey("compact_today_layout")
        val BACKGROUND_SYNC_ENABLED = booleanPreferencesKey("background_sync_enabled")
        val DATA_SAVER_ENABLED = booleanPreferencesKey("data_saver_enabled")
        val TRANSLUCENT_WIDGETS = booleanPreferencesKey("translucent_widgets")
        val FORECAST_MODEL = stringPreferencesKey("forecast_model")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_SUMMARY_ENABLED = booleanPreferencesKey("daily_summary_enabled")
        val MORNING_SUMMARY_HOUR = intPreferencesKey("morning_summary_hour")
        val WEEKLY_FORECAST_ENABLED = booleanPreferencesKey("weekly_forecast_enabled")
        val ONGOING_LIVE_ENABLED = booleanPreferencesKey("ongoing_live_enabled")
        val RAIN_SOON_ENABLED = booleanPreferencesKey("rain_soon_enabled")
        val RAIN_ENABLED = booleanPreferencesKey("rain_alert_enabled")
        val STORM_ENABLED = booleanPreferencesKey("storm_alert_enabled")
        val HEAT_UV_ENABLED = booleanPreferencesKey("heat_uv_alert_enabled")
        val WIND_ENABLED = booleanPreferencesKey("wind_alert_enabled")
        val RAIN_THRESHOLD_MM = floatPreferencesKey("rain_threshold_mm")
        val WIND_THRESHOLD_KMH = floatPreferencesKey("wind_threshold_kmh")
        val SELECTED_LOCATION_ID = stringPreferencesKey("selected_location_id")
        val LAST_MORNING_SUMMARY_DATE = stringPreferencesKey("last_morning_summary_date")
        val LAST_RAIN_SOON_NOTIFIED_MS = longPreferencesKey("last_rain_soon_notified_ms")
        val LAST_PREVENTIVE_ALERT_KEY = stringPreferencesKey("last_preventive_alert_key")
        val LAST_PREVENTIVE_NOTIFIED_MS = longPreferencesKey("last_preventive_notified_ms")
        val LAST_CRITICAL_ALERT_KEY = stringPreferencesKey("last_critical_alert_key")
        val LAST_CRITICAL_NOTIFIED_MS = longPreferencesKey("last_critical_notified_ms")
    }

    val preferencesFlow: Flow<UserPreferences> = context.atmosDataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
        .map { prefs ->
            val tempUnit = runCatching {
                TemperatureUnit.valueOf(prefs[Keys.TEMP_UNIT] ?: TemperatureUnit.CELSIUS.name)
            }.getOrDefault(TemperatureUnit.CELSIUS)

            val windUnit = runCatching {
                WindUnit.valueOf(prefs[Keys.WIND_UNIT] ?: WindUnit.KMH.name)
            }.getOrDefault(WindUnit.KMH)

            val pressureUnit = runCatching {
                PressureUnit.valueOf(prefs[Keys.PRESSURE_UNIT] ?: PressureUnit.HPA.name)
            }.getOrDefault(PressureUnit.HPA)

            val visibilityUnit = runCatching {
                VisibilityUnit.valueOf(prefs[Keys.VISIBILITY_UNIT] ?: VisibilityUnit.KM.name)
            }.getOrDefault(VisibilityUnit.KM)

            val forecastModel = runCatching {
                ForecastModel.valueOf(prefs[Keys.FORECAST_MODEL] ?: ForecastModel.AUTO.name)
            }.getOrDefault(ForecastModel.AUTO)

            UserPreferences(
                temperatureUnit = tempUnit,
                windUnit = windUnit,
                pressureUnit = pressureUnit,
                visibilityUnit = visibilityUnit,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                compactTodayLayout = prefs[Keys.COMPACT_TODAY_LAYOUT] ?: false,
                backgroundSyncEnabled = prefs[Keys.BACKGROUND_SYNC_ENABLED] ?: true,
                translucentWidgets = prefs[Keys.TRANSLUCENT_WIDGETS] ?: true,
                forecastModel = forecastModel,
                alertThresholds = AlertThresholds(
                    notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
                    dailySummaryEnabled = prefs[Keys.DAILY_SUMMARY_ENABLED] ?: true,
                    morningSummaryHour = (prefs[Keys.MORNING_SUMMARY_HOUR] ?: 7).coerceIn(5, 11),
                    weeklyForecastEnabled = prefs[Keys.WEEKLY_FORECAST_ENABLED] ?: false,
                    ongoingLiveEnabled = prefs[Keys.ONGOING_LIVE_ENABLED] ?: false,
                    rainSoonEnabled = prefs[Keys.RAIN_SOON_ENABLED] ?: true,
                    rainEnabled = prefs[Keys.RAIN_ENABLED] ?: true,
                    stormEnabled = prefs[Keys.STORM_ENABLED] ?: true,
                    heatUvEnabled = prefs[Keys.HEAT_UV_ENABLED] ?: true,
                    windEnabled = prefs[Keys.WIND_ENABLED] ?: true,
                    rainHourlyMmThreshold = (prefs[Keys.RAIN_THRESHOLD_MM] ?: 8f).coerceIn(4f, 30f),
                    windGustKmhThreshold = (prefs[Keys.WIND_THRESHOLD_KMH] ?: 50f).coerceIn(30f, 100f)
                ),
                selectedLocationId = prefs[Keys.SELECTED_LOCATION_ID],
                dataSaverEnabled = prefs[Keys.DATA_SAVER_ENABLED] ?: false
            )
        }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.atmosDataStore.edit { it[Keys.TEMP_UNIT] = unit.name }
    }

    suspend fun setWindUnit(unit: WindUnit) {
        context.atmosDataStore.edit { it[Keys.WIND_UNIT] = unit.name }
    }

    suspend fun setPressureUnit(unit: PressureUnit) {
        context.atmosDataStore.edit { it[Keys.PRESSURE_UNIT] = unit.name }
    }

    suspend fun setVisibilityUnit(unit: VisibilityUnit) {
        context.atmosDataStore.edit { it[Keys.VISIBILITY_UNIT] = unit.name }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.atmosDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setCompactTodayLayout(enabled: Boolean) {
        context.atmosDataStore.edit { it[Keys.COMPACT_TODAY_LAYOUT] = enabled }
    }

    suspend fun setBackgroundSyncEnabled(enabled: Boolean) {
        context.atmosDataStore.edit { it[Keys.BACKGROUND_SYNC_ENABLED] = enabled }
    }

    suspend fun setDataSaverEnabled(enabled: Boolean) {
        context.atmosDataStore.edit { it[Keys.DATA_SAVER_ENABLED] = enabled }
    }

    suspend fun setTranslucentWidgets(enabled: Boolean) {
        context.atmosDataStore.edit { it[Keys.TRANSLUCENT_WIDGETS] = enabled }
    }

    suspend fun setForecastModel(model: ForecastModel) {
        context.atmosDataStore.edit { it[Keys.FORECAST_MODEL] = model.name }
    }

    suspend fun setSelectedLocationId(id: String) {
        context.atmosDataStore.edit { it[Keys.SELECTED_LOCATION_ID] = id }
    }

    suspend fun updateAlertThresholds(thresholds: AlertThresholds) {
        context.atmosDataStore.edit {
            it[Keys.NOTIFICATIONS_ENABLED] = thresholds.notificationsEnabled
            it[Keys.DAILY_SUMMARY_ENABLED] = thresholds.dailySummaryEnabled
            it[Keys.MORNING_SUMMARY_HOUR] = thresholds.morningSummaryHour.coerceIn(5, 11)
            it[Keys.WEEKLY_FORECAST_ENABLED] = thresholds.weeklyForecastEnabled
            it[Keys.ONGOING_LIVE_ENABLED] = thresholds.ongoingLiveEnabled
            it[Keys.RAIN_SOON_ENABLED] = thresholds.rainSoonEnabled
            it[Keys.RAIN_ENABLED] = thresholds.rainEnabled
            it[Keys.STORM_ENABLED] = thresholds.stormEnabled
            it[Keys.HEAT_UV_ENABLED] = thresholds.heatUvEnabled
            it[Keys.WIND_ENABLED] = thresholds.windEnabled
            it[Keys.RAIN_THRESHOLD_MM] = thresholds.rainHourlyMmThreshold.coerceIn(4f, 30f)
            it[Keys.WIND_THRESHOLD_KMH] = thresholds.windGustKmhThreshold.coerceIn(30f, 100f)
        }
    }

    suspend fun getLastMorningSummaryDate(): String {
        return runCatching { context.atmosDataStore.data.first()[Keys.LAST_MORNING_SUMMARY_DATE].orEmpty() }
            .getOrDefault("")
    }

    suspend fun markMorningSummarySent(dateIso: String) {
        context.atmosDataStore.edit { it[Keys.LAST_MORNING_SUMMARY_DATE] = dateIso }
    }

    suspend fun getLastRainSoonNotifiedMs(): Long {
        return runCatching { context.atmosDataStore.data.first()[Keys.LAST_RAIN_SOON_NOTIFIED_MS] ?: 0L }
            .getOrDefault(0L)
    }

    suspend fun markRainSoonNotified(epochMs: Long) {
        context.atmosDataStore.edit { it[Keys.LAST_RAIN_SOON_NOTIFIED_MS] = epochMs }
    }

    suspend fun getLastPreventiveNotification(): Pair<String, Long> {
        return runCatching {
            val data = context.atmosDataStore.data.first()
            (data[Keys.LAST_PREVENTIVE_ALERT_KEY].orEmpty()) to (data[Keys.LAST_PREVENTIVE_NOTIFIED_MS] ?: 0L)
        }.getOrDefault("" to 0L)
    }

    suspend fun markPreventiveNotified(key: String, epochMs: Long) {
        context.atmosDataStore.edit {
            it[Keys.LAST_PREVENTIVE_ALERT_KEY] = key
            it[Keys.LAST_PREVENTIVE_NOTIFIED_MS] = epochMs
        }
    }

    suspend fun getLastCriticalNotification(): Pair<String, Long> {
        return runCatching {
            val data = context.atmosDataStore.data.first()
            (data[Keys.LAST_CRITICAL_ALERT_KEY].orEmpty()) to (data[Keys.LAST_CRITICAL_NOTIFIED_MS] ?: 0L)
        }.getOrDefault("" to 0L)
    }

    suspend fun markCriticalNotified(key: String, epochMs: Long) {
        context.atmosDataStore.edit {
            it[Keys.LAST_CRITICAL_ALERT_KEY] = key
            it[Keys.LAST_CRITICAL_NOTIFIED_MS] = epochMs
        }
    }
}
