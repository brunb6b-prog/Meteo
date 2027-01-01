package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import com.example.notifications.WeatherBadgeRenderer
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Coordinates persistence and live refresh for all ATMOS home-screen widgets
 * (compact and 4-hour forecast), including optional translucent glass backdrop.
 */
object AtmosWidgetUpdater {
    private const val PREFS_NAME = "atmos_widget_prefs"
    private const val KEY_CITY = "city"
    private const val KEY_TEMP = "temp"
    private const val KEY_CONDITION = "condition"
    private const val KEY_RANGE = "range"
    private const val KEY_RAIN = "rain"
    private const val KEY_UPDATED = "updated"
    private const val KEY_FETCHED_AT_MS = "fetched_at_ms"
    private const val KEY_RAIN_SOON = "rain_soon"
    private const val KEY_WEATHER_CODE = "weather_code"
    private const val KEY_IS_DAY = "is_day"
    private const val KEY_HOURLY_JSON = "hourly_json"
    private const val KEY_TRANSLUCENT = "translucent"
    const val EXTRA_TARGET_TAB = "com.example.extra.TARGET_TAB"
    const val TARGET_TAB_TODAY = "today"
    private const val STALE_AFTER_MS = 3L * 60L * 60L * 1000L

    fun saveSnapshotAndRefreshAll(
        context: Context,
        snapshot: WeatherSnapshot,
        tempUnit: TemperatureUnit,
        translucent: Boolean? = null
    ) {
        val today = snapshot.daily.firstOrNull()
        val temp = HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, tempUnit)
        val condition = WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)
        val min = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMinC, tempUnit) } ?: "--"
        val max = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMaxC, tempUnit) } ?: "--"
        val rain = snapshot.hourly.take(6).maxOfOrNull { it.precipitationProbability } ?: 0
        val rainSoon = snapshot.minutelyRain.take(6).any { it.precipitationProbability >= 50 || it.precipitationMm >= 0.25 } ||
            snapshot.hourly.drop(1).take(2).any { it.precipitationProbability >= 55 || it.precipitationMm >= 0.5 }
        val updated = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(snapshot.fetchedAtEpochMs))

        val hourlyArray = JSONArray()
        snapshot.hourly.drop(1).take(4).forEach { point ->
            val obj = JSONObject().apply {
                put("hour", point.hourLabel)
                put("temp", HumanSummaryGenerator.formatTemperature(point.temperatureC, tempUnit))
                put("rain", point.precipitationProbability)
                put("code", point.weatherCode)
                put("day", point.isDay)
            }
            hourlyArray.put(obj)
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString(KEY_CITY, snapshot.location.name)
            .putString(KEY_TEMP, temp)
            .putString(KEY_CONDITION, condition)
            .putString(KEY_RANGE, "Mín. $min · Máx. $max")
            .putString(KEY_RAIN, "Chuva $rain%")
            .putString(KEY_UPDATED, "Atual. $updated")
            .putLong(KEY_FETCHED_AT_MS, snapshot.fetchedAtEpochMs)
            .putBoolean(KEY_RAIN_SOON, rainSoon)
            .putInt(KEY_WEATHER_CODE, snapshot.current.weatherCode)
            .putBoolean(KEY_IS_DAY, snapshot.current.isDay)
            .putString(KEY_HOURLY_JSON, hourlyArray.toString())
        if (translucent != null) {
            editor.putBoolean(KEY_TRANSLUCENT, translucent)
        }
        editor.apply()

        refreshAllWidgets(context)
    }

    fun setTranslucentAndRefresh(context: Context, translucent: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_TRANSLUCENT, translucent)
            .apply()
        refreshAllWidgets(context)
    }

    fun refreshAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val compactIds = manager.getAppWidgetIds(ComponentName(context, AtmosWeatherWidget::class.java))
        compactIds.forEach { updateCompactWidget(context, manager, it) }

        val hourlyIds = manager.getAppWidgetIds(ComponentName(context, AtmosHourlyWidget::class.java))
        hourlyIds.forEach { updateHourlyWidget(context, manager, it) }
    }

    data class QuickTileSummary(
        val city: String,
        val temp: String,
        val condition: String,
        val rainSoon: Boolean = false,
        val updatedLabel: String = "",
        val isStale: Boolean = false
    )

    fun readTileSummary(context: Context): QuickTileSummary {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val fetchedAt = prefs.getLong(KEY_FETCHED_AT_MS, 0L)
        val isStale = fetchedAt > 0L && (System.currentTimeMillis() - fetchedAt) > STALE_AFTER_MS
        val updatedLabel = if (fetchedAt > 0L) {
            SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(fetchedAt))
        } else ""
        return QuickTileSummary(
            city = prefs.getString(KEY_CITY, "ATMOS") ?: "ATMOS",
            temp = prefs.getString(KEY_TEMP, "--°") ?: "--°",
            condition = prefs.getString(KEY_CONDITION, "Toque para abrir") ?: "Toque para abrir",
            rainSoon = prefs.getBoolean(KEY_RAIN_SOON, false),
            updatedLabel = updatedLabel,
            isStale = isStale
        )
    }

    private fun launchPendingIntent(context: Context): PendingIntent {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_TAB, TARGET_TAB_TODAY)
        }
        return PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun updateCompactWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val city = prefs.getString(KEY_CITY, "ATMOS") ?: "ATMOS"
        val temp = prefs.getString(KEY_TEMP, "--°") ?: "--°"
        val condition = prefs.getString(KEY_CONDITION, "Toque para atualizar") ?: "Toque para atualizar"
        val range = prefs.getString(KEY_RANGE, "") ?: ""
        val rain = prefs.getString(KEY_RAIN, "") ?: ""
        val updated = prefs.getString(KEY_UPDATED, "") ?: ""
        val fetchedAt = prefs.getLong(KEY_FETCHED_AT_MS, 0L)
        val isStale = fetchedAt > 0L && (System.currentTimeMillis() - fetchedAt) > STALE_AFTER_MS
        val updatedWithFreshness = if (isStale && updated.isNotBlank()) "$updated (antigo)" else updated
        val weatherCode = prefs.getInt(KEY_WEATHER_CODE, 0)
        val isDay = prefs.getBoolean(KEY_IS_DAY, true)
        val translucent = prefs.getBoolean(KEY_TRANSLUCENT, true)

        val bgRes = resolveBackgroundRes(translucent = translucent, isDay = isDay)
        val meta = listOf(range, rain, updatedWithFreshness).filter { it.isNotBlank() }.joinToString(" · ")
        val iconBitmap = WeatherBadgeRenderer.render(
            weatherCode = weatherCode,
            isDay = isDay,
            sizePx = 144,
            withBackdrop = false
        )

        val views = RemoteViews(context.packageName, R.layout.widget_atmos_weather).apply {
            setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            setImageViewBitmap(R.id.widget_icon, iconBitmap)
            setTextViewText(R.id.widget_city, city)
            setTextViewText(R.id.widget_temp, temp)
            setTextViewText(R.id.widget_condition, condition)
            setTextViewText(R.id.widget_meta, meta)
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context))
        }

        runCatching { appWidgetManager.updateAppWidget(appWidgetId, views) }
    }

    fun updateHourlyWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val city = prefs.getString(KEY_CITY, "ATMOS") ?: "ATMOS"
        val temp = prefs.getString(KEY_TEMP, "--°") ?: "--°"
        val condition = prefs.getString(KEY_CONDITION, "Toque para atualizar") ?: "Toque para atualizar"
        val range = prefs.getString(KEY_RANGE, "") ?: ""
        val updated = prefs.getString(KEY_UPDATED, "") ?: ""
        val fetchedAt = prefs.getLong(KEY_FETCHED_AT_MS, 0L)
        val isStale = fetchedAt > 0L && (System.currentTimeMillis() - fetchedAt) > STALE_AFTER_MS
        val updatedWithFreshness = if (isStale && updated.isNotBlank()) "$updated (antigo)" else updated
        val weatherCode = prefs.getInt(KEY_WEATHER_CODE, 0)
        val isDay = prefs.getBoolean(KEY_IS_DAY, true)
        val translucent = prefs.getBoolean(KEY_TRANSLUCENT, true)
        val hourlyRaw = prefs.getString(KEY_HOURLY_JSON, "[]") ?: "[]"

        val bgRes = resolveBackgroundRes(translucent = translucent, isDay = isDay)
        val meta = listOf(range, updatedWithFreshness).filter { it.isNotBlank() }.joinToString(" · ")
        val heroIcon = WeatherBadgeRenderer.render(
            weatherCode = weatherCode,
            isDay = isDay,
            sizePx = 136,
            withBackdrop = false
        )

        val views = RemoteViews(context.packageName, R.layout.widget_atmos_hourly).apply {
            setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            setImageViewBitmap(R.id.widget_hourly_icon, heroIcon)
            setTextViewText(R.id.widget_hourly_city, city)
            setTextViewText(R.id.widget_hourly_temp, temp)
            setTextViewText(R.id.widget_hourly_condition, condition)
            setTextViewText(R.id.widget_hourly_meta, meta)
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context))
        }

        val slotIds = listOf(
            SlotIds(R.id.slot1_hour, R.id.slot1_icon, R.id.slot1_temp, R.id.slot1_rain),
            SlotIds(R.id.slot2_hour, R.id.slot2_icon, R.id.slot2_temp, R.id.slot2_rain),
            SlotIds(R.id.slot3_hour, R.id.slot3_icon, R.id.slot3_temp, R.id.slot3_rain),
            SlotIds(R.id.slot4_hour, R.id.slot4_icon, R.id.slot4_temp, R.id.slot4_rain)
        )

        val array = runCatching { JSONArray(hourlyRaw) }.getOrDefault(JSONArray())
        slotIds.forEachIndexed { idx, ids ->
            val obj = array.optJSONObject(idx)
            if (obj != null) {
                val hour = obj.optString("hour", "--:--")
                val slotTemp = obj.optString("temp", "--°")
                val slotRain = obj.optInt("rain", 0)
                val slotCode = obj.optInt("code", 0)
                val slotDay = obj.optBoolean("day", true)
                val slotIcon = WeatherBadgeRenderer.render(
                    weatherCode = slotCode,
                    isDay = slotDay,
                    sizePx = 72,
                    withBackdrop = false
                )
                views.setTextViewText(ids.hourId, hour)
                views.setImageViewBitmap(ids.iconId, slotIcon)
                views.setTextViewText(ids.tempId, slotTemp)
                views.setTextViewText(ids.rainId, if (slotRain >= 20) "$slotRain%" else "")
            } else {
                views.setTextViewText(ids.hourId, "--:--")
                views.setImageViewBitmap(ids.iconId, null)
                views.setTextViewText(ids.tempId, "--°")
                views.setTextViewText(ids.rainId, "")
            }
        }

        runCatching { appWidgetManager.updateAppWidget(appWidgetId, views) }
    }

    private fun resolveBackgroundRes(translucent: Boolean, isDay: Boolean): Int {
        return when {
            translucent && isDay -> R.drawable.bg_widget_atmos_translucent
            translucent && !isDay -> R.drawable.bg_widget_atmos_night_translucent
            isDay -> R.drawable.bg_widget_atmos
            else -> R.drawable.bg_widget_atmos_night
        }
    }

    private data class SlotIds(
        val hourId: Int,
        val iconId: Int,
        val tempId: Int,
        val rainId: Int
    )
}
