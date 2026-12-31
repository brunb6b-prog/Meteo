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

    @Test
    fun `four-model evaluator detects outlier and keeps consensus robust`() {
        val response = com.example.data.remote.dto.OpenMeteoModelComparisonResponse(
            daily = com.example.data.remote.dto.ModelComparisonDailyDto(
                time = listOf("2026-12-30", "2026-12-31"),
                tempMaxEcmwf = listOf(26.0, 27.0),
                tempMaxIcon = listOf(26.3, 27.2),
                tempMaxGfs = listOf(25.8, 26.8),
                tempMaxGem = listOf(34.0, 27.1), // Erratic outlier today!
                tempMinEcmwf = listOf(18.0, 19.0),
                tempMinIcon = listOf(18.2, 19.1),
                tempMinGfs = listOf(17.9, 18.8),
                tempMinGem = listOf(18.1, 19.0),
                rainProbEcmwf = listOf(20, 40),
                rainProbIcon = listOf(25, 45),
                rainProbGfs = listOf(22, 42),
                rainProbGem = listOf(25, 40),
                rainSumEcmwf = listOf(0.4, 3.0),
                rainSumIcon = listOf(0.5, 3.2),
                rainSumGfs = listOf(0.3, 2.8),
                rainSumGem = listOf(0.4, 3.1),
                windMaxEcmwf = listOf(15.0, 18.0),
                windMaxIcon = listOf(16.0, 17.5),
                windMaxGfs = listOf(14.5, 19.0),
                windMaxGem = listOf(15.5, 18.0)
            )
        )

        val confidence = com.example.domain.model.ForecastConfidenceEvaluator.evaluate(response, "2026-12-30")
        assertTrue(confidence != null)
        confidence!!
        assertEquals(4, confidence.modelsCount)
        assertEquals("Canadense", confidence.outlierModelLabel)
        assertEquals(com.example.domain.model.ConfidenceLevel.HIGH, confidence.level)
        assertTrue(confidence.scorePercent >= 80)
        assertEquals(2, confidence.dailyConfidence.size)
        val consensusMax = confidence.dailyConfidence.first().consensusTempMaxC!!
        // Dampened GEM should not pull consensus near 34C
        assertTrue("Expected robust consensus near 26C, got $consensusMax", consensusMax < 27.5)
    }

    @Test
    fun `dry-trace rain probability noise does not falsely trigger low confidence`() {
        val dryNoisy = com.example.domain.model.ForecastConfidenceEvaluator.buildConfidence(
            ecmwfTempMaxC = 25.0,
            gfsTempMaxC = 25.4,
            ecmwfRainProb = 10,
            gfsRainProb = 48,
            ecmwfRainSumMm = 0.0,
            gfsRainSumMm = 0.3
        )
        assertEquals(com.example.domain.model.ConfidenceLevel.HIGH, dryNoisy.level)

        val realRainConflict = com.example.domain.model.ForecastConfidenceEvaluator.buildConfidence(
            ecmwfTempMaxC = 25.0,
            gfsTempMaxC = 25.4,
            ecmwfRainProb = 10,
            gfsRainProb = 85,
            ecmwfRainSumMm = 0.0,
            gfsRainSumMm = 24.0
        )
        assertTrue(realRainConflict.scorePercent < dryNoisy.scorePercent - 20)
        assertEquals(com.example.domain.model.ConfidenceLevel.LOW, realRainConflict.level)
    }

    @Test
    fun `missing rain data caps confidence honestly`() {
        val response = com.example.data.remote.dto.OpenMeteoModelComparisonResponse(
            daily = com.example.data.remote.dto.ModelComparisonDailyDto(
                time = listOf("2026-12-30"),
                tempMaxEcmwf = listOf(26.0),
                tempMaxGfs = listOf(26.1)
            )
        )
        val confidence = com.example.domain.model.ForecastConfidenceEvaluator.evaluate(response, "2026-12-30")
        assertTrue(confidence != null)
        assertTrue(confidence!!.scorePercent <= 74)
        assertTrue(confidence.dataCoveragePercent < 50)
    }

    @Test
    fun `ensemble blender combines daily and hourly forecasts while preserving invariants`() {
        val baseSnapshot = WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = 24.0,
                feelsLikeC = 24.5,
                humidityPercent = 60,
                precipitationMm = 0.0,
                weatherCode = 2,
                cloudCoverPercent = 30,
                pressureHpa = 1013.0,
                windSpeedKmh = 12.0,
                windGustsKmh = 20.0,
                windDirectionDeg = 90,
                isDay = true
            ),
            hourly = listOf(
                HourlyForecastPoint(
                    isoTime = "2026-12-30T12:00",
                    hourLabel = "Agora",
                    temperatureC = 24.0,
                    feelsLikeC = 25.0,
                    precipitationProbability = 10,
                    precipitationMm = 0.0,
                    weatherCode = 2,
                    windSpeedKmh = 10.0,
                    windGustsKmh = 15.0,
                    uvIndex = 6.0,
                    isDay = true
                )
            ),
            daily = listOf(
                com.example.domain.model.DailyForecastPoint(
                    isoDate = "2026-12-30",
                    dayLabel = "Hoje",
                    shortDate = "30/12",
                    weatherCode = 2,
                    tempMaxC = 24.0,
                    tempMinC = 17.0,
                    feelsLikeMaxC = 25.0,
                    sunriseIso = "",
                    sunsetIso = "",
                    sunriseLabel = "05:30",
                    sunsetLabel = "18:50",
                    uvIndexMax = 9.0,
                    precipitationSumMm = 0.0,
                    precipitationProbabilityMax = 10,
                    windSpeedMaxKmh = 15.0,
                    windGustsMaxKmh = 22.0
                )
            ),
            airQuality = null,
            fetchedAtEpochMs = System.currentTimeMillis()
        )

        val comparison = com.example.data.remote.dto.OpenMeteoModelComparisonResponse(
            hourly = com.example.data.remote.dto.ModelComparisonHourlyDto(
                time = listOf("2026-12-30T12:00"),
                tempEcmwf = listOf(27.0),
                tempIcon = listOf(28.0),
                tempGfs = listOf(27.0),
                tempGem = listOf(28.0),
                rainProbEcmwf = listOf(40),
                rainProbIcon = listOf(50),
                rainProbGfs = listOf(40),
                rainProbGem = listOf(50),
                rainMmEcmwf = listOf(1.0),
                rainMmIcon = listOf(2.0),
                rainMmGfs = listOf(1.0),
                rainMmGem = listOf(1.5),
                windEcmwf = listOf(20.0),
                windIcon = listOf(22.0),
                windGfs = listOf(18.0),
                windGem = listOf(20.0)
            ),
            daily = com.example.data.remote.dto.ModelComparisonDailyDto(
                time = listOf("2026-12-30"),
                tempMaxEcmwf = listOf(28.0),
                tempMaxIcon = listOf(28.5),
                tempMaxGfs = listOf(27.5),
                tempMaxGem = listOf(28.0),
                tempMinEcmwf = listOf(18.0),
                tempMinIcon = listOf(18.5),
                tempMinGfs = listOf(17.5),
                tempMinGem = listOf(18.0),
                rainProbEcmwf = listOf(50),
                rainProbIcon = listOf(60),
                rainProbGfs = listOf(50),
                rainProbGem = listOf(55),
                rainSumEcmwf = listOf(4.0),
                rainSumIcon = listOf(5.0),
                rainSumGfs = listOf(3.0),
                rainSumGem = listOf(4.0),
                windMaxEcmwf = listOf(24.0),
                windMaxIcon = listOf(26.0),
                windMaxGfs = listOf(22.0),
                windMaxGem = listOf(24.0),
                windGustMaxEcmwf = listOf(38.0),
                windGustMaxIcon = listOf(40.0),
                windGustMaxGfs = listOf(35.0),
                windGustMaxGem = listOf(37.0)
            )
        )

        val confidence = com.example.domain.model.ForecastConfidenceEvaluator.evaluate(comparison, "2026-12-30")
        val blended = com.example.domain.model.WeatherEnsembleBlender.blendSnapshot(baseSnapshot, comparison, confidence)

        assertTrue(blended.confidence?.consensusApplied == true)
        assertTrue(blended.daily.first().tempMaxC in 27.8..28.3)
        assertTrue(blended.daily.first().tempMinC <= blended.daily.first().tempMaxC)
        assertTrue(blended.daily.first().windGustsMaxKmh >= blended.daily.first().windSpeedMaxKmh)
        assertTrue(blended.daily.first().feelsLikeMaxC > baseSnapshot.daily.first().feelsLikeMaxC)
        assertTrue(blended.hourly.first().temperatureC in 27.2..27.8)
        assertTrue(blended.hourly.first().precipitationProbability in 40..50)
    }

    @Test
    fun `extreme risk evaluator prioritizes exact official extreme alerts and ignores state-only fallbacks`() {
        val snapshot = WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = 24.0, feelsLikeC = 24.0, humidityPercent = 60,
                precipitationMm = 0.0, weatherCode = 2, cloudCoverPercent = 30,
                pressureHpa = 1013.0, windSpeedKmh = 10.0, windGustsKmh = 18.0,
                windDirectionDeg = 90, isDay = true
            ),
            hourly = emptyList(),
            daily = emptyList(),
            airQuality = null,
            fetchedAtEpochMs = System.currentTimeMillis()
        )

        val stateOnlyExtreme = com.example.domain.model.OfficialAlert(
            id = "inmet_state_1",
            title = "Grande Perigo - Tempestade",
            description = "Outra cidade do estado",
            instruction = "Siga a Defesa Civil",
            severity = AlertSeverity.EXTREME,
            originAgency = "INMET",
            areaLabel = "SP",
            issuedAtLabel = "2026-12-30 12:00",
            expiresAtLabel = "2026-12-30 23:00",
            safeExternalUrl = null,
            isExactLocationMatch = false
        )
        assertEquals(
            null,
            com.example.domain.model.ExtremeRiskEvaluator.evaluate(snapshot, listOf(stateOnlyExtreme))
        )

        val exactOfficialExtreme = stateOnlyExtreme.copy(
            id = "inmet_exact_1",
            isExactLocationMatch = true
        )
        val assessed = com.example.domain.model.ExtremeRiskEvaluator.evaluate(
            snapshot,
            listOf(exactOfficialExtreme)
        )
        assertTrue(assessed != null)
        assertEquals(com.example.domain.model.ExtremeRiskSource.OFFICIAL_EXTREME, assessed!!.source)
        assertTrue(assessed.title.contains("ALERTA EXTREMO"))
    }

    @Test
    fun `extreme risk evaluator requires high multi-model consensus for non-official warnings`() {
        val severeWindHour = HourlyForecastPoint(
            isoTime = "2026-12-30T16:00",
            hourLabel = "16:00",
            temperatureC = 25.0,
            feelsLikeC = 25.0,
            precipitationProbability = 90,
            precipitationMm = 12.0,
            weatherCode = 65,
            windSpeedKmh = 60.0,
            windGustsKmh = 108.0,
            uvIndex = 1.0,
            isDay = true
        )
        val baseSnapshot = WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = 24.0, feelsLikeC = 24.0, humidityPercent = 70,
                precipitationMm = 0.0, weatherCode = 3, cloudCoverPercent = 90,
                pressureHpa = 1002.0, windSpeedKmh = 20.0, windGustsKmh = 35.0,
                windDirectionDeg = 180, isDay = true
            ),
            hourly = listOf(severeWindHour),
            daily = emptyList(),
            airQuality = null,
            fetchedAtEpochMs = System.currentTimeMillis()
        )

        val lowConsensus = com.example.domain.model.ForecastConfidence(
            level = com.example.domain.model.ConfidenceLevel.LOW,
            summary = "Instável",
            tempDiffC = 4.0,
            rainProbDiff = 55,
            primaryModelTempMaxC = 26.0,
            secondaryModelTempMaxC = 22.0,
            primaryModelRainProb = 85,
            secondaryModelRainProb = 30,
            scorePercent = 45,
            modelsCount = 4
        )
        // Must suppress to avoid false alarms when models disagree
        assertEquals(
            null,
            com.example.domain.model.ExtremeRiskEvaluator.evaluate(
                baseSnapshot.copy(confidence = lowConsensus),
                emptyList()
            )
        )

        val twoModelsOnly = lowConsensus.copy(
            level = com.example.domain.model.ConfidenceLevel.HIGH,
            scorePercent = 90,
            modelsCount = 2
        )
        assertEquals(
            null,
            com.example.domain.model.ExtremeRiskEvaluator.evaluate(
                baseSnapshot.copy(confidence = twoModelsOnly),
                emptyList()
            )
        )

        val strongConsensus = lowConsensus.copy(
            level = com.example.domain.model.ConfidenceLevel.HIGH,
            scorePercent = 88,
            modelsCount = 4
        )
        val assessed = com.example.domain.model.ExtremeRiskEvaluator.evaluate(
            baseSnapshot.copy(confidence = strongConsensus),
            emptyList()
        )
        assertTrue(assessed != null)
        assertEquals(com.example.domain.model.ExtremeRiskSource.CONSENSUS_EXTREME, assessed!!.source)
        assertTrue(assessed.body.contains("108 km/h"))
        assertTrue(assessed.instruction.contains("Defesa Civil"))
    }

    @Test
    fun `rain soon evaluator ignores zero-mm mist probability noise on 15-min forecast`() {
        val base = WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = 22.0, feelsLikeC = 22.0, humidityPercent = 72,
                precipitationMm = 0.0, weatherCode = 3, cloudCoverPercent = 80,
                pressureHpa = 1014.0, windSpeedKmh = 10.0, windGustsKmh = 15.0,
                windDirectionDeg = 90, isDay = true
            ),
            hourly = emptyList(),
            daily = emptyList(),
            airQuality = null,
            fetchedAtEpochMs = System.currentTimeMillis(),
            minutelyRain = listOf(
                com.example.domain.model.MinutelyRainPoint("2026-12-30T14:00", "Agora", 0.0, 10, 3),
                com.example.domain.model.MinutelyRainPoint("2026-12-30T14:15", "14:15", 0.0, 58, 3),
                com.example.domain.model.MinutelyRainPoint("2026-12-30T14:30", "14:30", 0.0, 55, 3)
            )
        )
        assertEquals(null, com.example.domain.model.RainSoonEvaluator.evaluate(base))

        val withRealRain = base.copy(
            minutelyRain = base.minutelyRain + com.example.domain.model.MinutelyRainPoint(
                "2026-12-30T14:45", "14:45", 0.6, 70, 61
            )
        )
        val notice = com.example.domain.model.RainSoonEvaluator.evaluate(withRealRain)
        assertTrue(notice != null)
        assertEquals("14:45", notice!!.hourLabel)
    }

    @Test
    fun `lifestyle workout tip never says favorable during thunderstorm and handles null aqi`() {
        val stormSnapshot = WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = 24.0, feelsLikeC = 25.0, humidityPercent = 70,
                precipitationMm = 0.0, weatherCode = 2, cloudCoverPercent = 50,
                pressureHpa = 1010.0, windSpeedKmh = 12.0, windGustsKmh = 20.0,
                windDirectionDeg = 90, isDay = true
            ),
            hourly = listOf(
                HourlyForecastPoint("2026-12-30T15:00", "15:00", 24.0, 25.0, 80, 6.0, 95, 18.0, 38.0, 3.0, true)
            ),
            daily = emptyList(),
            airQuality = null,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
        val workoutStorm = com.example.domain.model.AstronomicalAndLifestyle
            .buildLifestyleTips(stormSnapshot)
            .first { it.icon == com.example.domain.model.LifestyleIcon.WORKOUT }
        assertEquals("Evitar rua", workoutStorm.title)
        assertTrue(workoutStorm.subtitle.contains("tempestade", ignoreCase = true))
        assertFalse(workoutStorm.isPositive)

        val calmNoAqi = stormSnapshot.copy(
            hourly = listOf(
                HourlyForecastPoint("2026-12-30T15:00", "15:00", 23.0, 23.0, 10, 0.0, 1, 8.0, 12.0, 4.0, true)
            )
        )
        val workoutCalm = com.example.domain.model.AstronomicalAndLifestyle
            .buildLifestyleTips(calmNoAqi)
            .first { it.icon == com.example.domain.model.LifestyleIcon.WORKOUT }
        assertTrue(workoutCalm.subtitle.contains("Sem leitura de ar"))
    }

    @Test
    fun `daily summary avoids saying zero mm accumulation on high drizzle probability`() {
        val drizzleDay = com.example.domain.model.DailyForecastPoint(
            isoDate = "2026-12-30",
            dayLabel = "Hoje",
            shortDate = "30/12",
            weatherCode = 51,
            tempMaxC = 23.0,
            tempMinC = 17.0,
            feelsLikeMaxC = 23.0,
            sunriseIso = "",
            sunsetIso = "",
            sunriseLabel = "05:30",
            sunsetLabel = "18:50",
            uvIndexMax = 5.0,
            precipitationSumMm = 0.0,
            precipitationProbabilityMax = 65,
            windSpeedMaxKmh = 12.0,
            windGustsMaxKmh = 20.0
        )
        val text = HumanSummaryGenerator.buildDailySummary(drizzleDay)
        assertFalse(text.contains("0 mm"))
        assertTrue(text.contains("65%"))
    }

    @Test
    fun `ensemble blender updates clear weatherCode when consensus predicts rain`() {
        val baseSnapshot = WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = 24.0, feelsLikeC = 24.0, humidityPercent = 60,
                precipitationMm = 0.0, weatherCode = 1, cloudCoverPercent = 20,
                pressureHpa = 1013.0, windSpeedKmh = 10.0, windGustsKmh = 15.0,
                windDirectionDeg = 90, isDay = true
            ),
            hourly = listOf(
                HourlyForecastPoint("2026-12-30T15:00", "15:00", 25.0, 25.0, 10, 0.0, 1, 10.0, 15.0, 5.0, true)
            ),
            daily = listOf(
                com.example.domain.model.DailyForecastPoint(
                    isoDate = "2026-12-30", dayLabel = "Hoje", shortDate = "30/12",
                    weatherCode = 1, tempMaxC = 26.0, tempMinC = 18.0, feelsLikeMaxC = 26.0,
                    sunriseIso = "", sunsetIso = "", sunriseLabel = "05:30", sunsetLabel = "18:50",
                    uvIndexMax = 7.0, precipitationSumMm = 0.0, precipitationProbabilityMax = 10,
                    windSpeedMaxKmh = 12.0, windGustsMaxKmh = 18.0
                )
            ),
            airQuality = null,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
        val comparison = com.example.data.remote.dto.OpenMeteoModelComparisonResponse(
            hourly = com.example.data.remote.dto.ModelComparisonHourlyDto(
                time = listOf("2026-12-30T15:00"),
                tempEcmwf = listOf(24.0), tempIcon = listOf(24.0), tempGfs = listOf(24.0), tempGem = listOf(24.0),
                rainProbEcmwf = listOf(80), rainProbIcon = listOf(75), rainProbGfs = listOf(70), rainProbGem = listOf(80),
                rainMmEcmwf = listOf(3.0), rainMmIcon = listOf(2.5), rainMmGfs = listOf(2.0), rainMmGem = listOf(2.5)
            ),
            daily = com.example.data.remote.dto.ModelComparisonDailyDto(
                time = listOf("2026-12-30"),
                tempMaxEcmwf = listOf(25.0), tempMaxIcon = listOf(25.0), tempMaxGfs = listOf(25.0), tempMaxGem = listOf(25.0),
                rainProbEcmwf = listOf(80), rainProbIcon = listOf(75), rainProbGfs = listOf(75), rainProbGem = listOf(80),
                rainSumEcmwf = listOf(8.0), rainSumIcon = listOf(7.0), rainSumGfs = listOf(6.0), rainSumGem = listOf(7.0)
            )
        )
        val confidence = com.example.domain.model.ForecastConfidenceEvaluator.evaluate(comparison, "2026-12-30")
        val blended = com.example.domain.model.WeatherEnsembleBlender.blendSnapshot(baseSnapshot, comparison, confidence)
        assertTrue(com.example.domain.model.WeatherCodeMapper.isRainy(blended.hourly.first().weatherCode))
        assertTrue(com.example.domain.model.WeatherCodeMapper.isRainy(blended.daily.first().weatherCode))
    }

    @Test
    fun `pressure tendency label classifies rapid drops rises and stability`() {
        assertEquals("Queda rápida", HumanSummaryGenerator.pressureTendencyLabel(-3.4))
        assertEquals("Em queda", HumanSummaryGenerator.pressureTendencyLabel(-1.8))
        assertEquals("Estável", HumanSummaryGenerator.pressureTendencyLabel(-0.4))
        assertEquals("Em elevação", HumanSummaryGenerator.pressureTendencyLabel(1.9))
        assertEquals("Subida rápida", HumanSummaryGenerator.pressureTendencyLabel(3.5))
        assertEquals(null, HumanSummaryGenerator.pressureTendencyLabel(null))
    }

    @Test
    fun `solar light cycle resolves dawn day golden hour dusk and night accurately`() {
        val tz = java.util.TimeZone.getTimeZone("America/Sao_Paulo")
        fun epochAt(hour: Int, minute: Int): Long {
            return java.util.Calendar.getInstance(tz).apply {
                set(2026, java.util.Calendar.DECEMBER, 30, hour, minute, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val sunriseIso = "2026-12-30T05:30"
        val sunsetIso = "2026-12-30T18:50"

        val dawn = com.example.domain.model.SolarLightCycle.compute(
            sunriseIso = sunriseIso, sunsetIso = sunsetIso,
            sunriseLabel = "05:30", sunsetLabel = "18:50",
            timezone = "America/Sao_Paulo", isDayFallback = true,
            nowEpochMs = epochAt(5, 45)
        )
        assertEquals(com.example.domain.model.LightPhase.DAWN, dawn.phase)
        assertEquals("Alvorada", dawn.eyebrowLabel)
        assertTrue(dawn.isDaytime)
        assertTrue(dawn.progress in 0.0f..0.1f)

        val day = com.example.domain.model.SolarLightCycle.compute(
            sunriseIso = sunriseIso, sunsetIso = sunsetIso,
            sunriseLabel = "05:30", sunsetLabel = "18:50",
            timezone = "America/Sao_Paulo", isDayFallback = true,
            nowEpochMs = epochAt(12, 10)
        )
        assertEquals(com.example.domain.model.LightPhase.DAY, day.phase)
        assertTrue(day.progress in 0.45f..0.55f)

        val golden = com.example.domain.model.SolarLightCycle.compute(
            sunriseIso = sunriseIso, sunsetIso = sunsetIso,
            sunriseLabel = "05:30", sunsetLabel = "18:50",
            timezone = "America/Sao_Paulo", isDayFallback = true,
            nowEpochMs = epochAt(18, 10)
        )
        assertEquals(com.example.domain.model.LightPhase.GOLDEN_HOUR, golden.phase)
        assertEquals("Hora dourada", golden.eyebrowLabel)
        assertTrue(golden.progress in 0.90f..1.0f)

        val dusk = com.example.domain.model.SolarLightCycle.compute(
            sunriseIso = sunriseIso, sunsetIso = sunsetIso,
            sunriseLabel = "05:30", sunsetLabel = "18:50",
            timezone = "America/Sao_Paulo", isDayFallback = false,
            nowEpochMs = epochAt(19, 25)
        )
        assertEquals(com.example.domain.model.LightPhase.DUSK, dusk.phase)
        assertEquals("Crepúsculo", dusk.eyebrowLabel)
        assertFalse(dusk.isDaytime)

        val night = com.example.domain.model.SolarLightCycle.compute(
            sunriseIso = sunriseIso, sunsetIso = sunsetIso,
            sunriseLabel = "05:30", sunsetLabel = "18:50",
            timezone = "America/Sao_Paulo", isDayFallback = false,
            nowEpochMs = epochAt(23, 0)
        )
        assertEquals(com.example.domain.model.LightPhase.NIGHT, night.phase)
        assertFalse(night.isDaytime)
    }

    @Test
    fun `solar light cycle falls back gracefully when sunrise and sunset are missing`() {
        val dayFallback = com.example.domain.model.SolarLightCycle.compute(
            sunriseIso = null, sunsetIso = null,
            sunriseLabel = "--:--", sunsetLabel = "--:--",
            timezone = "UTC", isDayFallback = true
        )
        assertEquals(com.example.domain.model.LightPhase.DAY, dayFallback.phase)
        assertTrue(dayFallback.isDaytime)

        val nightFallback = com.example.domain.model.SolarLightCycle.compute(
            sunriseIso = "", sunsetIso = "",
            sunriseLabel = null, sunsetLabel = null,
            timezone = "invalid/tz", isDayFallback = false
        )
        assertEquals(com.example.domain.model.LightPhase.NIGHT, nightFallback.phase)
        assertFalse(nightFallback.isDaytime)
    }

    @Test
    fun `atmosphere palettes produce distinct calm mineral skies for dawn golden hour and dusk`() {
        val dawn = com.example.ui.components.AtmospherePalettes.resolve(
            com.example.domain.model.WeatherCategory.CLEAR, isDay = true, lightPhase = com.example.domain.model.LightPhase.DAWN
        )
        val day = com.example.ui.components.AtmospherePalettes.resolve(
            com.example.domain.model.WeatherCategory.CLEAR, isDay = true, lightPhase = com.example.domain.model.LightPhase.DAY
        )
        val golden = com.example.ui.components.AtmospherePalettes.resolve(
            com.example.domain.model.WeatherCategory.CLEAR, isDay = true, lightPhase = com.example.domain.model.LightPhase.GOLDEN_HOUR
        )
        val dusk = com.example.ui.components.AtmospherePalettes.resolve(
            com.example.domain.model.WeatherCategory.CLEAR, isDay = false, lightPhase = com.example.domain.model.LightPhase.DUSK
        )
        val night = com.example.ui.components.AtmospherePalettes.resolve(
            com.example.domain.model.WeatherCategory.CLEAR, isDay = false, lightPhase = com.example.domain.model.LightPhase.NIGHT
        )

        val bottoms = setOf(dawn.skyBottom, day.skyBottom, golden.skyBottom, dusk.skyBottom, night.skyBottom)
        assertEquals(5, bottoms.size)
        // Warm ivory primary text — never harsh pure #FFFFFF
        assertFalse(day.textPrimary == androidx.compose.ui.graphics.Color.White)
    }

    @Test
    fun `lifestyle tips include laundry drying and indoor humidity comfort states`() {
        val idealSnapshot = WeatherSnapshot(
            locationKey = "-23.550_-46.633",
            location = DefaultLocations.SaoPaulo,
            current = CurrentConditions(
                temperatureC = 26.0,
                feelsLikeC = 26.0,
                humidityPercent = 50,
                precipitationMm = 0.0,
                weatherCode = 0,
                cloudCoverPercent = 10,
                pressureHpa = 1015.0,
                windSpeedKmh = 12.0,
                windGustsKmh = 18.0,
                windDirectionDeg = 120,
                isDay = true,
                uvIndex = 6.0,
                dewPointC = 14.0
            ),
            hourly = listOf(
                HourlyForecastPoint(
                    isoTime = "2026-12-25T12:00",
                    hourLabel = "12:00",
                    temperatureC = 26.0,
                    feelsLikeC = 26.0,
                    precipitationProbability = 10,
                    precipitationMm = 0.0,
                    weatherCode = 0,
                    windSpeedKmh = 12.0,
                    windGustsKmh = 18.0,
                    uvIndex = 6.0,
                    isDay = true
                )
            ),
            daily = emptyList(),
            airQuality = null,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
        val idealTips = com.example.domain.model.AstronomicalAndLifestyle.buildLifestyleTips(idealSnapshot)
        val idealLaundry = idealTips.first { it.icon == com.example.domain.model.LifestyleIcon.LAUNDRY }
        val idealIndoor = idealTips.first { it.icon == com.example.domain.model.LifestyleIcon.INDOOR_HUMIDITY }
        assertEquals("Seca rápido", idealLaundry.title)
        assertTrue(idealLaundry.isPositive)
        assertEquals("Conforto interno", idealIndoor.title)
        assertTrue(idealIndoor.isPositive)

        val wetSnapshot = idealSnapshot.copy(
            current = idealSnapshot.current.copy(humidityPercent = 88, dewPointC = 24.5),
            hourly = listOf(idealSnapshot.hourly.first().copy(precipitationProbability = 80, precipitationMm = 4.0))
        )
        val wetTips = com.example.domain.model.AstronomicalAndLifestyle.buildLifestyleTips(wetSnapshot)
        val wetLaundry = wetTips.first { it.icon == com.example.domain.model.LifestyleIcon.LAUNDRY }
        val wetIndoor = wetTips.first { it.icon == com.example.domain.model.LifestyleIcon.INDOOR_HUMIDITY }
        assertEquals("Evite varal", wetLaundry.title)
        assertFalse(wetLaundry.isPositive)
        assertEquals("Risco de umidade", wetIndoor.title)
        assertFalse(wetIndoor.isPositive)
    }

    @Test
    fun `pressure alert hint flags rapid drops and rises only`() {
        val drop = com.example.domain.model.AstronomicalAndLifestyle.computePressureAlertHint(-3.0)
        val rise = com.example.domain.model.AstronomicalAndLifestyle.computePressureAlertHint(3.0)
        val steady = com.example.domain.model.AstronomicalAndLifestyle.computePressureAlertHint(0.5)
        val missing = com.example.domain.model.AstronomicalAndLifestyle.computePressureAlertHint(null)

        assertTrue(drop != null && drop.contains("Queda rápida"))
        assertTrue(rise != null && rise.contains("Subida rápida"))
        assertEquals(null, steady)
        assertEquals(null, missing)
    }

    @Test
    fun `air quality optional extended fields default cleanly`() {
        val aq = com.example.domain.model.AirQualityData(
            europeanAqi = 28,
            usAqi = 32,
            pm25 = 6.5,
            pm10 = 12.0,
            ozone = 40.0
        )
        assertEquals(null, aq.dust)
        assertEquals(null, aq.pollenPeakLevel)
        assertTrue(aq.hourlyAqi.isEmpty())
        assertTrue(aq.hourlyAqiLabels.isEmpty())
    }
}
