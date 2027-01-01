package com.example.domain.forecast

import com.example.domain.model.WeatherSnapshot
import kotlin.math.roundToInt

data class JourneyCheckpoint(
    val label: String,
    val temperatureC: Double,
    val rainProbability: Int,
    val windSpeedKmh: Double,
    val isInterpolated: Boolean
)

data class WeatherJourneySummary(
    val originName: String,
    val destinationName: String,
    val checkpoints: List<JourneyCheckpoint>,
    val note: String
)

/**
 * Estimates weather checkpoints between two saved cities without paid routing APIs.
 * Explicitly labels midpoint values as interpolated estimates (never road measurements).
 */
object WeatherJourneyEvaluator {

    fun compareJourney(
        origin: WeatherSnapshot,
        destination: WeatherSnapshot
    ): WeatherJourneySummary {
        val oRain = origin.hourly.take(3).maxOfOrNull { it.precipitationProbability } ?: 0
        val dRain = destination.hourly.take(3).maxOfOrNull { it.precipitationProbability } ?: 0
        val midTemp = (origin.current.temperatureC + destination.current.temperatureC) / 2.0
        val midRain = ((oRain + dRain) / 2.0).roundToInt()
        val midWind = (origin.current.windSpeedKmh + destination.current.windSpeedKmh) / 2.0

        return WeatherJourneySummary(
            originName = origin.location.name,
            destinationName = destination.location.name,
            checkpoints = listOf(
                JourneyCheckpoint(origin.location.name, origin.current.temperatureC, oRain, origin.current.windSpeedKmh, isInterpolated = false),
                JourneyCheckpoint("Trecho intermediário", midTemp, midRain, midWind, isInterpolated = true),
                JourneyCheckpoint(destination.location.name, destination.current.temperatureC, dRain, destination.current.windSpeedKmh, isInterpolated = false)
            ),
            note = "O ponto intermediário é uma estimativa interpolada entre origem e destino (não é medição da estrada)."
        )
    }
}

data class RegionalCityComparisonItem(
    val cityName: String,
    val regionLabel: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val rainProbNext6h: Int,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val europeanAqi: Int?,
    val deltaFromActiveTempC: Double,
    val fetchedAtEpochMs: Long = 0L,
    val isStale: Boolean = false
)

object RegionalWeatherComparator {

    private const val STALE_THRESHOLD_MS = 3L * 60L * 60L * 1000L

    fun compare(
        active: WeatherSnapshot,
        allCached: Collection<WeatherSnapshot>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<RegionalCityComparisonItem> {
        return allCached
            .distinctBy { it.locationKey }
            .sortedByDescending { it.locationKey == active.locationKey }
            .take(5)
            .map { snap ->
                val rain6 = snap.hourly.take(6).maxOfOrNull { it.precipitationProbability } ?: 0
                val isStale = snap.fetchedAtEpochMs > 0L && (nowEpochMs - snap.fetchedAtEpochMs) > STALE_THRESHOLD_MS
                RegionalCityComparisonItem(
                    cityName = snap.location.name,
                    regionLabel = snap.location.region.ifBlank { snap.location.country },
                    temperatureC = snap.current.temperatureC,
                    feelsLikeC = snap.current.feelsLikeC,
                    rainProbNext6h = rain6,
                    humidityPercent = snap.current.humidityPercent,
                    windSpeedKmh = snap.current.windSpeedKmh,
                    europeanAqi = snap.airQuality?.europeanAqi,
                    deltaFromActiveTempC = snap.current.temperatureC - active.current.temperatureC,
                    fetchedAtEpochMs = snap.fetchedAtEpochMs,
                    isStale = isStale
                )
            }
    }
}
