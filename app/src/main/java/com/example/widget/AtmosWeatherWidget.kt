package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherSnapshot

/**
 * Compact native home-screen widget displaying city, icon, condition, temp, min/max, rain, and update time.
 */
class AtmosWeatherWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            AtmosWidgetUpdater.updateCompactWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun saveSnapshotAndRefresh(
            context: Context,
            snapshot: WeatherSnapshot,
            tempUnit: TemperatureUnit,
            translucent: Boolean? = null
        ) {
            AtmosWidgetUpdater.saveSnapshotAndRefreshAll(context, snapshot, tempUnit, translucent)
        }
    }
}
