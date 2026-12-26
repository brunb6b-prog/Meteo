package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/**
 * Expanded 4x2 home-screen widget displaying current weather plus the next 4 hourly forecast slots.
 */
class AtmosHourlyWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            AtmosWidgetUpdater.updateHourlyWidget(context, appWidgetManager, widgetId)
        }
    }
}
