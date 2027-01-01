package com.example.domain.forecast

import com.example.core.security.WeatherSecurityValidator
import java.util.Locale

enum class PrecipitationIntensity(val labelPt: String) {
    NONE("Sem chuva"),
    TRACE("Garoa fraca"),
    LIGHT("Chuva leve"),
    MODERATE("Chuva moderada"),
    HEAVY("Chuva forte"),
    TORRENTIAL("Chuva muito forte")
}

/**
 * Strictly normalized precipitation reading separating probability (%),
 * interval volume (mm), equivalent hourly rate (mm/h), and semantic window.
 */
data class NormalizedPrecipitation(
    val probabilityPercent: Int?,
    val intervalVolumeMm: Double?,
    val intervalMinutes: Int,
    val equivalentRateMmPerHour: Double?,
    val intensity: PrecipitationIntensity
) {
    fun formatVolumeWithUnit(): String {
        val mm = intervalVolumeMm ?: return "—"
        val value = String.format(Locale.forLanguageTag("pt-BR"), "%.1f", mm)
        return if (intervalMinutes == 60) "$value mm" else "$value mm/${intervalMinutes}min"
    }

    fun formatRateMmPerHour(): String {
        val rate = equivalentRateMmPerHour ?: return "—"
        return "${String.format(Locale.forLanguageTag("pt-BR"), "%.1f", rate)} mm/h"
    }
}

/**
 * Ensures precipitation probability is never conflated with volume, and 15-minute
 * interval accumulations are explicitly scaled (x4) before displaying as mm/h.
 */
object PrecipitationNormalizer {

    fun normalizeInterval(
        probabilityPercent: Int?,
        volumeMm: Double?,
        intervalMinutes: Int
    ): NormalizedPrecipitation {
        val safeMinutes = intervalMinutes.coerceIn(1, 1440)
        val safeProb = probabilityPercent?.coerceIn(0, 100)
        val safeVol = volumeMm?.takeIf { WeatherSecurityValidator.isPlausiblePrecipitationMm(it) }
        val equivalentHourlyRate = safeVol?.let { mm ->
            (mm * (60.0 / safeMinutes)).coerceIn(0.0, 1000.0)
        }
        return NormalizedPrecipitation(
            probabilityPercent = safeProb,
            intervalVolumeMm = safeVol,
            intervalMinutes = safeMinutes,
            equivalentRateMmPerHour = equivalentHourlyRate,
            intensity = classifyRateMmPerHour(equivalentHourlyRate)
        )
    }

    fun sumValidVolumes(volumesMm: List<Double?>): Double? {
        val valid = volumesMm.mapNotNull { it?.takeIf { v -> WeatherSecurityValidator.isPlausiblePrecipitationMm(v) } }
        if (valid.isEmpty()) return null
        return valid.sum()
    }

    fun classifyRateMmPerHour(rateMmPerHour: Double?): PrecipitationIntensity {
        val r = rateMmPerHour ?: return PrecipitationIntensity.NONE
        return when {
            r < 0.05 -> PrecipitationIntensity.NONE
            r < 0.4 -> PrecipitationIntensity.TRACE
            r < 2.5 -> PrecipitationIntensity.LIGHT
            r < 7.6 -> PrecipitationIntensity.MODERATE
            r < 20.0 -> PrecipitationIntensity.HEAVY
            else -> PrecipitationIntensity.TORRENTIAL
        }
    }
}
