package com.example.domain.impact

import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import kotlin.math.roundToInt

enum class ImpactCategory(val labelPt: String) {
    COMMUTE("Deslocamentos"),
    OUTDOOR("Atividades externas"),
    VISIBILITY("Visibilidade"),
    COMFORT("Conforto térmico")
}

enum class ImpactLevel(val labelPt: String) {
    FAVORABLE("Favorável"),
    CAUTION("Atenção"),
    UNFAVORABLE("Desfavorável")
}

data class WeatherImpactItem(
    val category: ImpactCategory,
    val level: ImpactLevel,
    val windowLabel: String,
    val explanation: String,
    val confidenceNote: String
)

/**
 * Translates forecast variables into practical day-to-day impacts
 * (commute, outdoor, visibility, comfort) without presenting predictions as guarantees.
 */
object WeatherImpactEngine {

    fun evaluate(snapshot: WeatherSnapshot): List<WeatherImpactItem> {
        val cur = snapshot.current
        val next12 = snapshot.hourly.drop(1).take(12)
        val confText = snapshot.confidence?.level?.label?.let { "Concordância $it" } ?: "Baseado em 1 modelo"

        val maxRainProb = next12.maxOfOrNull { it.precipitationProbability } ?: 0
        val maxRainMm = next12.maxOfOrNull { it.precipitationMm } ?: 0.0
        val hasStorm = next12.any { WeatherCodeMapper.isThunderstorm(it.weatherCode) }
        val maxGust = next12.maxOfOrNull { it.windGustsKmh } ?: cur.windGustsKmh
        val peakUv = maxOf(cur.uvIndex, next12.maxOfOrNull { it.uvIndex } ?: 0.0)
        val aqi = snapshot.airQuality?.europeanAqi

        val commuteLevel = when {
            hasStorm || maxRainMm >= 6.0 || cur.visibilityKm < 2.0 -> ImpactLevel.UNFAVORABLE
            maxRainProb >= 55 || maxGust >= 45.0 || cur.visibilityKm < 5.0 -> ImpactLevel.CAUTION
            else -> ImpactLevel.FAVORABLE
        }
        val commuteText = when (commuteLevel) {
            ImpactLevel.UNFAVORABLE -> "Possibilidade de tempestade, chuva forte ou baixa visibilidade."
            ImpactLevel.CAUTION -> "Pista pode ficar molhada ou com rajadas nas próximas horas."
            ImpactLevel.FAVORABLE -> "Condições favoráveis para deslocamentos nas próximas horas."
        }

        val outdoorLevel = when {
            hasStorm || (aqi != null && aqi >= 80) || cur.feelsLikeC >= 36.0 -> ImpactLevel.UNFAVORABLE
            maxRainProb >= 55 || peakUv >= 8.0 || maxGust >= 40.0 || (aqi != null && aqi >= 55) -> ImpactLevel.CAUTION
            else -> ImpactLevel.FAVORABLE
        }
        val outdoorText = when {
            hasStorm -> "Evite áreas abertas se houver trovoadas."
            aqi != null && aqi >= 80 -> "Qualidade do ar estimada reduzida; prefira ambientes internos."
            cur.feelsLikeC >= 36.0 -> "Calor intenso (${cur.feelsLikeC.roundToInt()}° de sensação); reduza esforço."
            peakUv >= 8.0 -> "Índice UV muito alto (${peakUv.roundToInt()}); proteja-se ao sol."
            maxRainProb >= 55 -> "Chance relevante de chuva ($maxRainProb%) nas próximas 12h."
            else -> "Bom período para atividades ao ar livre."
        }

        val visLevel = when {
            cur.visibilityKm < 2.5 -> ImpactLevel.UNFAVORABLE
            cur.visibilityKm < 6.0 -> ImpactLevel.CAUTION
            else -> ImpactLevel.FAVORABLE
        }
        val visText = when (visLevel) {
            ImpactLevel.UNFAVORABLE -> "Visibilidade reduzida (~${cur.visibilityKm.roundToInt()} km)."
            ImpactLevel.CAUTION -> "Visibilidade moderada (~${cur.visibilityKm.roundToInt()} km)."
            ImpactLevel.FAVORABLE -> "Visibilidade ampla (~${cur.visibilityKm.roundToInt()} km)."
        }

        val comfortLevel = when {
            cur.feelsLikeC >= 35.0 || cur.feelsLikeC <= 8.0 -> ImpactLevel.UNFAVORABLE
            cur.feelsLikeC >= 30.0 || cur.humidityPercent >= 82 || cur.humidityPercent <= 28 -> ImpactLevel.CAUTION
            else -> ImpactLevel.FAVORABLE
        }
        val comfortText = when {
            cur.feelsLikeC >= 35.0 -> "Desconforto térmico por calor (${cur.feelsLikeC.roundToInt()}°)."
            cur.feelsLikeC <= 8.0 -> "Frio acentuado (${cur.feelsLikeC.roundToInt()}° de sensação)."
            cur.humidityPercent >= 82 -> "Ar bastante úmido (${cur.humidityPercent}%), sensação de abafamento."
            cur.humidityPercent <= 28 -> "Ar seco (${cur.humidityPercent}%); reforce a hidratação."
            else -> "Sensação agradável (${cur.feelsLikeC.roundToInt()}°) e umidade em ${cur.humidityPercent}%."
        }

        return listOf(
            WeatherImpactItem(ImpactCategory.COMMUTE, commuteLevel, "Próximas 12h", commuteText, confText),
            WeatherImpactItem(ImpactCategory.OUTDOOR, outdoorLevel, "Próximas 12h", outdoorText, confText),
            WeatherImpactItem(ImpactCategory.VISIBILITY, visLevel, "Agora", visText, "Estimativa local"),
            WeatherImpactItem(ImpactCategory.COMFORT, comfortLevel, "Agora", comfortText, "Observação/estimativa")
        )
    }
}
