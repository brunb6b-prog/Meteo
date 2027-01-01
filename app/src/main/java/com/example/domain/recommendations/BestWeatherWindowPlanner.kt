package com.example.domain.recommendations

import com.example.domain.forecast.PrecipitationNormalizer
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import kotlin.math.roundToInt

enum class WindowPurpose(val labelPt: String) {
    WALK_OUTDOOR("Caminhada / ar livre"),
    SPORT("Esporte ao ar livre"),
    LAUNDRY("Secar roupas"),
    COMMUTE("Deslocamento"),
    LOW_HEAT("Menor calor")
}

data class BestWeatherWindow(
    val purpose: WindowPurpose,
    val startLabel: String,
    val endLabel: String,
    val justification: String,
    val confidenceNote: String
)

/**
 * Finds continuous favorable intervals in the next 24h for everyday activities.
 * Returns empty results whenever hourly data is insufficient.
 */
object BestWeatherWindowPlanner {

    fun plan(snapshot: WeatherSnapshot): List<BestWeatherWindow> {
        val next24 = snapshot.hourly.drop(1).take(24)
        if (next24.size < 3) return emptyList()
        val confText = snapshot.confidence?.level?.label?.let { "Concordância $it" } ?: "Dados de 1 modelo"

        fun bestSpan(
            purpose: WindowPurpose,
            scorer: (HourlyForecastPoint) -> Double,
            minScore: Double,
            explain: (List<HourlyForecastPoint>) -> String
        ): BestWeatherWindow? {
            var bestStart = -1
            var bestAvg = Double.NEGATIVE_INFINITY
            for (i in 0..(next24.size - 2)) {
                val slice = next24.subList(i, i + 2)
                val avg = slice.map(scorer).average()
                if (avg > bestAvg) {
                    bestAvg = avg
                    bestStart = i
                }
            }
            if (bestStart < 0 || bestAvg < minScore) return null
            val chosen = next24.subList(bestStart, bestStart + 2)
            return BestWeatherWindow(
                purpose = purpose,
                startLabel = chosen.first().hourLabel,
                endLabel = chosen.last().hourLabel,
                justification = explain(chosen),
                confidenceNote = confText
            )
        }

        return listOfNotNull(
            bestSpan(
                purpose = WindowPurpose.WALK_OUTDOOR,
                scorer = { pt ->
                    val rain = PrecipitationNormalizer.normalizeInterval(pt.precipitationProbability, pt.precipitationMm, 60)
                    var s = 100.0 - (rain.probabilityPercent ?: 50) * 1.1
                    if (WeatherCodeMapper.isThunderstorm(pt.weatherCode)) s -= 80
                    if (pt.windGustsKmh >= 40) s -= 25
                    if (pt.uvIndex >= 8) s -= 15
                    if (pt.feelsLikeC !in 14.0..30.0) s -= 18
                    s
                },
                minScore = 45.0,
                explain = { slice ->
                    val avgT = slice.map { it.temperatureC }.average().roundToInt()
                    val maxP = slice.maxOf { it.precipitationProbability }
                    "~${avgT}° e baixa chance de chuva ($maxP%)."
                }
            ),
            bestSpan(
                purpose = WindowPurpose.SPORT,
                scorer = { pt ->
                    var s = 100.0 - pt.precipitationProbability * 1.2
                    if (pt.feelsLikeC > 28) s -= (pt.feelsLikeC - 28) * 6
                    if (pt.uvIndex >= 7) s -= 20
                    if (pt.windSpeedKmh >= 28) s -= 15
                    if (WeatherCodeMapper.isThunderstorm(pt.weatherCode)) s -= 90
                    s
                },
                minScore = 42.0,
                explain = { slice ->
                    val maxFeels = slice.maxOf { it.feelsLikeC }.roundToInt()
                    val maxUv = slice.maxOf { it.uvIndex }.roundToInt()
                    "Sensação até ${maxFeels}°, UV máx. $maxUv."
                }
            ),
            bestSpan(
                purpose = WindowPurpose.LAUNDRY,
                scorer = { pt ->
                    var s = if (pt.isDay) 65.0 else 25.0
                    s -= pt.precipitationProbability * 1.2
                    if (pt.temperatureC >= 22) s += 18
                    if (pt.windSpeedKmh in 6.0..28.0) s += 14
                    if (WeatherCodeMapper.isRainy(pt.weatherCode)) s -= 60
                    s
                },
                minScore = 40.0,
                explain = { slice ->
                    val avgT = slice.map { it.temperatureC }.average().roundToInt()
                    val maxP = slice.maxOf { it.precipitationProbability }
                    "~${avgT}° e chuva máx. $maxP% no período."
                }
            ),
            bestSpan(
                purpose = WindowPurpose.LOW_HEAT,
                scorer = { pt -> 100.0 - pt.feelsLikeC * 2.0 - pt.precipitationProbability * 0.4 },
                minScore = 20.0,
                explain = { slice ->
                    val minFeels = slice.minOf { it.feelsLikeC }.roundToInt()
                    "Menor sensação térmica prevista (~${minFeels}°)."
                }
            )
        )
    }
}
