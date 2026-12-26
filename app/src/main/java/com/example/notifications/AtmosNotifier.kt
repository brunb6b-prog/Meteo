package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.PreventiveAlert
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot

/**
 * Clean, glanceable notifications inspired by modern system weather apps:
 * compact title with exact neighborhood/city + temp range ("Cipó-Guaçu, 23°~35°"),
 * clean custom weather bitmap icon, and clear one-line call-to-action.
 */
class AtmosNotifier(private val context: Context) {

    companion object {
        const val CHANNEL_ALERTS_ID = "atmos_alerts"
        const val CHANNEL_DAILY_ID = "atmos_daily_summary"
        const val CHANNEL_LIVE_ID = "atmos_live_bar"
        private const val DAILY_NOTIFICATION_ID = 9001
        private const val LIVE_NOTIFICATION_ID = 9002
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ALERTS_ID,
                    "Alertas de chuva e clima",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Avisos quando há chuva forte, tempestade, vento ou calor elevado."
                    enableVibration(true)
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_DAILY_ID,
                    "Resumo diário do clima",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Temperatura mínima e máxima do dia em formato compacto."
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_LIVE_ID,
                    "Clima em tempo real",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Mantém a temperatura atual discreta na barra de notificações."
                    setShowBadge(false)
                }
            )
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun openAppIntent(requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Compact, clean daily weather card: "Cipó-Guaçu, 23°~35°" / "Toque para ver mais detalhes do clima!"
     */
    fun showDailyWeatherNotification(
        snapshot: WeatherSnapshot,
        tempUnit: TemperatureUnit
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val today = snapshot.daily.firstOrNull()
        val nowTemp = HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, tempUnit)
        val range = if (today != null) {
            "${HumanSummaryGenerator.formatTemperature(today.tempMinC, tempUnit)}~${
                HumanSummaryGenerator.formatTemperature(today.tempMaxC, tempUnit)
            }"
        } else nowTemp
        val condition = WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)
        val title = "${snapshot.location.name}, $range"
        val body = "$condition agora ($nowTemp) · Toque para ver mais informações."

        val iconBitmap = drawCompactWeatherIcon(
            WeatherCodeMapper.toCategory(snapshot.current.weatherCode),
            snapshot.current.isDay
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setLargeIcon(iconBitmap)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent(DAILY_NOTIFICATION_ID))
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(DAILY_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun updateOngoingLiveNotification(
        snapshot: WeatherSnapshot,
        tempUnit: TemperatureUnit,
        enabled: Boolean
    ) {
        val mgr = NotificationManagerCompat.from(context)
        if (!enabled || !hasNotificationPermission()) {
            mgr.cancel(LIVE_NOTIFICATION_ID)
            return
        }
        ensureChannels()
        val today = snapshot.daily.firstOrNull()
        val nowTemp = HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, tempUnit)
        val condition = WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)
        val range = if (today != null) {
            " · ${HumanSummaryGenerator.formatTemperature(today.tempMinC, tempUnit)}~${
                HumanSummaryGenerator.formatTemperature(today.tempMaxC, tempUnit)
            }"
        } else ""
        val iconBitmap = drawCompactWeatherIcon(
            WeatherCodeMapper.toCategory(snapshot.current.weatherCode),
            snapshot.current.isDay
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_LIVE_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setLargeIcon(iconBitmap)
            .setContentTitle("${snapshot.location.name}, $nowTemp$range")
            .setContentText("$condition · Toque para ver mais informações do clima")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent(LIVE_NOTIFICATION_ID))
            .build()

        runCatching { mgr.notify(LIVE_NOTIFICATION_ID, notification) }
    }

    fun notifyPreventiveAlert(locationName: String, alert: PreventiveAlert): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()
        val bodyText = "${alert.metricDetail}. ${alert.guidance}\nAviso preventivo local — acompanhe a Defesa Civil em emergências."
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("$locationName · ${alert.headline}")
            .setContentText(alert.metricDetail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent(alert.id.hashCode()))
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notification)
            true
        }.getOrDefault(false)
    }

    fun sendTestNotification(
        locationName: String,
        snapshot: WeatherSnapshot?,
        tempUnit: TemperatureUnit
    ): Boolean {
        if (snapshot != null) {
            return showDailyWeatherNotification(snapshot, tempUnit)
        }
        if (!hasNotificationPermission()) return false
        ensureChannels()
        val iconBitmap = drawCompactWeatherIcon(WeatherCategory.PARTLY_CLOUDY, true)
        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setLargeIcon(iconBitmap)
            .setContentTitle("$locationName, 22°~30°")
            .setContentText("Toque para ver mais informações do clima!")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent(DAILY_NOTIFICATION_ID))
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(DAILY_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    /**
     * Draws a crisp rounded weather badge icon matching the clean notification aesthetic.
     */
    private fun drawCompactWeatherIcon(category: WeatherCategory, isDay: Boolean): Bitmap {
        val size = 144
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                if (isDay) Color.parseColor("#3B82D6") else Color.parseColor("#182848"),
                if (isDay) Color.parseColor("#7EB8F0") else Color.parseColor("#314B75"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 34f, 34f, bgPaint)

        // Sun or Moon sphere
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDay) Color.parseColor("#FFD25A") else Color.parseColor("#E6EEF8")
        }
        canvas.drawCircle(size * 0.63f, size * 0.39f, 24f, orbPaint)

        // Soft cloud foreground (for cloudy/rain/partly cloudy)
        if (category != WeatherCategory.CLEAR) {
            val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F8FC") }
            canvas.drawCircle(size * 0.38f, size * 0.59f, 21f, cloudPaint)
            canvas.drawCircle(size * 0.56f, size * 0.52f, 25f, cloudPaint)
            canvas.drawCircle(size * 0.72f, size * 0.61f, 18f, cloudPaint)
            canvas.drawRoundRect(
                RectF(size * 0.24f, size * 0.57f, size * 0.80f, size * 0.74f),
                18f, 18f, cloudPaint
            )
        }

        // Subtle rain drops if rainy
        if (category in setOf(WeatherCategory.DRIZZLE, WeatherCategory.RAIN, WeatherCategory.HEAVY_RAIN, WeatherCategory.THUNDERSTORM)) {
            val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#9AD0FF")
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(size * 0.38f, size * 0.79f, size * 0.35f, size * 0.89f, dropPaint)
            canvas.drawLine(size * 0.54f, size * 0.79f, size * 0.51f, size * 0.89f, dropPaint)
            canvas.drawLine(size * 0.70f, size * 0.79f, size * 0.67f, size * 0.89f, dropPaint)
        }

        return bitmap
    }
}
