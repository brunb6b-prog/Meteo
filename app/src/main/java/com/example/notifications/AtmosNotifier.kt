package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.ExtremeRiskAssessment
import com.example.domain.model.ExtremeRiskSource
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.PreventiveAlert
import com.example.domain.model.RainSoonNotice
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot

/**
 * Clean, glanceable notifications inspired by modern system weather apps:
 * compact title with exact neighborhood/city + temp range ("Cipó-Guaçu, 23°~35°"),
 * clean custom weather bitmap icon, and clear one-line call-to-action.
 */
class AtmosNotifier(private val context: Context) {

    companion object {
        const val CHANNEL_CRITICAL_ID = "atmos_critical_alerts"
        const val CHANNEL_ALERTS_ID = "atmos_alerts"
        const val CHANNEL_DAILY_ID = "atmos_daily_summary"
        const val CHANNEL_LIVE_ID = "atmos_live_bar"
        private const val DAILY_NOTIFICATION_ID = 9001
        private const val LIVE_NOTIFICATION_ID = 9002
        private const val RAIN_SOON_NOTIFICATION_ID = 9003
        private const val CRITICAL_NOTIFICATION_BASE_ID = 9500
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_CRITICAL_ID,
                    "Alertas críticos e risco extremo",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Avisos urgentes de alertas oficiais extremos (INMET/NWS) ou risco severo confirmado por múltiplos modelos."
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 450L, 200L, 450L)
                    enableLights(true)
                }
            )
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
        val rainPeak = snapshot.hourly.take(12).maxOfOrNull { it.precipitationProbability } ?: 0
        val rainNote = if (rainPeak >= 40) "Chuva prevista ($rainPeak%)" else "Tempo firme na maior parte do dia"
        val title = "Bom dia · ${snapshot.location.name}, $range"
        val body = "$condition agora ($nowTemp) · $rainNote."

        val iconBitmap = WeatherBadgeRenderer.render(
            weatherCode = snapshot.current.weatherCode,
            isDay = snapshot.current.isDay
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
            runCatching { mgr.cancel(LIVE_NOTIFICATION_ID) }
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
        val iconBitmap = WeatherBadgeRenderer.render(
            weatherCode = snapshot.current.weatherCode,
            isDay = snapshot.current.isDay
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

    fun notifyRainSoon(notice: RainSoonNotice): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setLargeIcon(WeatherBadgeRenderer.render(if (notice.isStorm) 95 else 63, isDay = true))
            .setContentTitle(notice.title)
            .setContentText(notice.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notice.body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent(RAIN_SOON_NOTIFICATION_ID))
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(RAIN_SOON_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    /**
     * High-importance urgent notification for official EXTREME government warnings or
     * extreme risks confirmed by high multi-model consensus.
     */
    fun notifyCriticalExtremeRisk(assessment: ExtremeRiskAssessment): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val sourceLabel = when (assessment.source) {
            ExtremeRiskSource.OFFICIAL_EXTREME -> "Fonte oficial: ${assessment.originLabel}"
            ExtremeRiskSource.CONSENSUS_EXTREME -> assessment.originLabel
        }
        val expandedText = "${assessment.body}\n\n${assessment.instruction}\n\n$sourceLabel"
        val notificationId = CRITICAL_NOTIFICATION_BASE_ID + (assessment.dedupeKey.hashCode() and 0x0FFF)

        val notification = NotificationCompat.Builder(context, CHANNEL_CRITICAL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(assessment.title)
            .setContentText(assessment.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setVibrate(longArrayOf(0L, 450L, 200L, 450L))
            .setContentIntent(openAppIntent(notificationId))
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }
}
