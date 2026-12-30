package com.example.domain.model

import com.example.core.security.WeatherSecurityValidator
import com.example.data.remote.dto.ModelComparisonDailyDto
import com.example.data.remote.dto.ModelComparisonHourlyDto
import com.example.data.remote.dto.OpenMeteoModelComparisonResponse
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Multi-model meteorological confidence & consensus engine.
 *
 * Evaluates up to 4 independent global NWP models (ECMWF, ICON, GFS, GEM) across
 * temperature max/min, precipitation probability & volume (dry-trace aware),
 * wind speed & gusts, and 24-hour trajectory stability. Uses MAD-based outlier
 * detection to dampen erratic runs and enforces honest missing-data coverage caps.
 */
object ForecastConfidenceEvaluator {

    internal data class ModelSpec(
        val id: String,
        val label: String,
        val shortCode: String,
        val baseWeight: Double,
        val shortRangeWeight: Double
    )

    internal val MODELS = listOf(
        ModelSpec("ecmwf", "Europeu", "ECMWF", baseWeight = 0.34, shortRangeWeight = 0.30),
        ModelSpec("icon", "Alemão", "ICON", baseWeight = 0.24, shortRangeWeight = 0.30),
        ModelSpec("gfs", "Americano", "GFS", baseWeight = 0.22, shortRangeWeight = 0.22),
        ModelSpec("gem", "Canadense", "GEM", baseWeight = 0.20, shortRangeWeight = 0.18)
    )

    private const val OUTLIER_WEIGHT_FACTOR = 0.35

    fun evaluate(
        response: OpenMeteoModelComparisonResponse?,
        todayIsoDate: String? = null,
        consensusApplied: Boolean = false
    ): ForecastConfidence? {
        val daily = response?.daily ?: return null
        val times = daily.time.orEmpty()
        if (times.isEmpty()) return null

        val todayIdx = if (!todayIsoDate.isNullOrBlank()) {
            times.indexOfFirst { it.startsWith(todayIsoDate) }.takeIf { it >= 0 } ?: 0
        } else 0

        val todayModels = extractDayModels(daily, todayIdx)
        if (todayModels.size < 2) return null

        val adjustedToday = markAndReweightOutliers(todayModels)
        val hourlyStability = evaluateHourlyStability(response.hourly, todayIsoDate)

        // Build per-day confidence across available forecast horizon (up to 7 days)
        val dailyConfidences = times.drop(todayIdx).take(7).mapIndexedNotNull { offset, isoDate ->
            val idx = todayIdx + offset
            val dayModels = extractDayModels(daily, idx)
            if (dayModels.size < 2) return@mapIndexedNotNull null
            val adjusted = markAndReweightOutliers(dayModels)
            val metrics = computeDayMetrics(
                models = adjusted,
                hourlyStabilityScore = if (offset == 0) hourlyStability else null,
                enforceFullCoveragePenalty = true
            )
            DayConfidence(
                isoDate = isoDate,
                scorePercent = metrics.scorePercent,
                level = metrics.level,
                modelsCount = adjusted.size,
                tempSpreadC = metrics.tempMaxSpreadC,
                rainProbSpread = metrics.rainProbSpread,
                rainSumSpreadMm = metrics.rainSumSpreadMm,
                windSpreadKmh = metrics.windSpreadKmh,
                consensusTempMaxC = weightedMean(adjusted.map { it.tempMaxC to it.weight }),
                consensusTempMinC = weightedMean(adjusted.mapNotNull { m -> m.tempMinC?.let { it to m.weight } }),
                consensusRainProb = weightedMean(adjusted.mapNotNull { m -> m.rainProb?.toDouble()?.let { it to m.weight } })
                    ?.roundToInt()?.coerceIn(0, 100),
                consensusRainSumMm = weightedMean(adjusted.mapNotNull { m -> m.rainSumMm?.let { it to m.weight } })
                    ?.coerceAtLeast(0.0)
            )
        }

        val todayMetrics = computeDayMetrics(
            models = adjustedToday,
            hourlyStabilityScore = hourlyStability,
            enforceFullCoveragePenalty = true
        )

        val ecmwf = adjustedToday.find { it.id == "ecmwf" } ?: adjustedToday.first()
        val gfs = adjustedToday.find { it.id == "gfs" } ?: adjustedToday.getOrNull(1)
        val outlier = adjustedToday.firstOrNull { it.isOutlier }

        val summary = buildRichSummary(
            level = todayMetrics.level,
            modelsCount = adjustedToday.size,
            tempSpreadC = todayMetrics.tempMaxSpreadC,
            rainProbSpread = todayMetrics.rainProbSpread,
            rainSumSpreadMm = todayMetrics.rainSumSpreadMm,
            allDry = todayMetrics.allDry,
            outlierLabel = outlier?.label,
            consensusApplied = consensusApplied,
            coveragePercent = todayMetrics.coveragePercent
        )

        return ForecastConfidence(
            level = todayMetrics.level,
            summary = summary,
            tempDiffC = todayMetrics.tempMaxSpreadC,
            rainProbDiff = todayMetrics.rainProbSpread,
            primaryModelTempMaxC = ecmwf.tempMaxC,
            secondaryModelTempMaxC = gfs?.tempMaxC,
            primaryModelRainProb = ecmwf.rainProb,
            secondaryModelRainProb = gfs?.rainProb,
            scorePercent = todayMetrics.scorePercent,
            dataCoveragePercent = todayMetrics.coveragePercent,
            modelsCount = adjustedToday.size,
            rainSumDiffMm = todayMetrics.rainSumSpreadMm,
            tempMinDiffC = todayMetrics.tempMinSpreadC,
            windDiffKmh = todayMetrics.windSpreadKmh,
            models = adjustedToday,
            dailyConfidence = dailyConfidences,
            breakdown = ConfidenceMetricBreakdown(
                temperatureScore = todayMetrics.temperatureScore,
                rainScore = todayMetrics.rainScore,
                windScore = todayMetrics.windScore,
                hourlyStabilityScore = hourlyStability,
                coveragePercent = todayMetrics.coveragePercent
            ),
            consensusApplied = consensusApplied,
            outlierModelLabel = outlier?.label
        )
    }

    /**
     * Legacy-friendly 2-model builder preserved for unit tests and simple comparisons.
     */
    fun buildConfidence(
        ecmwfTempMaxC: Double,
        gfsTempMaxC: Double,
        ecmwfRainProb: Int?,
        gfsRainProb: Int?,
        tempDiffC: Double = abs(ecmwfTempMaxC - gfsTempMaxC),
        rainProbDiff: Int = if (ecmwfRainProb != null && gfsRainProb != null) abs(ecmwfRainProb - gfsRainProb) else 0,
        ecmwfRainSumMm: Double? = null,
        gfsRainSumMm: Double? = null
    ): ForecastConfidence {
        val models = listOf(
            ModelForecastSummary(
                id = "ecmwf",
                label = "Europeu",
                shortCode = "ECMWF",
                weight = 0.58,
                tempMaxC = ecmwfTempMaxC,
                rainProb = ecmwfRainProb?.coerceIn(0, 100),
                rainSumMm = ecmwfRainSumMm?.takeIf { it.isFinite() && it >= 0.0 }
            ),
            ModelForecastSummary(
                id = "gfs",
                label = "Americano",
                shortCode = "GFS",
                weight = 0.42,
                tempMaxC = gfsTempMaxC,
                rainProb = gfsRainProb?.coerceIn(0, 100),
                rainSumMm = gfsRainSumMm?.takeIf { it.isFinite() && it >= 0.0 }
            )
        )

        val tempScore = scoreTemperatureSpread(tempDiffC)
        val hasRainProb = ecmwfRainProb != null && gfsRainProb != null
        val rainSumDiff = if (ecmwfRainSumMm != null && gfsRainSumMm != null) {
            abs(ecmwfRainSumMm - gfsRainSumMm)
        } else 0.0
        val allDry = ecmwfRainSumMm != null && gfsRainSumMm != null &&
            maxOf(ecmwfRainSumMm, gfsRainSumMm) < 0.8

        val rainScore = if (hasRainProb) {
            scoreRainAgreement(
                probSpread = rainProbDiff,
                sumSpreadMm = if (ecmwfRainSumMm != null && gfsRainSumMm != null) rainSumDiff else null,
                allDry = allDry
            )
        } else {
            null
        }

        val rawScore = when {
            rainScore != null -> (tempScore * 0.48 + rainScore * 0.52).roundToInt()
            else -> minOf(tempScore, 78)
        }.let { score ->
            // A severe conflict in either rain (e.g. dry vs heavy storm) or temperature
            // must not be masked by agreement on the other metric.
            val hasSevereConflict = tempScore <= 25 || (rainScore != null && rainScore <= 25)
            if (hasSevereConflict) minOf(score, 48) else score
        }.coerceIn(0, 100)

        val level = classifyScore(rawScore)
        val summary = when (level) {
            ConfidenceLevel.HIGH -> "Modelos concordam bem na previsão de hoje."
            ConfidenceLevel.MEDIUM -> "Pequena variação possível em temperatura ou chuva."
            ConfidenceLevel.LOW -> "Cenário instável — vale acompanhar atualizações."
        }
        val coverage = when {
            hasRainProb && ecmwfRainSumMm != null && gfsRainSumMm != null -> 75
            hasRainProb -> 50
            else -> 25
        }

        return ForecastConfidence(
            level = level,
            summary = summary,
            tempDiffC = tempDiffC,
            rainProbDiff = if (hasRainProb) rainProbDiff else 0,
            primaryModelTempMaxC = ecmwfTempMaxC,
            secondaryModelTempMaxC = gfsTempMaxC,
            primaryModelRainProb = ecmwfRainProb,
            secondaryModelRainProb = gfsRainProb,
            scorePercent = rawScore,
            dataCoveragePercent = coverage,
            modelsCount = 2,
            rainSumDiffMm = rainSumDiff,
            models = models,
            breakdown = ConfidenceMetricBreakdown(
                temperatureScore = tempScore,
                rainScore = rainScore ?: 50,
                windScore = null,
                hourlyStabilityScore = null,
                coveragePercent = coverage
            )
        )
    }

    internal fun extractDayModels(
        daily: ModelComparisonDailyDto,
        idx: Int
    ): List<ModelForecastSummary> {
        val list = mutableListOf<ModelForecastSummary>()

        fun addIfValid(
            spec: ModelSpec,
            tempMax: List<Double?>?,
            tempMin: List<Double?>?,
            rainProb: List<Int?>?,
            rainSum: List<Double?>?,
            windMax: List<Double?>?,
            windGust: List<Double?>?
        ) {
            val tMax = tempMax?.getOrNull(idx)
                ?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }
                ?: return
            val tMin = tempMin?.getOrNull(idx)
                ?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }
                ?.let { minOf(it, tMax) }
            val rProb = rainProb?.getOrNull(idx)?.coerceIn(0, 100)
            val rSum = rainSum?.getOrNull(idx)
                ?.takeIf { it.isFinite() && it in 0.0..1000.0 }
            val wMax = windMax?.getOrNull(idx)
                ?.takeIf { it.isFinite() && it in 0.0..450.0 }
            val wGust = windGust?.getOrNull(idx)
                ?.takeIf { it.isFinite() && it in 0.0..450.0 }

            list.add(
                ModelForecastSummary(
                    id = spec.id,
                    label = spec.label,
                    shortCode = spec.shortCode,
                    weight = spec.baseWeight,
                    tempMaxC = tMax,
                    tempMinC = tMin,
                    rainProb = rProb,
                    rainSumMm = rSum,
                    windMaxKmh = wMax,
                    windGustMaxKmh = wGust
                )
            )
        }

        addIfValid(
            MODELS[0], daily.tempMaxEcmwf, daily.tempMinEcmwf,
            daily.rainProbEcmwf, daily.rainSumEcmwf, daily.windMaxEcmwf, daily.windGustMaxEcmwf
        )
        addIfValid(
            MODELS[1], daily.tempMaxIcon, daily.tempMinIcon,
            daily.rainProbIcon, daily.rainSumIcon, daily.windMaxIcon, daily.windGustMaxIcon
        )
        addIfValid(
            MODELS[2], daily.tempMaxGfs, daily.tempMinGfs,
            daily.rainProbGfs, daily.rainSumGfs, daily.windMaxGfs, daily.windGustMaxGfs
        )
        addIfValid(
            MODELS[3], daily.tempMaxGem, daily.tempMinGem,
            daily.rainProbGem, daily.rainSumGem, daily.windMaxGem, daily.windGustMaxGem
        )

        return list
    }

    /**
     * Detects outlier models using Median Absolute Deviation (MAD) when >= 3 models exist.
     * Dampens outlier weight so a single erratic model run cannot skew consensus or confidence.
     */
    internal fun markAndReweightOutliers(models: List<ModelForecastSummary>): List<ModelForecastSummary> {
        if (models.size < 3) return normalizeWeights(models)

        val temps = models.map { it.tempMaxC }
        val tempMed = median(temps)
        val tempMad = median(temps.map { abs(it - tempMed) }).coerceAtLeast(0.4)

        val rainSums = models.mapNotNull { it.rainSumMm }
        val hasEnoughRain = rainSums.size >= 3
        val rainMed = if (hasEnoughRain) median(rainSums) else 0.0
        val rainMad = if (hasEnoughRain) median(rainSums.map { abs(it - rainMed) }).coerceAtLeast(1.0) else 1.0

        val flagged = models.map { m ->
            val tempDev = abs(m.tempMaxC - tempMed)
            val isTempOutlier = tempDev > 2.8 && tempDev > (tempMad * 2.5)
            val isRainOutlier = if (hasEnoughRain && m.rainSumMm != null) {
                val rDev = abs(m.rainSumMm - rainMed)
                rDev > 8.0 && rDev > (rainMad * 3.0)
            } else false

            val outlier = isTempOutlier || isRainOutlier
            m.copy(
                weight = if (outlier) m.weight * OUTLIER_WEIGHT_FACTOR else m.weight,
                isOutlier = outlier
            )
        }

        // Safety: never flag everyone as outlier
        val finalList = if (flagged.count { !it.isOutlier } >= 2) flagged else models.map { it.copy(isOutlier = false) }
        return normalizeWeights(finalList)
    }

    private fun normalizeWeights(models: List<ModelForecastSummary>): List<ModelForecastSummary> {
        val total = models.sumOf { it.weight }.takeIf { it > 0.0 } ?: return models
        return models.map { it.copy(weight = it.weight / total) }
    }

    private data class ComputedMetrics(
        val scorePercent: Int,
        val level: ConfidenceLevel,
        val temperatureScore: Int,
        val rainScore: Int,
        val windScore: Int?,
        val coveragePercent: Int,
        val tempMaxSpreadC: Double,
        val tempMinSpreadC: Double,
        val rainProbSpread: Int,
        val rainSumSpreadMm: Double,
        val windSpreadKmh: Double,
        val allDry: Boolean
    )

    private fun computeDayMetrics(
        models: List<ModelForecastSummary>,
        hourlyStabilityScore: Int?,
        enforceFullCoveragePenalty: Boolean
    ): ComputedMetrics {
        val tempMaxSpread = robustSpread(models.map { it.tempMaxC to it.isOutlier })
        val tempMaxStd = weightedStdDev(models.map { it.tempMaxC to it.weight })
        val tempMinPairs = models.mapNotNull { m -> m.tempMinC?.let { it to m.isOutlier } }
        val tempMinSpread = if (tempMinPairs.size >= 2) robustSpread(tempMinPairs) else 0.0

        val tempMaxScore = scoreTemperatureSpread(maxOf(tempMaxSpread * 0.72, tempMaxStd * 1.45))
        val temperatureScore = if (tempMinPairs.size >= 2) {
            (tempMaxScore * 0.70 + scoreTemperatureSpread(tempMinSpread) * 0.30).roundToInt()
        } else tempMaxScore

        val rainProbPairs = models.mapNotNull { m -> m.rainProb?.toDouble()?.let { it to m.isOutlier } }
        val hasRainProb = rainProbPairs.size >= 2
        val rainProbSpread = if (hasRainProb) robustSpread(rainProbPairs).roundToInt() else 0

        val rainSumPairs = models.mapNotNull { m -> m.rainSumMm?.let { it to m.isOutlier } }
        val hasRainSum = rainSumPairs.size >= 2
        val rainSumSpread = if (hasRainSum) robustSpread(rainSumPairs) else 0.0
        val allDry = hasRainSum && rainSumPairs.all { (mm, outlier) -> outlier || mm < 0.8 }

        val rainScore = when {
            hasRainProb && hasRainSum -> scoreRainAgreement(rainProbSpread, rainSumSpread, allDry)
            hasRainProb -> scoreRainAgreement(rainProbSpread, null, allDry = false)
            hasRainSum -> scoreRainVolumeOnly(rainSumSpread, allDry)
            else -> 55
        }

        val windPairs = models.mapNotNull { m -> m.windMaxKmh?.let { it to m.isOutlier } }
        val hasWind = windPairs.size >= 2
        val windSpread = if (hasWind) robustSpread(windPairs) else 0.0
        val windScore = if (hasWind) scoreWindSpread(windSpread) else null

        // Honest data coverage across the 4 key dimensions (+ model breadth bonus)
        var covered = 1 // tempMax always present
        if (tempMinPairs.size >= 2) covered++
        if (hasRainProb) covered++
        if (hasRainSum) covered++
        if (hasWind) covered++
        val variableCoverage = (covered / 5.0 * 100.0).roundToInt()
        val modelBreadthFactor = when {
            models.size >= 4 -> 1.0
            models.size == 3 -> 0.96
            else -> 0.90
        }
        val coveragePercent = (variableCoverage * modelBreadthFactor).roundToInt().coerceIn(20, 100)

        // Weighted composite score
        var weightedSum = temperatureScore * 0.36
        var totalWeight = 0.36

        if (hasRainProb || hasRainSum) {
            weightedSum += rainScore * 0.42
            totalWeight += 0.42
        }
        if (windScore != null) {
            weightedSum += windScore * 0.12
            totalWeight += 0.12
        }
        if (hourlyStabilityScore != null) {
            weightedSum += hourlyStabilityScore * 0.10
            totalWeight += 0.10
        }

        var score = (weightedSum / totalWeight).roundToInt()

        // Slight agreement bonus for 3-4 models confirming tight agreement
        if (models.size >= 3 && score >= 75) {
            score = (score + if (models.size >= 4) 3 else 1).coerceAtMost(99)
        }

        // Honest coverage caps: never claim near-100% precision if rain or core models are missing
        if (enforceFullCoveragePenalty) {
            if (!hasRainProb && !hasRainSum) {
                score = minOf(score, 74)
            }
            if (models.size == 2) {
                score = minOf(score, 93)
            }
        }

        // Severe conflict veto: dry-vs-storm or large thermal divergence cannot be masked
        if (temperatureScore <= 25 || ((hasRainProb || hasRainSum) && rainScore <= 25)) {
            score = minOf(score, 48)
        }

        score = score.coerceIn(5, 99)
        return ComputedMetrics(
            scorePercent = score,
            level = classifyScore(score),
            temperatureScore = temperatureScore,
            rainScore = rainScore,
            windScore = windScore,
            coveragePercent = coveragePercent,
            tempMaxSpreadC = tempMaxSpread,
            tempMinSpreadC = tempMinSpread,
            rainProbSpread = rainProbSpread,
            rainSumSpreadMm = rainSumSpread,
            windSpreadKmh = windSpread,
            allDry = allDry
        )
    }

    /**
     * Evaluates hour-by-hour stability across the next 24h to detect front-timing divergence
     * even when daily maximums happen to agree.
     */
    internal fun evaluateHourlyStability(
        hourly: ModelComparisonHourlyDto?,
        todayIsoDate: String?
    ): Int? {
        val times = hourly?.time.orEmpty()
        if (times.isEmpty()) return null

        val startIdx = if (!todayIsoDate.isNullOrBlank()) {
            times.indexOfFirst { it.startsWith(todayIsoDate) }.takeIf { it >= 0 } ?: 0
        } else 0

        val window = times.indices.drop(startIdx).take(24)
        if (window.size < 6) return null

        val hourlyScores = mutableListOf<Double>()
        for (i in window) {
            val temps = listOfNotNull(
                hourly?.tempEcmwf?.getOrNull(i),
                hourly?.tempIcon?.getOrNull(i),
                hourly?.tempGfs?.getOrNull(i),
                hourly?.tempGem?.getOrNull(i)
            ).filter { WeatherSecurityValidator.isPlausibleTemperatureC(it) }

            val probs = listOfNotNull(
                hourly?.rainProbEcmwf?.getOrNull(i),
                hourly?.rainProbIcon?.getOrNull(i),
                hourly?.rainProbGfs?.getOrNull(i),
                hourly?.rainProbGem?.getOrNull(i)
            ).map { it.coerceIn(0, 100).toDouble() }

            val rains = listOfNotNull(
                hourly?.rainMmEcmwf?.getOrNull(i),
                hourly?.rainMmIcon?.getOrNull(i),
                hourly?.rainMmGfs?.getOrNull(i),
                hourly?.rainMmGem?.getOrNull(i)
            ).filter { it.isFinite() && it in 0.0..500.0 }

            if (temps.size >= 2) {
                val tSpread = temps.max() - temps.min()
                val tScore = scoreTemperatureSpread(tSpread).toDouble()
                val rScore = if (probs.size >= 2) {
                    val pSpread = (probs.max() - probs.min()).roundToInt()
                    val mSpread = if (rains.size >= 2) rains.max() - rains.min() else null
                    val dry = rains.size >= 2 && rains.max() < 0.2
                    scoreRainAgreement(pSpread, mSpread, dry).toDouble()
                } else tScore
                hourlyScores.add(tScore * 0.50 + rScore * 0.50)
            }
        }

        if (hourlyScores.size < 4) return null
        return hourlyScores.average().roundToInt().coerceIn(10, 100)
    }

    internal fun classifyScore(score: Int): ConfidenceLevel = when {
        score >= 76 -> ConfidenceLevel.HIGH
        score >= 52 -> ConfidenceLevel.MEDIUM
        else -> ConfidenceLevel.LOW
    }

    private fun scoreTemperatureSpread(spreadC: Double): Int = when {
        spreadC <= 0.5 -> 98
        spreadC <= 1.2 -> lerpScore(spreadC, 0.5, 98.0, 1.2, 88.0)
        spreadC <= 2.2 -> lerpScore(spreadC, 1.2, 88.0, 2.2, 69.0)
        spreadC <= 3.5 -> lerpScore(spreadC, 2.2, 69.0, 3.5, 45.0)
        spreadC <= 5.5 -> lerpScore(spreadC, 3.5, 45.0, 5.5, 18.0)
        else -> 12
    }

    private fun scoreRainAgreement(
        probSpread: Int,
        sumSpreadMm: Double?,
        allDry: Boolean
    ): Int {
        // When all core models agree rainfall is negligible (< 0.8mm),
        // probability swings represent harmless drizzle noise, not real forecast conflict.
        val effectiveProbSpread = if (allDry) (probSpread * 0.35).roundToInt() else probSpread
        val probScore = when {
            effectiveProbSpread <= 10 -> 96
            effectiveProbSpread <= 20 -> lerpScore(effectiveProbSpread.toDouble(), 10.0, 96.0, 20.0, 82.0)
            effectiveProbSpread <= 35 -> lerpScore(effectiveProbSpread.toDouble(), 20.0, 82.0, 35.0, 56.0)
            effectiveProbSpread <= 55 -> lerpScore(effectiveProbSpread.toDouble(), 35.0, 56.0, 55.0, 26.0)
            else -> 14
        }

        if (sumSpreadMm == null) return probScore
        val volScore = scoreRainVolumeOnly(sumSpreadMm, allDry)
        return (probScore * 0.52 + volScore * 0.48).roundToInt().coerceIn(8, 100)
    }

    private fun scoreRainVolumeOnly(sumSpreadMm: Double, allDry: Boolean): Int {
        if (allDry && sumSpreadMm < 0.8) return 96
        return when {
            sumSpreadMm <= 1.0 -> 94
            sumSpreadMm <= 3.0 -> lerpScore(sumSpreadMm, 1.0, 94.0, 3.0, 80.0)
            sumSpreadMm <= 8.0 -> lerpScore(sumSpreadMm, 3.0, 80.0, 8.0, 55.0)
            sumSpreadMm <= 18.0 -> lerpScore(sumSpreadMm, 8.0, 55.0, 18.0, 28.0)
            else -> 14
        }
    }

    private fun scoreWindSpread(spreadKmh: Double): Int = when {
        spreadKmh <= 5.0 -> 96
        spreadKmh <= 12.0 -> lerpScore(spreadKmh, 5.0, 96.0, 12.0, 78.0)
        spreadKmh <= 22.0 -> lerpScore(spreadKmh, 12.0, 78.0, 22.0, 50.0)
        spreadKmh <= 35.0 -> lerpScore(spreadKmh, 22.0, 50.0, 35.0, 22.0)
        else -> 14
    }

    private fun lerpScore(x: Double, x0: Double, y0: Double, x1: Double, y1: Double): Int {
        val t = ((x - x0) / (x1 - x0)).coerceIn(0.0, 1.0)
        return (y0 + (y1 - y0) * t).roundToInt()
    }

    private fun buildRichSummary(
        level: ConfidenceLevel,
        modelsCount: Int,
        tempSpreadC: Double,
        rainProbSpread: Int,
        rainSumSpreadMm: Double,
        allDry: Boolean,
        outlierLabel: String?,
        consensusApplied: Boolean,
        coveragePercent: Int
    ): String {
        val base = when (level) {
            ConfidenceLevel.HIGH ->
                if (consensusApplied) "Consenso firme entre $modelsCount modelos globais."
                else "$modelsCount modelos em forte sintonia para hoje."
            ConfidenceLevel.MEDIUM -> when {
                !allDry && rainSumSpreadMm >= 5.0 ->
                    "Boa concordância térmica, com dúvida no volume de chuva entre modelos."
                tempSpreadC >= 2.2 ->
                    "Modelos divergem um pouco na temperatura de hoje."
                else ->
                    "Pequena oscilação possível em chuva ou vento."
            }
            ConfidenceLevel.LOW ->
                "Cenário instável entre $modelsCount modelos — acompanhe atualizações e radar."
        }
        val notes = mutableListOf<String>()
        if (outlierLabel != null) {
            notes.add("$outlierLabel fora da curva (peso reduzido)")
        }
        if (coveragePercent < 60) {
            notes.add("dados parciais")
        }
        return if (notes.isEmpty()) base else "$base · ${notes.joinToString(" · ")}."
    }

    /** Computes range across non-outlier models (falls back to all models if < 2 non-outliers). */
    private fun robustSpread(entries: List<Pair<Double, Boolean>>): Double {
        if (entries.size < 2) return 0.0
        val core = entries.filter { !it.second }.map { it.first }
        val values = if (core.size >= 2) core else entries.map { it.first }
        return (values.max() - values.min()).coerceAtLeast(0.0)
    }

    internal fun weightedMean(pairs: List<Pair<Double, Double>>): Double? {
        if (pairs.isEmpty()) return null
        val totalW = pairs.sumOf { it.second }
        if (totalW <= 0.0) return null
        return pairs.sumOf { it.first * it.second } / totalW
    }

    private fun weightedStdDev(pairs: List<Pair<Double, Double>>): Double {
        val mean = weightedMean(pairs) ?: return 0.0
        val totalW = pairs.sumOf { it.second }.takeIf { it > 0.0 } ?: return 0.0
        val variance = pairs.sumOf { (v, w) -> w * (v - mean) * (v - mean) } / totalW
        return sqrt(variance.coerceAtLeast(0.0))
    }

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val n = sorted.size
        return if (n % 2 == 1) sorted[n / 2]
        else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
    }
}
