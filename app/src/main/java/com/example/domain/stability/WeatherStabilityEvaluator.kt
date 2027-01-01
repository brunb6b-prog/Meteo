package com.example.domain.stability

import com.example.domain.model.ConfidenceLevel
import com.example.domain.model.WeatherSnapshot
import kotlin.math.abs

enum class StabilityStatus(val labelPt: String) {
    STABLE("Cenário estável"),
    POSSIBLE_CHANGES("Algumas mudanças possíveis"),
    UNSTABLE("Cenário instável")
}

data class WeatherStabilityAssessment(
    val status: StabilityStatus,
    val summary: String,
    val factors: List<String>
)

/**
 * Classifies forecast stability separately from calibrated probability or model accuracy.
 * Never fabricates statistical accuracy percentages.
 */
object WeatherStabilityEvaluator {

    fun evaluate(snapshot: WeatherSnapshot): WeatherStabilityAssessment {
        val next24 = snapshot.hourly.drop(1).take(24)
        val factors = mutableListOf<String>()
        var instabilityPoints = 0

        val conf = snapshot.confidence
        if (conf != null) {
            when (conf.level) {
                ConfidenceLevel.LOW -> {
                    instabilityPoints += 2
                    factors.add("Modelos divergem em temperatura ou chuva")
                }
                ConfidenceLevel.MEDIUM -> {
                    instabilityPoints += 1
                    factors.add("Concordância intermediária entre modelos")
                }
                ConfidenceLevel.HIGH -> {
                    factors.add("Boa concordância entre modelos disponíveis")
                }
            }
        } else {
            instabilityPoints += 1
            factors.add("Comparação multimodelo indisponível nesta consulta")
        }

        val rainProbs = next24.map { it.precipitationProbability }
        if (rainProbs.isNotEmpty()) {
            val swing = (rainProbs.maxOrNull() ?: 0) - (rainProbs.minOrNull() ?: 0)
            if (swing >= 55) {
                instabilityPoints += 2
                factors.add("Forte oscilação na chance de chuva nas próximas 24h")
            } else if (swing >= 30) {
                instabilityPoints += 1
                factors.add("Chance de chuva varia ao longo do período")
            }
        }

        val pressureTrend = snapshot.current.pressureTrendHpa3h
        if (pressureTrend != null && abs(pressureTrend) >= 2.5) {
            instabilityPoints += 1
            factors.add("Variação rápida da pressão nas últimas 3h")
        }

        val peakGust = next24.maxOfOrNull { it.windGustsKmh } ?: 0.0
        if (peakGust >= 45.0) {
            instabilityPoints += 1
            factors.add("Rajadas acima de 45 km/h previstas")
        }

        val status = when {
            instabilityPoints >= 4 -> StabilityStatus.UNSTABLE
            instabilityPoints >= 2 -> StabilityStatus.POSSIBLE_CHANGES
            else -> StabilityStatus.STABLE
        }

        val summary = when (status) {
            StabilityStatus.STABLE -> "Condições consistentes ao longo das próximas 24h."
            StabilityStatus.POSSIBLE_CHANGES -> "Há variações previstas; vale rechecar antes de sair."
            StabilityStatus.UNSTABLE -> "Cenário sujeito a mudanças rápidas e maior incerteza."
        }

        return WeatherStabilityAssessment(
            status = status,
            summary = summary,
            factors = factors.take(3)
        )
    }
}
