package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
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

/**
 * Lightweight native home-screen widget displaying the latest saved city,
 * temperature, condition, min/max, and short-term rain probability.
 */
class AtmosWeatherWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidgetView(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        private const val PREFS_NAME = "atmos_widget_prefs"
        private const val KEY_CITY = "city"
        private const val KEY_TEMP = "temp"
        private const val KEY_CONDITION = "condition"
        private const val KEY_RANGE = "range"
        private const val KEY_RAIN = "rain"

        fun saveSnapshotAndRefresh(
            context: Context,
            snapshot: WeatherSnapshot,
            tempUnit: TemperatureUnit
        ) {
            val today = snapshot.daily.firstOrNull()
            val temp = HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, tempUnit)
            val condition = WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)
            val min = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMinC, tempUnit) } ?: "--"
            val max = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMaxC, tempUnit) } ?: "--"
            val rain = snapshot.hourly.take(6).maxOfOrNull { it.precipitationProbability } ?: 0

            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_CITY, snapshot.location.name)
                .putString(KEY_TEMP, temp)
                .putString(KEY_CONDITION, condition)
                .putString(KEY_RANGE, "$min ~ $max")
                .putString(KEY_RAIN, "Chuva $rain%")
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AtmosWeatherWidget::class.java))
            ids.forEach { updateWidgetView(context, manager, it) }
        }

        private fun updateWidgetView(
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

            val views = RemoteViews(context.packageName, R.layout.widget_atmos_weather).apply {
                setTextViewText(R.id.widget_city, city)
                setTextViewText(R.id.widget_temp, temp)
                setTextViewText(R.id.widget_condition, condition)
                setTextViewText(
                    R.id.widget_meta,
                    listOf(range, rain).filter { it.isNotBlank() }.joinToString(" · ")
                )
            }

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
