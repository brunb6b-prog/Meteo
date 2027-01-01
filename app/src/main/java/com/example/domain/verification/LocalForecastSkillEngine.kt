package com.example.domain.verification

import com.example.data.local.ForecastVerificationEntity

data class ModelSkillSummary(
    val modelName: String,
    val sampleCount: Int,
    val tempMaeC: Double,
    val windMaeKmh: Double,
    val rainBrierScore: Double,
    val rainPrecision: Double?,
    val rainRecall: Double?,
    val hasEnoughSamplesForAdaptiveWeights: Boolean
)

/**
 * Evaluates historical local forecast skill (MAE temp/wind, Brier score, precision/recall)
 * per model. Never recommends adaptive weights until [MIN_SAMPLES_FOR_ADAPTIVE] is reached.
 */
object LocalForecastSkillEngine {

    const val MIN_SAMPLES_FOR_ADAPTIVE = 15

    fun summarizeByModel(
        verifications: List<ForecastVerificationEntity>
    ): List<ModelSkillSummary> {
        if (verifications.isEmpty()) return emptyList()
        return verifications
            .groupBy { it.modelName }
            .map { (model, rows) ->
                val count = rows.size
                val tempMae = rows.map { it.tempAbsErrorC }.average()
                val windMae = rows.map { it.windAbsErrorKmh }.average()
                val brier = rows.map { it.brierScore }.average()

                var tp = 0
                var fp = 0
                var fn = 0
                for (row in rows) {
                    val predictedRain = row.rainProbPredicted >= 0.5
                    when {
                        predictedRain && row.rainOccurred -> tp++
                        predictedRain && !row.rainOccurred -> fp++
                        !predictedRain && row.rainOccurred -> fn++
                    }
                }
                val precision = if (tp + fp > 0) tp.toDouble() / (tp + fp) else null
                val recall = if (tp + fn > 0) tp.toDouble() / (tp + fn) else null

                ModelSkillSummary(
                    modelName = model,
                    sampleCount = count,
                    tempMaeC = tempMae,
                    windMaeKmh = windMae,
                    rainBrierScore = brier,
                    rainPrecision = precision,
                    rainRecall = recall,
                    hasEnoughSamplesForAdaptiveWeights = count >= MIN_SAMPLES_FOR_ADAPTIVE
                )
            }
            .sortedBy { it.tempMaeC }
    }

    /**
     * Produces bounded adaptive multipliers only for models backed by enough verified samples.
     * Returns emptyMap() when historical verification is insufficient.
     */
    fun computeSafeAdaptiveMultipliers(
        summaries: List<ModelSkillSummary>
    ): Map<String, Double> {
        val eligible = summaries.filter { it.hasEnoughSamplesForAdaptiveWeights && it.tempMaeC.isFinite() }
        if (eligible.size < 2) return emptyMap()
        val avgMae = eligible.map { it.tempMaeC.coerceAtLeast(0.5) }.average()
        return eligible.associate { summary ->
            val ratio = (avgMae / summary.tempMaeC.coerceAtLeast(0.5)).coerceIn(0.75, 1.25)
            summary.modelName.lowercase() to ratio
        }
    }
}
