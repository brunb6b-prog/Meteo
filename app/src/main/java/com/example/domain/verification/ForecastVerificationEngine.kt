package com.example.domain.verification

import com.example.data.local.ForecastArchiveEntity
import com.example.data.local.ForecastVerificationEntity
import com.example.data.local.WeatherObservationEntity
import kotlin.math.abs

/**
 * Verifies archived forecasts strictly against compatible observations
 * (matching locationKey and validHourKey). Never compares incompatible locations or times.
 */
object ForecastVerificationEngine {

    private const val RAIN_OCCURRED_THRESHOLD_MM = 0.2

    fun verify(
        forecasts: List<ForecastArchiveEntity>,
        observation: WeatherObservationEntity,
        verifiedAtEpochMs: Long
    ): List<ForecastVerificationEntity> {
        val rainOccurred = observation.precipitationMm >= RAIN_OCCURRED_THRESHOLD_MM
        val rainOutcome = if (rainOccurred) 1.0 else 0.0

        return forecasts.mapNotNull { fc ->
            if (fc.locationKey != observation.locationKey) return@mapNotNull null
            if (fc.validHourKey != observation.validHourKey) return@mapNotNull null
            if (!fc.tempC.isFinite() || !observation.temperatureC.isFinite()) return@mapNotNull null

            val p = (fc.rainProbPercent.coerceIn(0, 100)) / 100.0
            val diff = p - rainOutcome
            val brier = diff * diff

            ForecastVerificationEntity(
                locationKey = fc.locationKey,
                modelName = fc.modelName,
                validHourKey = fc.validHourKey,
                horizonHours = fc.horizonHours,
                verifiedAtEpochMs = verifiedAtEpochMs,
                tempAbsErrorC = abs(fc.tempC - observation.temperatureC),
                windAbsErrorKmh = abs(fc.windSpeedKmh - observation.windSpeedKmh),
                rainProbPredicted = p,
                rainOccurred = rainOccurred,
                brierScore = brier
            )
        }
    }
}
