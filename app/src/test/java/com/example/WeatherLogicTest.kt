package com.example

import com.example.domain.model.AlertSeverity
import com.example.domain.model.AlertThresholds
import com.example.domain.model.CurrentConditions
import com.example.domain.model.DefaultLocations
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.PreventiveAlertEvaluator
import com.example.domain.model.PreventiveAlertType
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherSnapshot
import com.example.domain.model.WindUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherLogicTest {

    @Test
    fun `converts temperatures and winds cleanly`() {
        assertEquals("20°", HumanSummaryGenerator.formatTemperature(20.0, TemperatureUnit.CELSIUS))
        assertEquals("68°", HumanSummaryGenerator.formatTemperature(20.0, TemperatureUnit.FAHRENHEIT))
        assertEquals("36 km/h", HumanSummaryGenerator.formatWind(36.0, WindUnit.KMH))
        assertTrue(HumanSummaryGenerator.formatWind(36.0, WindUnit.MS).contains("m/s"))
    }

    @Test
    fun `builds crisp rain human summary and rain window`() {
        val hourly = List(12) { idx ->
            HourlyForecastPoint(
                isoTime = "2026-12-25T${String.format("%02d", idx)}:00",
                hourLabel = if (idx == 0) "Agora" else "${String.format("%02d", idx)}:00",
                temperatureC = 23.0,
                feelsLikeC = 24.0,
                precipitationProbability = if (idx == 3) 85 else 10,
                precipitationMm = if (idx == 3) 9.5 else 0.0,
                weatherCode = if (idx == 3) 65 else 2,
                windSpeedKmh = 14.0,
                windGustsKmh = 22.0,
                uvIndex = 3.0,
                isDay = true
            )
        }
        val current = CurrentConditions(
            temperatureC = 23.0,
            feelsLikeC = 24.0,
            humidityPercent = 65,
            precipitationMm = 0.0,
            weatherCode = 2,
            cloudCoverPercent = 50,
            pressureHpa = 1012.0,
            windSpeedKmh = 14.0,
            windGustsKmh = 22.0,
            windDirectionDeg = 120,
            isDay = true
        )

        val window = HumanSummaryGenerator.computeRainWindow(hourly)
        assertTrue(window.hasRainSoon)
        assertEquals("03:00", window.peakTimeLabel)

        val summary = HumanSummaryGenerator.buildHeroSummary(current, hourly, null, TemperatureUnit.CELSIUS)
        assertTrue(summary.contains("03:00"))
        assertTrue(summary.contains("guarda-chuva"))
    }

    @Test
    fun `evaluates preventive alerts objectively with mandatory disclaimer`() {
        val snapshot = WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = 32.0,
                feelsLikeC = 37.5,
                humidityPercent = 58,
                precipitationMm = 0.0,
                weatherCode = 2,
                cloudCoverPercent = 40,
                pressureHpa = 1009.0,
                windSpeedKmh = 28.0,
                windGustsKmh = 62.0,
                windDirectionDeg = 310,
                isDay = true,
                uvIndex = 9.0
            ),
            hourly = listOf(
                HourlyForecastPoint(
                    isoTime = "2026-12-25T15:00",
                    hourLabel = "15:00",
                    temperatureC = 32.0,
                    feelsLikeC = 37.5,
                    precipitationProbability = 90,
                    precipitationMm = 14.0,
                    weatherCode = 95,
                    windSpeedKmh = 35.0,
                    windGustsKmh = 62.0,
                    uvIndex = 9.0,
                    isDay = true
                )
            ),
            daily = emptyList(),
            airQuality = null,
            fetchedAtEpochMs = System.currentTimeMillis()
        )

        val alerts = PreventiveAlertEvaluator.evaluate(snapshot, AlertThresholds())
        assertEquals(4, alerts.size)
        assertEquals(PreventiveAlertType.THUNDERSTORM, alerts.first().type)
        assertEquals(AlertSeverity.HIGH, alerts.first().severity)
        alerts.forEach { alert ->
            assertTrue(alert.disclaimer.contains("não substitui", ignoreCase = true))
        }

        // Turning off storm and heat/UV suppresses them deterministically
        val filtered = PreventiveAlertEvaluator.evaluate(
            snapshot,
            AlertThresholds(stormEnabled = false, heatUvEnabled = false)
        )
        assertFalse(filtered.any { it.type == PreventiveAlertType.THUNDERSTORM })
        assertFalse(filtered.any { it.type == PreventiveAlertType.HEAT_UV })
    }
}
