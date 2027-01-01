package com.example.domain.model

import com.example.core.time.WeatherTimeNormalizer
import java.util.Locale

/**
 * Deduplicates official alerts by semantic fingerprint (not just city/title)
 * and filters out expired warnings so cached expired alerts never show as active.
 */
object AlertLifecycleManager {

    fun fingerprint(alert: OfficialAlert): String {
        val parts = listOf(
            alert.originAgency.trim().lowercase(Locale.ROOT),
            alert.title.trim().lowercase(Locale.ROOT),
            alert.areaLabel.trim().lowercase(Locale.ROOT),
            alert.severity.name,
            alert.issuedAtLabel.trim().lowercase(Locale.ROOT),
            alert.expiresAtLabel.trim().lowercase(Locale.ROOT)
        )
        return parts.joinToString("|")
    }

    fun isExpired(
        alert: OfficialAlert,
        nowEpochMs: Long,
        timezoneId: String? = null
    ): Boolean {
        val expEpoch = WeatherTimeNormalizer.parseIsoToEpochMs(alert.expiresAtLabel, timezoneId)
            ?: return false
        return nowEpochMs > expEpoch
    }

    fun sanitizeActiveAlerts(
        alerts: List<OfficialAlert>,
        nowEpochMs: Long,
        timezoneId: String? = null
    ): List<OfficialAlert> {
        return alerts
            .filterNot { isExpired(it, nowEpochMs, timezoneId) }
            .distinctBy { if (it.id.isNotBlank()) it.id else fingerprint(it) }
            .distinctBy { fingerprint(it) }
            .sortedByDescending { it.severity.priority }
    }
}
