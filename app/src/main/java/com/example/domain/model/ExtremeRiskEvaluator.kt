package com.example.domain.model

import kotlin.math.roundToInt

enum class ExtremeRiskSource {
    /** Official government extreme warning (e.g., INMET "Grande Perigo" / NWS "Extreme"). */
    OFFICIAL_EXTREME,
    /** Extreme weather threshold confirmed by strong agreement across >= 3 independent models. */
    CONSENSUS_EXTREME
}

data class ExtremeRiskAssessment(
    val dedupeKey: String,
    val source: ExtremeRiskSource,
    val title: String,
    val body: String,
    val instruction: String,
    val originLabel: String,
    val officialAlert: OfficialAlert? = null
)

/**
 * High-precision detector for potentially life-threatening extreme weather risks.
 *
 * Uses two strict, low-false-alarm pathways:
 * 1. Official government EXTREME warnings matching the user's exact municipality/point
 *    (INMET "Grande Perigo" in Brazil, NWS "Extreme" in the US).
 * 2. Near-term (next 12h) extreme physical thresholds ONLY when >= 3 independent global
 *    models strongly agree (score >= 78%), preventing false alarms during unstable forecasts.
 *
 * Never claims 100% literal certainty — meteorology always carries uncertainty — and always
 * directs users to official emergency services (Defesa Civil 199 / Bombeiros 193).
 */
object ExtremeRiskEvaluator {

    const val COOLDOWN_MS: Long = 12L * 60L * 60L * 1000L // 12 hours per identical alert key
    const val MIN_CONSENSUS_MODELS = 3
    const val MIN_CONSENSUS_SCORE = 78

    private const val EXTREME_HOURLY_RAIN_MM = 45.0
    private const val EXTREME_24H_RAIN_MM = 100.0
    private const val EXTREME_GUST_KMH = 100.0
    private const val EXTREME_SUSTAINED_WIND_KMH = 75.0
    private const val EXTREME_FEELS_LIKE_C = 45.0
    private const val SEVERE_HAIL_WMO_CODE = 99

    fun evaluate(
        snapshot: WeatherSnapshot,
        officialAlerts: List<OfficialAlert>
    ): ExtremeRiskAssessment? {
        // Pathway 1: Official government EXTREME alert for exact location (highest reliability)
        val officialExtreme = officialAlerts.firstOrNull {
            it.severity == AlertSeverity.EXTREME && it.isExactLocationMatch
        }
        if (officialExtreme != null) {
            return ExtremeRiskAssessment(
                dedupeKey = "official_${snapshot.locationKey}_${officialExtreme.id}",
                source = ExtremeRiskSource.OFFICIAL_EXTREME,
                title = "ALERTA EXTREMO · ${snapshot.location.name}",
                body = "${officialExtreme.title}. ${officialExtreme.description}",
                instruction = officialExtreme.instruction
                    .ifBlank { "Procure abrigo seguro e siga a Defesa Civil (199) ou Bombeiros (193)." },
                originLabel = officialExtreme.originAgency,
                officialAlert = officialExtreme
            )
        }

        // Pathway 2: Multi-model consensus extreme risk in the immediate next 12 hours
        val confidence = snapshot.confidence ?: return null
        if (confidence.modelsCount < MIN_CONSENSUS_MODELS || confidence.scorePercent < MIN_CONSENSUS_SCORE) {
            return null
        }

        val next12 = snapshot.hourly.take(12)
        if (next12.isEmpty()) return null
        val next24 = snapshot.hourly.take(24)

        val consensusTag = "Consenso de ${confidence.modelsCount} modelos (${confidence.scorePercent}%)"
        val safetyFooter = "Não substitui a Defesa Civil (199) ou Bombeiros (193)."

        // 2a. Severe hail thunderstorm (WMO 99 + heavy rain or severe gusts)
        val severeHailHour = next12.firstOrNull {
            it.weatherCode == SEVERE_HAIL_WMO_CODE &&
                (it.precipitationMm >= 10.0 || maxOf(it.windGustsKmh, it.windSpeedKmh) >= 70.0)
        }
        if (severeHailHour != null) {
            return ExtremeRiskAssessment(
                dedupeKey = "consensus_${snapshot.locationKey}_HAIL_STORM",
                source = ExtremeRiskSource.CONSENSUS_EXTREME,
                title = "Risco extremo · Tempestade severa em ${snapshot.location.name}",
                body = "Tempestade severa com granizo prevista por volta das ${severeHailHour.hourLabel} " +
                    "(rajadas de ${severeHailHour.windGustsKmh.roundToInt()} km/h · " +
                    "${HumanSummaryGenerator.formatPrecipitation(severeHailHour.precipitationMm)}/h). $consensusTag.",
                instruction = "Busque abrigo fechado imediatamente, longe de janelas, árvores e estruturas metálicas. $safetyFooter",
                originLabel = consensusTag
            )
        }

        // 2b. Damaging wind gusts (>= 100 km/h) or sustained hurricane-force winds (>= 75 km/h)
        val peakWindHour = next12.maxByOrNull { maxOf(it.windGustsKmh, it.windSpeedKmh) }
        if (peakWindHour != null &&
            (peakWindHour.windGustsKmh >= EXTREME_GUST_KMH || peakWindHour.windSpeedKmh >= EXTREME_SUSTAINED_WIND_KMH)
        ) {
            val peakGust = maxOf(peakWindHour.windGustsKmh, peakWindHour.windSpeedKmh).roundToInt()
            return ExtremeRiskAssessment(
                dedupeKey = "consensus_${snapshot.locationKey}_EXTREME_WIND",
                source = ExtremeRiskSource.CONSENSUS_EXTREME,
                title = "Risco extremo · Ventos severos em ${snapshot.location.name}",
                body = "Rajadas de até $peakGust km/h previstas por volta das ${peakWindHour.hourLabel}. $consensusTag.",
                instruction = "Permaneça em local seguro, afaste-se de árvores, postes e telhados leves. $safetyFooter",
                originLabel = consensusTag
            )
        }

        // 2c. Catastrophic rain / flash flood potential
        val peakRainHour = next12.maxByOrNull { it.precipitationMm }
        val total24 = next24.sumOf { it.precipitationMm }
        val dailyConsensusRain = confidence.dailyConfidence.firstOrNull()?.consensusRainSumMm
        val confirmsExtreme24h = total24 >= EXTREME_24H_RAIN_MM &&
            (dailyConsensusRain == null || dailyConsensusRain >= 75.0)
        if ((peakRainHour != null && peakRainHour.precipitationMm >= EXTREME_HOURLY_RAIN_MM) || confirmsExtreme24h) {
            val detail = if (peakRainHour != null && peakRainHour.precipitationMm >= EXTREME_HOURLY_RAIN_MM) {
                "Pico extremo de ${HumanSummaryGenerator.formatPrecipitation(peakRainHour.precipitationMm)}/h às ${peakRainHour.hourLabel}"
            } else {
                "Acumulado extremo de ${HumanSummaryGenerator.formatPrecipitation(total24)} em 24h"
            }
            return ExtremeRiskAssessment(
                dedupeKey = "consensus_${snapshot.locationKey}_EXTREME_RAIN",
                source = ExtremeRiskSource.CONSENSUS_EXTREME,
                title = "Risco extremo · Chuva severa em ${snapshot.location.name}",
                body = "$detail, com risco elevado de enxurradas e alagamentos. $consensusTag.",
                instruction = "Evite áreas baixas, encostas e travessias alagadas. $safetyFooter",
                originLabel = consensusTag
            )
        }

        // 2d. Extreme life-threatening heat (feels-like >= 45°C)
        val peakHeatHour = next12.maxByOrNull { it.feelsLikeC }
        if (peakHeatHour != null && peakHeatHour.feelsLikeC >= EXTREME_FEELS_LIKE_C) {
            return ExtremeRiskAssessment(
                dedupeKey = "consensus_${snapshot.locationKey}_EXTREME_HEAT",
                source = ExtremeRiskSource.CONSENSUS_EXTREME,
                title = "Risco extremo · Calor severo em ${snapshot.location.name}",
                body = "Sensação térmica extrema de ${peakHeatHour.feelsLikeC.roundToInt()} °C prevista às ${peakHeatHour.hourLabel}. $consensusTag.",
                instruction = "Evite exposição ao sol e esforço físico, hidrate-se continuamente e redobre atenção com crianças e idosos. $safetyFooter",
                originLabel = consensusTag
            )
        }

        return null
    }
}
