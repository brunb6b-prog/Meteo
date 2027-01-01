package com.example.domain.explainability

import com.example.core.provenance.DataNature
import com.example.core.provenance.WeatherSourceMetadata
import com.example.domain.model.ConfidenceLevel
import com.example.domain.model.WeatherSnapshot
import kotlin.math.abs

data class ForecastExplanation(
    val headline: String,
    val reasons: List<String>,
    val limitations: List<String>,
    val sources: List<WeatherSourceMetadata>
)

/**
 * Generates clear, local Portuguese explanations of why a forecast looks the way it does,
 * explicitly separating model agreement, stability, and limitations.
 */
object WeatherExplainabilityEngine {

    fun explain(snapshot: WeatherSnapshot): ForecastExplanation {
        val reasons = mutableListOf<String>()
        val limitations = mutableListOf<String>()
        val conf = snapshot.confidence
        val next12 = snapshot.hourly.drop(1).take(12)
        val maxRainProb = next12.maxOfOrNull { it.precipitationProbability } ?: 0
        val rainSum12 = next12.sumOf { it.precipitationMm }

        if (maxRainProb >= 55) {
            reasons.add("Chuva prevista com até $maxRainProb% de probabilidade nas próximas 12h (volume estimado de ~${String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", rainSum12)} mm).")
        } else {
            reasons.add("Baixo potencial de chuva nas próximas 12h (máximo de $maxRainProb%).")
        }

        if (conf != null) {
            when (conf.level) {
                ConfidenceLevel.HIGH -> reasons.add("Os ${conf.modelsCount} modelos consultados concordam bem em temperatura e chuva.")
                ConfidenceLevel.MEDIUM -> reasons.add("Há divergência moderada entre modelos (diferença de até ${String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", conf.tempDiffC)}°C).")
                ConfidenceLevel.LOW -> {
                    reasons.add("Os ${conf.modelsCount} modelos discordam de forma relevante (até ${String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", conf.tempDiffC)}°C ou ${conf.rainProbDiff}% em chuva).")
                    limitations.add("Divergência entre modelos indica maior incerteza; isso não é um percentual de erro calibrado.")
                }
            }
        } else {
            limitations.add("Apenas 1 fonte/modelo respondeu nesta consulta; concordância multimodelo indisponível.")
        }

        snapshot.current.pressureTrendHpa3h?.let { trend ->
            if (abs(trend) >= 2.0) {
                reasons.add("Pressão variou ${String.format(java.util.Locale.forLanguageTag("pt-BR"), "%+.1f", trend)} hPa nas últimas 3h.")
            }
        }

        if (snapshot.airQuality != null) {
            limitations.add("Qualidade do ar (AQI EU/US) e pólen são estimativas de modelo regional, não estações físicas no quarteirão.")
        }
        if (snapshot.historicalAvgMaxC != null) {
            limitations.add("A comparação de 5 anos é uma referência histórica recente (reanálise), não uma normal climatológica de 30 anos.")
        }
        if (snapshot.isFromCache) {
            limitations.add("Exibindo dados salvos localmente até a próxima atualização bem-sucedida.")
        }

        val headline = when {
            snapshot.isFromCache -> "Previsão exibida a partir do cache local"
            conf?.level == ConfidenceLevel.LOW -> "Cenário com maior incerteza entre modelos"
            maxRainProb >= 60 -> "Sinal consistente de chuva nas próximas horas"
            else -> "Panorama baseado em dados atuais e multimodelo"
        }

        val sources = buildList {
            add(
                WeatherSourceMetadata(
                    sourceName = snapshot.sourceName,
                    modelName = snapshot.modelLabel ?: "AUTO",
                    nature = if (snapshot.isFromCache) DataNature.ESTIMATED else DataNature.FORECAST,
                    fetchedAtEpochMs = snapshot.fetchedAtEpochMs,
                    timezoneId = snapshot.location.timezone,
                    unitLabel = "°C / mm / km/h"
                )
            )
            if (snapshot.airQuality != null) {
                add(
                    WeatherSourceMetadata(
                        sourceName = "Open-Meteo Air Quality",
                        nature = DataNature.ESTIMATED,
                        fetchedAtEpochMs = snapshot.fetchedAtEpochMs,
                        timezoneId = snapshot.location.timezone,
                        unitLabel = "AQI EU/US · µg/m³"
                    )
                )
            }
            if (snapshot.historicalAvgMaxC != null) {
                add(
                    WeatherSourceMetadata(
                        sourceName = "Open-Meteo Archive (5 anos)",
                        nature = DataNature.REANALYSIS,
                        fetchedAtEpochMs = snapshot.fetchedAtEpochMs,
                        timezoneId = snapshot.location.timezone,
                        unitLabel = "°C"
                    )
                )
            }
        }

        return ForecastExplanation(
            headline = headline,
            reasons = reasons.take(4),
            limitations = limitations.take(3),
            sources = sources
        )
    }
}
