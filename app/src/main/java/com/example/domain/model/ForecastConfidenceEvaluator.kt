package com.example.domain.model

import com.example.core.security.WeatherSecurityValidator
import com.example.data.remote.dto.OpenMeteoModelComparisonResponse
import kotlin.math.abs

/**
 * Compares independent global forecast models (ECMWF vs GFS) for today
 * and produces a simple, user-friendly confidence rating.
 */
object ForecastConfidenceEvaluator {

    fun evaluate(
        response: OpenMeteoModelComparisonResponse?,
        todayIsoDate: String? = null
    ): ForecastConfidence? {
        val daily = response?.daily ?: return null
        val times = daily.time.orEmpty()
        val idx = if (!todayIsoDate.isNullOrBlank()) {
            times.indexOfFirst { it.startsWith(todayIsoDate) }.takeIf { it >= 0 } ?: 0
        } else 0

        val ecmwfTemp = daily.tempMaxEcmwf?.getOrNull(idx)
            ?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }
        val gfsTemp = daily.tempMaxGfs?.getOrNull(idx)
            ?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }

        if (ecmwfTemp == null || gfsTemp == null) return null

        val ecmwfRain = daily.rainProbEcmwf?.getOrNull(idx)?.coerceIn(0, 100)
        val gfsRain = daily.rainProbGfs?.getOrNull(idx)?.coerceIn(0, 100)

        val tempDiff = abs(ecmwfTemp - gfsTemp)
        val rainDiff = if (ecmwfRain != null && gfsRain != null) abs(ecmwfRain - gfsRain) else 0

        return buildConfidence(
            ecmwfTempMaxC = ecmwfTemp,
            gfsTempMaxC = gfsTemp,
            ecmwfRainProb = ecmwfRain,
            gfsRainProb = gfsRain,
            tempDiffC = tempDiff,
            rainProbDiff = rainDiff
        )
    }

    fun buildConfidence(
        ecmwfTempMaxC: Double,
        gfsTempMaxC: Double,
        ecmwfRainProb: Int?,
        gfsRainProb: Int?,
        tempDiffC: Double = abs(ecmwfTempMaxC - gfsTempMaxC),
        rainProbDiff: Int = if (ecmwfRainProb != null && gfsRainProb != null) abs(ecmwfRainProb - gfsRainProb) else 0
    ): ForecastConfidence {
        val (level, summary) = when {
            tempDiffC <= 1.5 && rainProbDiff <= 20 ->
                ConfidenceLevel.HIGH to "Modelos concordam bem na previsão de hoje."
            tempDiffC <= 3.0 && rainProbDiff <= 35 ->
                ConfidenceLevel.MEDIUM to "Pequena variação possível em temperatura ou chuva."
            else ->
                ConfidenceLevel.LOW to "Cenário instável — vale acompanhar atualizações."
        }

        return ForecastConfidence(
            level = level,
            summary = summary,
            tempDiffC = tempDiffC,
            rainProbDiff = rainProbDiff,
            primaryModelTempMaxC = ecmwfTempMaxC,
            secondaryModelTempMaxC = gfsTempMaxC,
            primaryModelRainProb = ecmwfRainProb,
            secondaryModelRainProb = gfsRainProb
        )
    }
}
