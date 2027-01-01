package com.example

import com.example.core.time.WeatherTimeNormalizer
import com.example.data.local.ForecastArchiveEntity
import com.example.data.local.WeatherObservationEntity
import com.example.domain.explainability.WeatherExplainabilityEngine
import com.example.domain.forecast.RegionalWeatherComparator
import com.example.domain.forecast.WeatherJourneyEvaluator
import com.example.domain.impact.ImpactCategory
import com.example.domain.impact.ImpactLevel
import com.example.domain.impact.WeatherImpactEngine
import com.example.domain.model.AlertLifecycleManager
import com.example.domain.model.AlertSeverity
import com.example.domain.model.ConfidenceLevel
import com.example.domain.model.CurrentConditions
import com.example.domain.model.DefaultLocations
import com.example.domain.model.ForecastConfidence
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.OfficialAlert
import com.example.domain.model.WeatherSnapshot
import com.example.domain.recommendations.BestWeatherWindowPlanner
import com.example.domain.stability.StabilityStatus
import com.example.domain.stability.WeatherStabilityEvaluator
import com.example.domain.transition.TransitionType
import com.example.domain.transition.WeatherTransitionDetector
import com.example.domain.verification.ForecastVerificationEngine
import com.example.domain.verification.LocalForecastSkillEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtmosIntelligenceV28Test {

    private fun sampleSnapshot(
        tempC: Double = 26.0,
        rainProb: Int = 10,
        rainMm: Double = 0.0,
        gustKmh: Double = 15.0,
        pressureTrend: Double? = 0.2,
        confidenceLevel: ConfidenceLevel = ConfidenceLevel.HIGH
    ): WeatherSnapshot {
        val hourly = (0..12).map { idx ->
            HourlyForecastPoint(
                isoTime = "2026-12-31T${(10 + idx).toString().padStart(2, '0')}:00",
                hourLabel = "${(10 + idx).toString().padStart(2, '0')}:00",
                temperatureC = if (idx >= 5) tempC - 6.0 else tempC,
                feelsLikeC = if (idx >= 5) tempC - 6.0 else tempC,
                precipitationProbability = if (idx >= 5) rainProb else 5,
                precipitationMm = if (idx >= 5) rainMm else 0.0,
                weatherCode = if (idx >= 5 && rainMm >= 1.0) 63 else 1,
                windSpeedKmh = if (idx >= 5) gustKmh * 0.7 else 10.0,
                windGustsKmh = if (idx >= 5) gustKmh else 14.0,
                uvIndex = if (idx in 1..4) 6.0 else 1.0,
                isDay = idx in 0..8
            )
        }
        return WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = tempC,
                feelsLikeC = tempC,
                humidityPercent = 55,
                precipitationMm = 0.0,
                weatherCode = 1,
                cloudCoverPercent = 25,
                pressureHpa = 1014.0,
                windSpeedKmh = 10.0,
                windGustsKmh = 14.0,
                windDirectionDeg = 110,
                isDay = true,
                uvIndex = 5.0,
                visibilityKm = 10.0,
                pressureTrendHpa3h = pressureTrend
            ),
            hourly = hourly,
            daily = emptyList(),
            airQuality = null,
            fetchedAtEpochMs = 1_700_000_000_000L,
            confidence = ForecastConfidence(
                level = confidenceLevel,
                summary = "Resumo teste",
                tempDiffC = if (confidenceLevel == ConfidenceLevel.LOW) 4.2 else 0.8,
                rainProbDiff = if (confidenceLevel == ConfidenceLevel.LOW) 45 else 8,
                primaryModelTempMaxC = tempC,
                secondaryModelTempMaxC = tempC + 0.5,
                primaryModelRainProb = rainProb,
                secondaryModelRainProb = rainProb,
                modelsCount = 4
            )
        )
    }

    @Test
    fun `alert lifecycle expires real space-separated INMET and NWS timestamps`() {
        val now = WeatherTimeNormalizer.parseIsoToEpochMs("2026-12-31 15:00", "America/Sao_Paulo")!!
        val expiredInmet = OfficialAlert(
            id = "inmet_old",
            title = "Chuvas Intensas",
            description = "Desc",
            instruction = "Inst",
            severity = AlertSeverity.MODERATE,
            originAgency = "INMET",
            areaLabel = "SP",
            issuedAtLabel = "2026-12-31 10:00",
            expiresAtLabel = "2026-12-31 14:00",
            safeExternalUrl = null
        )
        val activeInmet = expiredInmet.copy(
            id = "inmet_new",
            expiresAtLabel = "2026-12-31 18:00"
        )
        val filtered = AlertLifecycleManager.sanitizeActiveAlerts(
            alerts = listOf(expiredInmet, activeInmet),
            nowEpochMs = now,
            timezoneId = "America/Sao_Paulo"
        )
        assertEquals(1, filtered.size)
        assertEquals("inmet_new", filtered.first().id)
    }

    @Test
    fun `verification engine rejects mismatched hours and computes MAE and Brier score`() {
        val obs = WeatherObservationEntity(
            locationKey = "loc_a",
            observedAtEpochMs = 1000L,
            validHourKey = "2026-12-31T14",
            temperatureC = 25.0,
            windSpeedKmh = 12.0,
            precipitationMm = 1.2,
            weatherCode = 61,
            humidityPercent = 70,
            pressureHpa = 1012.0,
            sourceName = "Open-Meteo"
        )
        val matching = ForecastArchiveEntity(
            locationKey = "loc_a",
            modelName = "ECMWF",
            generatedAtEpochMs = 500L,
            validHourKey = "2026-12-31T14",
            horizonHours = 4,
            tempC = 27.0,
            windSpeedKmh = 15.0,
            rainProbPercent = 80,
            rainMm = 1.0
        )
        val wrongHour = matching.copy(validHourKey = "2026-12-31T15")
        val wrongLoc = matching.copy(locationKey = "loc_b")

        val verified = ForecastVerificationEngine.verify(listOf(matching, wrongHour, wrongLoc), obs, 2000L)
        assertEquals(1, verified.size)
        assertEquals(2.0, verified.first().tempAbsErrorC, 0.001)
        assertEquals(3.0, verified.first().windAbsErrorKmh, 0.001)
        assertEquals(0.04, verified.first().brierScore, 0.001)
    }

    @Test
    fun `skill engine refuses adaptive weights below sample threshold and enables them when sufficient`() {
        val obs = WeatherObservationEntity(
            locationKey = "loc_a",
            observedAtEpochMs = 1000L,
            validHourKey = "2026-12-31T14",
            temperatureC = 25.0,
            windSpeedKmh = 10.0,
            precipitationMm = 0.0,
            weatherCode = 0,
            humidityPercent = 50,
            pressureHpa = 1015.0,
            sourceName = "Open-Meteo"
        )
        val fewRows = (1..5).flatMap { i ->
            ForecastVerificationEngine.verify(
                listOf(
                    ForecastArchiveEntity(locationKey = "loc_a", modelName = "ECMWF", generatedAtEpochMs = i.toLong(), validHourKey = "2026-12-31T14", horizonHours = 2, tempC = 25.5, windSpeedKmh = 10.0, rainProbPercent = 10, rainMm = 0.0),
                    ForecastArchiveEntity(locationKey = "loc_a", modelName = "GFS", generatedAtEpochMs = i.toLong(), validHourKey = "2026-12-31T14", horizonHours = 2, tempC = 28.0, windSpeedKmh = 12.0, rainProbPercent = 20, rainMm = 0.0)
                ),
                obs,
                2000L
            )
        }
        assertTrue(LocalForecastSkillEngine.computeSafeAdaptiveMultipliers(LocalForecastSkillEngine.summarizeByModel(fewRows)).isEmpty())

        val enoughRows = (1..16).flatMap { i ->
            ForecastVerificationEngine.verify(
                listOf(
                    ForecastArchiveEntity(locationKey = "loc_a", modelName = "ECMWF", generatedAtEpochMs = i.toLong(), validHourKey = "2026-12-31T14", horizonHours = 2, tempC = 25.5, windSpeedKmh = 10.0, rainProbPercent = 10, rainMm = 0.0),
                    ForecastArchiveEntity(locationKey = "loc_a", modelName = "GFS", generatedAtEpochMs = i.toLong(), validHourKey = "2026-12-31T14", horizonHours = 2, tempC = 28.5, windSpeedKmh = 12.0, rainProbPercent = 20, rainMm = 0.0)
                ),
                obs,
                2000L
            )
        }
        val multipliers = LocalForecastSkillEngine.computeSafeAdaptiveMultipliers(LocalForecastSkillEngine.summarizeByModel(enoughRows))
        assertTrue(multipliers["ecmwf"]!! > multipliers["gfs"]!!)
    }

    @Test
    fun `transitions stability impacts explainability and windows work cohesively`() {
        val unstableSnap = sampleSnapshot(
            tempC = 28.0,
            rainProb = 80,
            rainMm = 4.0,
            gustKmh = 52.0,
            pressureTrend = -3.2,
            confidenceLevel = ConfidenceLevel.LOW
        )
        val transitions = WeatherTransitionDetector.detect(unstableSnap)
        assertTrue(transitions.any { it.type == TransitionType.RAIN_ONSET })
        assertTrue(transitions.any { it.type == TransitionType.TEMP_DROP })
        assertTrue(transitions.any { it.type == TransitionType.WIND_SURGE })
        assertTrue(transitions.any { it.type == TransitionType.PRESSURE_SHIFT })

        val stability = WeatherStabilityEvaluator.evaluate(unstableSnap)
        assertEquals(StabilityStatus.UNSTABLE, stability.status)

        val impacts = WeatherImpactEngine.evaluate(unstableSnap)
        assertEquals(ImpactLevel.CAUTION, impacts.first { it.category == ImpactCategory.COMMUTE }.level)

        val heavyRainSnap = sampleSnapshot(
            tempC = 24.0,
            rainProb = 95,
            rainMm = 7.5,
            gustKmh = 55.0,
            pressureTrend = -3.5,
            confidenceLevel = ConfidenceLevel.LOW
        )
        val heavyImpacts = WeatherImpactEngine.evaluate(heavyRainSnap)
        assertEquals(ImpactLevel.UNFAVORABLE, heavyImpacts.first { it.category == ImpactCategory.COMMUTE }.level)

        val explanation = WeatherExplainabilityEngine.explain(unstableSnap)
        assertTrue(explanation.reasons.isNotEmpty())
        assertTrue(explanation.sources.isNotEmpty())

        val calmSnap = sampleSnapshot(tempC = 24.0, rainProb = 5, rainMm = 0.0, gustKmh = 12.0, pressureTrend = 0.1, confidenceLevel = ConfidenceLevel.HIGH)
        assertEquals(StabilityStatus.STABLE, WeatherStabilityEvaluator.evaluate(calmSnap).status)
        assertTrue(BestWeatherWindowPlanner.plan(calmSnap).isNotEmpty())
        assertTrue(BestWeatherWindowPlanner.plan(calmSnap.copy(hourly = emptyList())).isEmpty())
    }

    @Test
    fun `journey marks midpoint interpolated and regional comparator computes delta`() {
        val sp = sampleSnapshot(tempC = 24.0)
        val rj = sp.copy(
            locationKey = "-22.906_-43.172",
            location = com.example.domain.model.WeatherLocation(
                id = "br_rio",
                name = "Rio de Janeiro",
                region = "Rio de Janeiro",
                country = "Brasil",
                countryCode = "BR",
                latitude = -22.9068,
                longitude = -43.1729,
                timezone = "America/Sao_Paulo"
            ),
            current = sp.current.copy(temperatureC = 30.0)
        )
        val journey = WeatherJourneyEvaluator.compareJourney(sp, rj)
        assertEquals(3, journey.checkpoints.size)
        assertFalse(journey.checkpoints[0].isInterpolated)
        assertTrue(journey.checkpoints[1].isInterpolated)
        assertEquals(27.0, journey.checkpoints[1].temperatureC, 0.001)

        val comp = RegionalWeatherComparator.compare(sp, listOf(sp, rj), nowEpochMs = sp.fetchedAtEpochMs + 4L * 60L * 60L * 1000L)
        assertEquals(2, comp.size)
        assertEquals(6.0, comp[1].deltaFromActiveTempC, 0.001)
        assertTrue(comp[1].isStale)
    }

    @Test
    fun `diagnostics exporter produces anonymized json and csv without coordinates and data saver defaults false`() {
        val prefs = com.example.domain.model.UserPreferences()
        assertFalse(prefs.dataSaverEnabled)

        val diag = com.example.data.repository.MemoryDiagnostics(
            observationCount = 12,
            forecastArchiveCount = 24,
            verificationCount = 10
        )
        val snap = sampleSnapshot(tempC = 25.0)
        val json = com.example.core.diagnostics.WeatherDiagnosticsExporter.buildJsonReport(
            diagnostics = diag,
            skillSummaries = emptyList(),
            snapshot = snap
        )
        assertTrue(json.contains("\"observations\": 12"))
        assertTrue(json.contains("\"verifications\": 10"))
        assertFalse(json.contains("latitude"))
        assertFalse(json.contains("longitude"))

        val csv = com.example.core.diagnostics.WeatherDiagnosticsExporter.buildCsvReport(
            diagnostics = diag,
            skillSummaries = emptyList()
        )
        assertTrue(csv.contains("type,name,samples"))
        assertTrue(csv.contains("memory,observations,12"))
        assertFalse(csv.contains("latitude"))
    }
}
