package com.example.domain.forecast

import com.example.core.security.WeatherSecurityValidator
import com.example.data.remote.dto.ModelComparisonHourlyDto
import com.example.data.remote.dto.OpenMeteoModelComparisonResponse
import com.example.domain.model.ForecastConfidence
import com.example.domain.model.ForecastConfidenceEvaluator
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import kotlin.math.roundToInt

enum class ForecastVariable {
    TEMPERATURE,
    PRECIPITATION_PROBABILITY,
    PRECIPITATION_VOLUME,
    WIND
}

/**
 * Deterministic multi-model forecast blender with variable- and horizon-specific
 * weighting across ECMWF, ICON, GFS, and GEM, plus outlier protection and safe fallback.
 *
 * Distinct from a true probabilistic ensemble (dozens of perturbed members):
 * combines independent deterministic NWP runs with bounded weights.
 */
object MultiModelForecastBlender {

    private const val MIN_WEIGHT = 0.05
    private const val MAX_WEIGHT = 0.60

    fun baseWeightFor(
        modelId: String,
        variable: ForecastVariable,
        isShortRange: Boolean,
        adaptiveMultiplier: Map<String, Double> = emptyMap()
    ): Double {
        val raw = when (modelId.lowercase()) {
            "ecmwf" -> when (variable) {
                ForecastVariable.TEMPERATURE -> if (isShortRange) 0.34 else 0.40
                ForecastVariable.PRECIPITATION_PROBABILITY -> if (isShortRange) 0.30 else 0.36
                ForecastVariable.PRECIPITATION_VOLUME -> if (isShortRange) 0.30 else 0.36
                ForecastVariable.WIND -> if (isShortRange) 0.32 else 0.38
            }
            "icon" -> when (variable) {
                ForecastVariable.TEMPERATURE -> if (isShortRange) 0.28 else 0.22
                ForecastVariable.PRECIPITATION_PROBABILITY -> if (isShortRange) 0.34 else 0.24
                ForecastVariable.PRECIPITATION_VOLUME -> if (isShortRange) 0.34 else 0.24
                ForecastVariable.WIND -> if (isShortRange) 0.30 else 0.22
            }
            "gfs" -> when (variable) {
                ForecastVariable.TEMPERATURE -> if (isShortRange) 0.22 else 0.24
                ForecastVariable.PRECIPITATION_PROBABILITY -> if (isShortRange) 0.22 else 0.25
                ForecastVariable.PRECIPITATION_VOLUME -> if (isShortRange) 0.22 else 0.25
                ForecastVariable.WIND -> if (isShortRange) 0.24 else 0.26
            }
            "gem" -> when (variable) {
                ForecastVariable.TEMPERATURE -> 0.16
                ForecastVariable.PRECIPITATION_PROBABILITY -> 0.14
                ForecastVariable.PRECIPITATION_VOLUME -> 0.14
                ForecastVariable.WIND -> 0.14
            }
            else -> 0.15
        }
        val mult = (adaptiveMultiplier[modelId.lowercase()] ?: 1.0).coerceIn(0.65, 1.35)
        return (raw * mult).coerceIn(MIN_WEIGHT, MAX_WEIGHT)
    }

    /** Normalizes weights safely so they sum to 1.0 even when models are missing. */
    fun normalizeWeights(entries: List<Pair<String, Double>>): List<Pair<String, Double>> {
        if (entries.isEmpty()) return emptyList()
        val clamped = entries.map { (id, w) -> id to w.coerceIn(MIN_WEIGHT, MAX_WEIGHT) }
        val total = clamped.sumOf { it.second }
        if (total <= 0.0) {
            val equal = 1.0 / clamped.size
            return clamped.map { it.first to equal }
        }
        return clamped.map { (id, w) -> id to (w / total) }
    }

    fun blendSnapshot(
        snapshot: WeatherSnapshot,
        comparison: OpenMeteoModelComparisonResponse?,
        confidence: ForecastConfidence?,
        adaptiveMultipliers: Map<String, Double> = emptyMap()
    ): WeatherSnapshot {
        val dailyDto = comparison?.daily ?: return snapshot
        val dailyTimes = dailyDto.time.orEmpty()
        if (dailyTimes.isEmpty() || confidence == null || confidence.modelsCount < 2) {
            return snapshot
        }

        val dailyByDate = mutableMapOf<String, BlendedDayValues>()
        for (i in dailyTimes.indices) {
            val iso = dailyTimes[i]
            val dayModels = ForecastConfidenceEvaluator.extractDayModels(dailyDto, i)
            if (dayModels.size < 2) continue
            val isShortRange = i == 0
            val adjusted = ForecastConfidenceEvaluator.markAndReweightOutliers(dayModels)

            fun blendVar(variable: ForecastVariable, selector: (com.example.domain.model.ModelForecastSummary) -> Double?): Double? {
                val raw = adjusted.mapNotNull { m ->
                    val value = selector(m) ?: return@mapNotNull null
                    val w = baseWeightFor(m.id, variable, isShortRange, adaptiveMultipliers) *
                        if (m.isOutlier) 0.35 else 1.0
                    (m.id to value) to w
                }
                if (raw.size < 2) return null
                val norm = normalizeWeights(raw.map { it.first.first to it.second })
                return raw.zip(norm).sumOf { (entry, nw) -> entry.first.second * nw.second }
            }

            dailyByDate[iso] = BlendedDayValues(
                tempMaxC = blendVar(ForecastVariable.TEMPERATURE) { it.tempMaxC },
                tempMinC = blendVar(ForecastVariable.TEMPERATURE) { it.tempMinC },
                rainProb = blendVar(ForecastVariable.PRECIPITATION_PROBABILITY) { it.rainProb?.toDouble() }
                    ?.roundToInt()?.coerceIn(0, 100),
                rainSumMm = blendVar(ForecastVariable.PRECIPITATION_VOLUME) { it.rainSumMm }
                    ?.coerceAtLeast(0.0),
                windMaxKmh = blendVar(ForecastVariable.WIND) { it.windMaxKmh }
                    ?.coerceAtLeast(0.0),
                windGustMaxKmh = blendVar(ForecastVariable.WIND) { it.windGustMaxKmh }
                    ?.coerceAtLeast(0.0)
            )
        }

        val blendedDaily = snapshot.daily.map { day ->
            val b = dailyByDate[day.isoDate] ?: return@map day
            val newMax = b.tempMaxC ?: day.tempMaxC
            val newMin = b.tempMinC ?: day.tempMinC
            val safeMin = minOf(newMin, newMax)
            val safeMax = maxOf(newMin, newMax)
            val tempDelta = safeMax - day.tempMaxC
            val newWind = b.windMaxKmh ?: day.windSpeedMaxKmh
            val newGust = maxOf(b.windGustMaxKmh ?: day.windGustsMaxKmh, newWind)
            val newProb = b.rainProb ?: day.precipitationProbabilityMax
            val newSum = b.rainSumMm ?: day.precipitationSumMm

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

        val blendedHourly = blendHourly(snapshot.hourly, comparison.hourly, adaptiveMultipliers)

        return snapshot.copy(
            daily = blendedDaily,
            hourly = blendedHourly,
            confidence = confidence.copy(consensusApplied = true)
        )
    }

    private fun blendHourly(
        hourly: List<HourlyForecastPoint>,
        dto: ModelComparisonHourlyDto?,
        adaptiveMultipliers: Map<String, Double>
    ): List<HourlyForecastPoint> {
        val times = dto?.time.orEmpty()
        if (times.isEmpty() || hourly.isEmpty()) return hourly

        val indexByHourPrefix = HashMap<String, Int>(times.size)
        times.forEachIndexed { idx, iso ->
            if (iso.length >= 13) indexByHourPrefix[iso.take(13)] = idx
        }

        fun weightedSeries(
            candidates: List<Pair<String, Double?>>,
            variable: ForecastVariable,
            isShortRange: Boolean
        ): Double? {
            val valid = candidates.mapNotNull { (id, v) ->
                val safe = v ?: return@mapNotNull null
                val w = baseWeightFor(id, variable, isShortRange, adaptiveMultipliers)
                (id to safe) to w
            }
            if (valid.size < 2) return null
            val norm = normalizeWeights(valid.map { it.first.first to it.second })
            return valid.zip(norm).sumOf { (entry, nw) -> entry.first.second * nw.second }
        }

        return hourly.mapIndexed { offset, point ->
            // Keep offset 0 ("Agora") anchored to current observation — never overwrite it with forecast blend.
            if (offset == 0) return@mapIndexed point
            val idx = indexByHourPrefix[point.isoTime.take(13)] ?: return@mapIndexed point
            val isShortRange = offset <= 18

            val blendedTemp = weightedSeries(
                listOf(
                    "ecmwf" to dto?.tempEcmwf?.getOrNull(idx)?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) },
                    "icon" to dto?.tempIcon?.getOrNull(idx)?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) },
                    "gfs" to dto?.tempGfs?.getOrNull(idx)?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) },
                    "gem" to dto?.tempGem?.getOrNull(idx)?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }
                ),
                ForecastVariable.TEMPERATURE,
                isShortRange
            )
            val blendedProb = weightedSeries(
                listOf(
                    "ecmwf" to dto?.rainProbEcmwf?.getOrNull(idx)?.coerceIn(0, 100)?.toDouble(),
                    "icon" to dto?.rainProbIcon?.getOrNull(idx)?.coerceIn(0, 100)?.toDouble(),
                    "gfs" to dto?.rainProbGfs?.getOrNull(idx)?.coerceIn(0, 100)?.toDouble(),
                    "gem" to dto?.rainProbGem?.getOrNull(idx)?.coerceIn(0, 100)?.toDouble()
                ),
                ForecastVariable.PRECIPITATION_PROBABILITY,
                isShortRange
            )?.roundToInt()?.coerceIn(0, 100)
            val blendedMm = weightedSeries(
                listOf(
                    "ecmwf" to dto?.rainMmEcmwf?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..500.0 },
                    "icon" to dto?.rainMmIcon?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..500.0 },
                    "gfs" to dto?.rainMmGfs?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..500.0 },
                    "gem" to dto?.rainMmGem?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..500.0 }
                ),
                ForecastVariable.PRECIPITATION_VOLUME,
                isShortRange
            )?.coerceIn(0.0, 500.0)
            val blendedWind = weightedSeries(
                listOf(
                    "ecmwf" to dto?.windEcmwf?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..450.0 },
                    "icon" to dto?.windIcon?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..450.0 },
                    "gfs" to dto?.windGfs?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..450.0 },
                    "gem" to dto?.windGem?.getOrNull(idx)?.takeIf { it.isFinite() && it in 0.0..450.0 }
                ),
                ForecastVariable.WIND,
                isShortRange
            )?.coerceIn(0.0, 450.0)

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

    private fun reconcileHourlyWeatherCode(baseCode: Int, rainProb: Int, rainMm: Double): Int {
        if (WeatherCodeMapper.isThunderstorm(baseCode) ||
            WeatherCodeMapper.toCategory(baseCode) == WeatherCategory.SNOW
        ) return baseCode
        val baseIsDry = !WeatherCodeMapper.isRainy(baseCode)
        return when {
            baseIsDry && rainMm >= 5.0 && rainProb >= 55 -> 65
            baseIsDry && rainMm >= 1.5 && rainProb >= 55 -> 63
            baseIsDry && rainMm >= 0.4 && rainProb >= 60 -> 61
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

    fun summarizeMethodLabel(modelsCount: Int): String {
        val specs = ForecastConfidenceEvaluator.MODELS.size
        val active = modelsCount.coerceIn(1, specs)
        return "Combinação determinística ($active modelos)"
    }

    private data class BlendedDayValues(
        val tempMaxC: Double?,
        val tempMinC: Double?,
        val rainProb: Int?,
        val rainSumMm: Double?,
        val windMaxKmh: Double?,
        val windGustMaxKmh: Double?
    )
}
