package com.example.domain.model

import com.example.core.security.WeatherSecurityValidator
import com.example.data.remote.dto.ModelComparisonHourlyDto
import com.example.data.remote.dto.OpenMeteoModelComparisonResponse
import kotlin.math.roundToInt

/**
 * Blends daily and hourly forecasts from multiple independent NWP models (ECMWF, ICON, GFS, GEM)
 * using skill-weighted, outlier-resistant consensus when ForecastModel.AUTO is selected.
 *
 * Keeps real-time assimilated current conditions untouched for accurate "right now" observations,
 * while maximizing forecast precision across the upcoming 36 hours and 7 days.
 */
object WeatherEnsembleBlender {

    fun blendSnapshot(
        snapshot: WeatherSnapshot,
        comparison: OpenMeteoModelComparisonResponse?,
        confidence: ForecastConfidence?
    ): WeatherSnapshot {
        val daily = comparison?.daily ?: return snapshot
        val dailyTimes = daily.time.orEmpty()
        if (dailyTimes.isEmpty() || confidence == null || confidence.modelsCount < 2) {
            return snapshot
        }

        // Build per-date outlier-resistant consensus map
        val dailyConsensusByDate = mutableMapOf<String, DailyConsensusValues>()
        for (i in dailyTimes.indices) {
            val iso = dailyTimes[i]
            val dayModels = ForecastConfidenceEvaluator.extractDayModels(daily, i)
            if (dayModels.size < 2) continue
            val adjusted = ForecastConfidenceEvaluator.markAndReweightOutliers(dayModels)

            val maxT = ForecastConfidenceEvaluator.weightedMean(adjusted.map { it.tempMaxC to it.weight })
            val minT = ForecastConfidenceEvaluator.weightedMean(
                adjusted.mapNotNull { m -> m.tempMinC?.let { it to m.weight } }
            )
            val rainProb = ForecastConfidenceEvaluator.weightedMean(
                adjusted.mapNotNull { m -> m.rainProb?.toDouble()?.let { it to m.weight } }
            )?.roundToInt()?.coerceIn(0, 100)
            val rainSum = ForecastConfidenceEvaluator.weightedMean(
                adjusted.mapNotNull { m -> m.rainSumMm?.let { it to m.weight } }
            )?.coerceAtLeast(0.0)
            val windMax = ForecastConfidenceEvaluator.weightedMean(
                adjusted.mapNotNull { m -> m.windMaxKmh?.let { it to m.weight } }
            )?.coerceAtLeast(0.0)
            val windGustMax = ForecastConfidenceEvaluator.weightedMean(
                adjusted.mapNotNull { m -> m.windGustMaxKmh?.let { it to m.weight } }
            )?.coerceAtLeast(0.0)

            dailyConsensusByDate[iso] = DailyConsensusValues(
                tempMaxC = maxT,
                tempMinC = minT,
                rainProb = rainProb,
                rainSumMm = rainSum,
                windMaxKmh = windMax,
                windGustMaxKmh = windGustMax
            )
        }

        val blendedDaily = snapshot.daily.map { day ->
            val consensus = dailyConsensusByDate[day.isoDate] ?: return@map day
            val newMax = consensus.tempMaxC ?: day.tempMaxC
            val newMin = consensus.tempMinC ?: day.tempMinC
            val safeMin = minOf(newMin, newMax)
            val safeMax = maxOf(newMin, newMax)
            val tempDelta = safeMax - day.tempMaxC
            val newWind = consensus.windMaxKmh ?: day.windSpeedMaxKmh
            val newGust = maxOf(consensus.windGustMaxKmh ?: day.windGustsMaxKmh, newWind)

            val newProb = consensus.rainProb ?: day.precipitationProbabilityMax
            val newSum = consensus.rainSumMm ?: day.precipitationSumMm
            day.copy(
                weatherCode = reconcileDailyWeatherCode(day.weatherCode, newProb, newSum),
                tempMaxC = safeMax,
                tempMinC = safeMin,
                feelsLikeMaxC = (day.feelsLikeMaxC + tempDelta).coerceIn(-80.0, 75.0),
                precipitationProbabilityMax = newProb,
                precipitationSumMm = newSum,
                windSpeedMaxKmh = newWind,
                windGustsMaxKmh = newGust
            )
        }

        val blendedHourly = blendHourly(snapshot.hourly, comparison.hourly)

        return snapshot.copy(
            daily = blendedDaily,
            hourly = blendedHourly,
            confidence = confidence.copy(consensusApplied = true)
        )
    }

    private fun blendHourly(
        hourly: List<HourlyForecastPoint>,
        dto: ModelComparisonHourlyDto?
    ): List<HourlyForecastPoint> {
        val times = dto?.time.orEmpty()
        if (times.isEmpty() || hourly.isEmpty()) return hourly

        val indexByHourPrefix = HashMap<String, Int>(times.size)
        times.forEachIndexed { idx, iso ->
            if (iso.length >= 13) indexByHourPrefix[iso.take(13)] = idx
        }

        return hourly.mapIndexed { offset, point ->
            val prefix = point.isoTime.take(13)
            val idx = indexByHourPrefix[prefix] ?: return@mapIndexed point
            val useShortRange = offset <= 18
            val specs = ForecastConfidenceEvaluator.MODELS

            fun weightOf(spec: ForecastConfidenceEvaluator.ModelSpec): Double =
                if (useShortRange) spec.shortRangeWeight else spec.baseWeight

            val tempPairs = listOfNotNull(
                dto?.tempEcmwf?.getOrNull(idx)?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }?.let { it to weightOf(specs[0]) },
                dto?.tempIcon?.getOrNull(idx)?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }?.let { it to weightOf(specs[1]) },
                dto?.tempGfs?.getOrNull(idx)?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }?.let { it to weightOf(specs[2]) },
                dto?.tempGem?.getOrNull(idx)?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }?.let { it to weightOf(specs[3]) }
            )
            val blendedTemp = if (tempPairs.size >= 2) {
                ForecastConfidenceEvaluator.weightedMean(tempPairs)
            } else null

            val probPairs = listOfNotNull(
                dto?.rainProbEcmwf?.getOrNull(idx)?.let { it.coerceIn(0, 100).toDouble() to weightOf(specs[0]) },
                dto?.rainProbIcon?.getOrNull(idx)?.let { it.coerceIn(0, 100).toDouble() to weightOf(specs[1]) },
                dto?.rainProbGfs?.getOrNull(idx)?.let { it.coerceIn(0, 100).toDouble() to weightOf(specs[2]) },
                dto?.rainProbGem?.getOrNull(idx)?.let { it.coerceIn(0, 100).toDouble() to weightOf(specs[3]) }
            )
            val blendedProb = if (probPairs.size >= 2) {
                ForecastConfidenceEvaluator.weightedMean(probPairs)?.roundToInt()?.coerceIn(0, 100)
            } else null

            val mmPairs = listOfNotNull(
                dto?.rainMmEcmwf?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..500.0 }?.let { it to weightOf(specs[0]) },
                dto?.rainMmIcon?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..500.0 }?.let { it to weightOf(specs[1]) },
                dto?.rainMmGfs?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..500.0 }?.let { it to weightOf(specs[2]) },
                dto?.rainMmGem?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..500.0 }?.let { it to weightOf(specs[3]) }
            )
            val blendedMm = if (mmPairs.size >= 2) {
                ForecastConfidenceEvaluator.weightedMean(mmPairs)?.coerceIn(0.0, 500.0)
            } else null

            val windPairs = listOfNotNull(
                dto?.windEcmwf?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..450.0 }?.let { it to weightOf(specs[0]) },
                dto?.windIcon?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..450.0 }?.let { it to weightOf(specs[1]) },
                dto?.windGfs?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..450.0 }?.let { it to weightOf(specs[2]) },
                dto?.windGem?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..450.0 }?.let { it to weightOf(specs[3]) }
            )
            val blendedWind = if (windPairs.size >= 2) {
                ForecastConfidenceEvaluator.weightedMean(windPairs)?.coerceIn(0.0, 450.0)
            } else null

            val finalTemp = blendedTemp ?: point.temperatureC
            val tempDelta = finalTemp - point.temperatureC
            val finalWind = blendedWind ?: point.windSpeedKmh
            val finalGust = maxOf(point.windGustsKmh + (finalWind - point.windSpeedKmh), finalWind)
                .coerceIn(0.0, 450.0)

            val finalProb = blendedProb ?: point.precipitationProbability
            val finalMm = blendedMm ?: point.precipitationMm
            point.copy(
                weatherCode = reconcileHourlyWeatherCode(point.weatherCode, finalProb, finalMm),
                temperatureC = finalTemp,
                feelsLikeC = (point.feelsLikeC + tempDelta).coerceIn(-80.0, 75.0),
                precipitationProbability = finalProb,
                precipitationMm = finalMm,
                windSpeedKmh = finalWind,
                windGustsKmh = finalGust
            )
        }
    }

    /** Keeps WMO icon consistent with consensus rain without ever downgrading storms or snow. */
    private fun reconcileHourlyWeatherCode(baseCode: Int, rainProb: Int, rainMm: Double): Int {
        if (WeatherCodeMapper.isThunderstorm(baseCode) ||
            WeatherCodeMapper.toCategory(baseCode) == WeatherCategory.SNOW
        ) return baseCode
        val baseIsDry = !WeatherCodeMapper.isRainy(baseCode)
        return when {
            baseIsDry && rainMm >= 5.0 && rainProb >= 55 -> 65 // Chuva forte
            baseIsDry && rainMm >= 1.5 && rainProb >= 55 -> 63 // Chuva moderada
            baseIsDry && rainMm >= 0.4 && rainProb >= 60 -> 61 // Chuva leve
            else -> baseCode
        }
    }

    private fun reconcileDailyWeatherCode(baseCode: Int, rainProb: Int, rainSumMm: Double): Int {
        if (WeatherCodeMapper.isThunderstorm(baseCode) ||
            WeatherCodeMapper.toCategory(baseCode) == WeatherCategory.SNOW
        ) return baseCode
        val baseIsDry = !WeatherCodeMapper.isRainy(baseCode)
        return when {
            baseIsDry && rainSumMm >= 18.0 && rainProb >= 55 -> 65
            baseIsDry && rainSumMm >= 5.0 && rainProb >= 55 -> 63
            baseIsDry && rainSumMm >= 1.5 && rainProb >= 60 -> 61
            else -> baseCode
        }
    }

    private data class DailyConsensusValues(
        val tempMaxC: Double?,
        val tempMinC: Double?,
        val rainProb: Int?,
        val rainSumMm: Double?,
        val windMaxKmh: Double?,
        val windGustMaxKmh: Double?
    )
}
