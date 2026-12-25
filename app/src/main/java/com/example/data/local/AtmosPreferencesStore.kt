package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AlertThresholds
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.atmosDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "atmos_user_prefs"
)

class AtmosPreferencesStore(private val context: Context) {

    private object Keys {
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val WIND_UNIT = stringPreferencesKey("wind_unit")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val RAIN_ENABLED = booleanPreferencesKey("rain_alert_enabled")
        val STORM_ENABLED = booleanPreferencesKey("storm_alert_enabled")
        val HEAT_UV_ENABLED = booleanPreferencesKey("heat_uv_alert_enabled")
        val WIND_ENABLED = booleanPreferencesKey("wind_alert_enabled")
        val RAIN_THRESHOLD_MM = floatPreferencesKey("rain_threshold_mm")
        val WIND_THRESHOLD_KMH = floatPreferencesKey("wind_threshold_kmh")
        val SELECTED_LOCATION_ID = stringPreferencesKey("selected_location_id")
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

            UserPreferences(
                temperatureUnit = tempUnit,
                windUnit = windUnit,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                alertThresholds = AlertThresholds(
                    notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
                    rainEnabled = prefs[Keys.RAIN_ENABLED] ?: true,
                    stormEnabled = prefs[Keys.STORM_ENABLED] ?: true,
                    heatUvEnabled = prefs[Keys.HEAT_UV_ENABLED] ?: true,
                    windEnabled = prefs[Keys.WIND_ENABLED] ?: true,
                    rainHourlyMmThreshold = (prefs[Keys.RAIN_THRESHOLD_MM] ?: 8f).coerceIn(4f, 30f),
                    windGustKmhThreshold = (prefs[Keys.WIND_THRESHOLD_KMH] ?: 50f).coerceIn(30f, 100f)
                ),
                selectedLocationId = prefs[Keys.SELECTED_LOCATION_ID]
            )
        }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.atmosDataStore.edit { it[Keys.TEMP_UNIT] = unit.name }
    }

    suspend fun setWindUnit(unit: WindUnit) {
        context.atmosDataStore.edit { it[Keys.WIND_UNIT] = unit.name }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.atmosDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setSelectedLocationId(id: String) {
        context.atmosDataStore.edit { it[Keys.SELECTED_LOCATION_ID] = id }
    }

    suspend fun updateAlertThresholds(thresholds: AlertThresholds) {
        context.atmosDataStore.edit {
            it[Keys.NOTIFICATIONS_ENABLED] = thresholds.notificationsEnabled
            it[Keys.RAIN_ENABLED] = thresholds.rainEnabled
            it[Keys.STORM_ENABLED] = thresholds.stormEnabled
            it[Keys.HEAT_UV_ENABLED] = thresholds.heatUvEnabled
            it[Keys.WIND_ENABLED] = thresholds.windEnabled
            it[Keys.RAIN_THRESHOLD_MM] = thresholds.rainHourlyMmThreshold.coerceIn(4f, 30f)
            it[Keys.WIND_THRESHOLD_KMH] = thresholds.windGustKmhThreshold.coerceIn(30f, 100f)
        }
    }
}
