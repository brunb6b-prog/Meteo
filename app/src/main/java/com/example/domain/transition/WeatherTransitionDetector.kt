package com.example.domain.transition

import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TransitionType(val labelPt: String) {
    RAIN_ONSET("Entrada de chuva"),
    TEMP_DROP("Queda de temperatura"),
    TEMP_RISE("Subida de temperatura"),
    WIND_SURGE("Aumento de vento/rajadas"),
    PRESSURE_SHIFT("Mudança de pressão")
}

data class WeatherTransition(
    val type: TransitionType,
    val timeLabel: String,
    val magnitudeLabel: String,
    val explanation: String,
    val reliabilityNote: String
)

/**
 * Detects meaningful upcoming weather transitions within the next 24h while
 * ignoring routine small oscillations.
 */
object WeatherTransitionDetector {

    fun detect(snapshot: WeatherSnapshot): List<WeatherTransition> {
        val next24 = snapshot.hourly.drop(1).take(24)
        if (next24.isEmpty()) return emptyList()
        val cur = snapshot.current
        val result = mutableListOf<WeatherTransition>()
        val confidenceLabel = snapshot.confidence?.level?.label ?: "Sem comparação multimodelo"

        // 1. Rain onset (only if not already raining significantly)
        val currentlyWet = cur.precipitationMm >= 0.4 || WeatherCodeMapper.isRainy(cur.weatherCode)
        if (!currentlyWet) {
            val onset = next24.firstOrNull { pt ->
                pt.precipitationMm >= 0.6 || pt.precipitationProbability >= 60 || WeatherCodeMapper.isThunderstorm(pt.weatherCode)
            }
            if (onset != null) {
                val storm = WeatherCodeMapper.isThunderstorm(onset.weatherCode)
                result.add(
                    WeatherTransition(
                        type = TransitionType.RAIN_ONSET,
                        timeLabel = onset.hourLabel,
                        magnitudeLabel = "${onset.precipitationProbability}% prob.",
                        explanation = if (storm) {
                            "Possibilidade de trovoadas perto das ${onset.hourLabel}."
                        } else {
                            "Tendência de chuva a partir de ${onset.hourLabel}."
                        },
                        reliabilityNote = "Concordância: $confidenceLabel"
                    )
                )
            }
        }

        // 2. Meaningful temperature drop or rise (>= 5°C vs current)
        val coolest = next24.minByOrNull { it.temperatureC }
        val warmest = next24.maxByOrNull { it.temperatureC }
        if (coolest != null && (cur.temperatureC - coolest.temperatureC) >= 5.0) {
            val drop = (cur.temperatureC - coolest.temperatureC).roundToInt()
            result.add(
                WeatherTransition(
                    type = TransitionType.TEMP_DROP,
                    timeLabel = coolest.hourLabel,
                    magnitudeLabel = "-${drop}°C",
                    explanation = "Temperatura cai cerca de ${drop}°C até ${coolest.hourLabel} (${coolest.temperatureC.roundToInt()}°C).",
                    reliabilityNote = "Concordância: $confidenceLabel"
                )
            )
        } else if (warmest != null && (warmest.temperatureC - cur.temperatureC) >= 6.0) {
            val rise = (warmest.temperatureC - cur.temperatureC).roundToInt()
            result.add(
                WeatherTransition(
                    type = TransitionType.TEMP_RISE,
                    timeLabel = warmest.hourLabel,
                    magnitudeLabel = "+${rise}°C",
                    explanation = "Aquecimento previsto de ${rise}°C até ${warmest.hourLabel} (${warmest.temperatureC.roundToInt()}°C).",
                    reliabilityNote = "Concordância: $confidenceLabel"
                )
            )
        }

        // 3. Wind or gust surge
        val peakGust = next24.maxByOrNull { it.windGustsKmh }
        if (peakGust != null && (peakGust.windGustsKmh - cur.windGustsKmh) >= 18.0 && peakGust.windGustsKmh >= 35.0) {
            result.add(
                WeatherTransition(
                    type = TransitionType.WIND_SURGE,
                    timeLabel = peakGust.hourLabel,
                    magnitudeLabel = "${peakGust.windGustsKmh.roundToInt()} km/h",
                    explanation = "Rajadas podem subir para ~${peakGust.windGustsKmh.roundToInt()} km/h por volta de ${peakGust.hourLabel}.",
                    reliabilityNote = "Concordância: $confidenceLabel"
                )
            )
        }

        // 4. Rapid barometric shift
        val trend = cur.pressureTrendHpa3h
        if (trend != null && abs(trend) >= 2.5) {
            val direction = if (trend < 0) "queda" else "subida"
            val meaning = if (trend < 0) "sinaliza possível aproximação de instabilidade." else "indica tendência de tempo mais firme."
            result.add(
                WeatherTransition(
                    type = TransitionType.PRESSURE_SHIFT,
                    timeLabel = "Últimas 3h",
                    magnitudeLabel = String.format(java.util.Locale.forLanguageTag("pt-BR"), "%+.1f hPa", trend),
                    explanation = "Rápida $direction de pressão — $meaning",
                    reliabilityNote = "Tendência barométrica local"
                )
            )
        }

        return result.take(4)
    }
}
