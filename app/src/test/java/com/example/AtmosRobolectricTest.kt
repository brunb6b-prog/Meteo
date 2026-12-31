package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AtmosDatabase
import com.example.data.local.SavedLocationEntity
import com.example.domain.model.AlertSeverity
import com.example.domain.model.CurrentConditions
import com.example.domain.model.DefaultLocations
import com.example.domain.model.ForecastUiState
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.OfficialAlert
import com.example.domain.model.OfficialFeedStatus
import com.example.domain.model.PreventiveAlertEvaluator
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherSnapshot
import com.example.data.repository.AppUpdateChecker
import com.example.data.repository.AppUpdateInfo
import com.example.ui.OfficialAlertsUiState
import com.example.core.security.WeatherSecurityValidator
import com.example.domain.model.BrazilSolidarityChannels
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.AtmospherePalettes
import com.example.ui.components.DiscreetUpdateBanner
import com.example.ui.components.SolidarityEmergencyBanner
import com.example.ui.components.TodaySkeletonLoading
import com.example.ui.components.YesterdayComparisonPill
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.AtmosTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AtmosRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var db: AtmosDatabase? = null

    @After
    fun tearDown() {
        db?.close()
    }

    @Test
    fun `app name matches ATMOS`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ATMOS", context.getString(R.string.app_name))
    }

    @Test
    fun `room database persists and queries saved locations`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testDb = Room.inMemoryDatabaseBuilder(context, AtmosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db = testDb

        val entity = SavedLocationEntity(
            id = "br_curitiba",
            name = "Curitiba",
            region = "PR",
            country = "Brasil",
            countryCode = "BR",
            latitude = -25.4284,
            longitude = -49.2733,
            timezone = "America/Sao_Paulo",
            isFromGps = false,
            isPrimary = true,
            addedAtEpochMs = System.currentTimeMillis()
        )
        testDb.atmosDao().upsertLocation(entity)
        val loaded = testDb.atmosDao().getSavedLocations()
        assertEquals(1, loaded.size)
        assertEquals("Curitiba", loaded.first().name)
    }

    @Test
    fun `today screen renders hero temperature and summary`() {
        val snapshot = sampleSnapshot()
        val palette = AtmospherePalettes.resolve(WeatherCategory.RAIN, isDay = true, temperatureC = 22.0)

        composeTestRule.setContent {
            AtmosTheme {
                TodayScreen(
                    uiState = ForecastUiState.Success(snapshot),
                    officialAlerts = emptyList(),
                    preventiveAlerts = emptyList(),
                    preferences = UserPreferences(),
                    palette = palette,
                    onRefresh = {},
                    onOpenCities = {},
                    onOpenAlerts = {},
                    onOpenForecast = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hero_temperature").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_human_summary").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_list").performScrollToNode(
            androidx.compose.ui.test.hasTestTag("rain_window_card")
        )
        composeTestRule.onNodeWithTag("rain_window_card").assertIsDisplayed()
    }

    @Test
    fun `alerts screen distinguishes official and preventive warnings with disclaimer`() {
        val snapshot = sampleSnapshot()
        val prefs = UserPreferences()
        val preventive = PreventiveAlertEvaluator.evaluate(snapshot, prefs.alertThresholds)
        val official = listOf(
            OfficialAlert(
                id = "inmet_1",
                title = "Chuvas Intensas",
                description = "Chuva entre 20 e 30 mm/h.",
                instruction = "Evite áreas alagadas.",
                severity = AlertSeverity.MODERATE,
                originAgency = "INMET",
                areaLabel = "SP",
                issuedAtLabel = "2026-12-25 08:00",
                expiresAtLabel = "2026-12-25 23:00",
                safeExternalUrl = "https://alertas2.inmet.gov.br/"
            )
        )
        val palette = AtmospherePalettes.resolve(WeatherCategory.THUNDERSTORM, isDay = true, temperatureC = 22.0)

        composeTestRule.setContent {
            AtmosTheme {
                AlertsScreen(
                    locationTitle = "São Paulo, SP",
                    officialState = OfficialAlertsUiState(
                        status = OfficialFeedStatus.LOADED,
                        alerts = official,
                        sourceLabel = "INMET · Feed público oficial",
                        fetchedAtEpochMs = System.currentTimeMillis()
                    ),
                    preventiveAlerts = preventive,
                    notificationsEnabled = true,
                    palette = palette,
                    onConfigureAlerts = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Alertas Oficiais").assertIsDisplayed()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasScrollToNodeAction()
        ).performScrollToNode(
            androidx.compose.ui.test.hasText("Alertas Preventivos Locais")
        )
        composeTestRule.onNodeWithText("Alertas Preventivos Locais").assertIsDisplayed()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasScrollToNodeAction()
        ).performScrollToNode(
            androidx.compose.ui.test.hasTestTag("preventive_disclaimer_badge")
        )
        composeTestRule.onNodeWithTag("preventive_disclaimer_badge").assertIsDisplayed()
    }

    private fun sampleSnapshot() = WeatherSnapshot(
        locationKey = "-23.550_-46.633",
        location = DefaultLocations.SaoPaulo,
        current = CurrentConditions(
            temperatureC = 22.0,
            feelsLikeC = 23.0,
            humidityPercent = 76,
            precipitationMm = 1.2,
            weatherCode = 63,
            cloudCoverPercent = 85,
            pressureHpa = 1011.0,
            windSpeedKmh = 18.0,
            windGustsKmh = 32.0,
            windDirectionDeg = 140,
            isDay = true,
            uvIndex = 3.0
        ),
        hourly = listOf(
            HourlyForecastPoint(
                isoTime = "2026-12-25T15:00",
                hourLabel = "15:00",
                temperatureC = 22.0,
                feelsLikeC = 23.0,
                precipitationProbability = 85,
                precipitationMm = 10.5,
                weatherCode = 65,
                windSpeedKmh = 20.0,
                windGustsKmh = 54.0,
                uvIndex = 3.0,
                isDay = true
            )
        ),
        daily = emptyList(),
        airQuality = null,
        fetchedAtEpochMs = System.currentTimeMillis()
    )

    @Test
    fun `moon phase and new unit formatters return valid values`() {
        val phase = com.example.domain.model.AstronomicalAndLifestyle.computeMoonPhase(947182440000L)
        assertEquals("Lua nova", phase.phaseName)
        assertEquals(0, phase.illuminationPercent)

        val hpa = com.example.domain.model.HumanSummaryGenerator.formatPressure(
            1013.25,
            com.example.domain.model.PressureUnit.HPA
        )
        val mmhg = com.example.domain.model.HumanSummaryGenerator.formatPressure(
            1013.25,
            com.example.domain.model.PressureUnit.MMHG
        )
        assertEquals("1013 hPa", hpa)
        assertEquals("760 mmHg", mmhg)

        val km = com.example.domain.model.HumanSummaryGenerator.formatVisibility(
            10.0,
            com.example.domain.model.VisibilityUnit.KM
        )
        val mi = com.example.domain.model.HumanSummaryGenerator.formatVisibility(
            10.0,
            com.example.domain.model.VisibilityUnit.MI
        )
        assertEquals("10 km", km)
        assertEquals("6,2 mi", mi)
    }

    @Test
    fun `update checker compares semantic versions correctly`() {
        assertTrue(AppUpdateChecker.isNewerVersion("1.0", "v1.0.1"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.9", "v1.10"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.0", "V2.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0", "v1.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0.0", "v1.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.0", "v1.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0", ""))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0", "beta"))
    }

    @Test
    fun `app update dialog displays version notes and download action`() {
        val palette = AtmospherePalettes.resolve(WeatherCategory.CLEAR, isDay = true, temperatureC = 25.0)
        val info = AppUpdateInfo(
            currentVersion = "1.0",
            latestVersion = "1.1",
            title = "Versão 1.1",
            notes = "Melhorias de fluidez e localização.",
            downloadUrl = "https://github.com/brunb6b-prog/Meteo/releases/download/v1.1/ATMOS-v1.1.apk",
            sizeLabel = "14,2 MB"
        )

        composeTestRule.setContent {
            AtmosTheme {
                AppUpdateDialog(
                    info = info,
                    palette = palette,
                    onDownloadClick = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_update_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("download_update_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dismiss_update_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nova versão disponível").assertIsDisplayed()
        composeTestRule.onNodeWithText("Melhorias de fluidez e localização.").assertIsDisplayed()
    }

    @Test
    fun `yesterday comparison pill and skeleton render cleanly`() {
        val palette = AtmospherePalettes.resolve(WeatherCategory.CLEAR, isDay = true, temperatureC = 25.0)
        composeTestRule.setContent {
            AtmosTheme {
                androidx.compose.foundation.layout.Column {
                    YesterdayComparisonPill(
                        todayMaxC = 29.0,
                        yesterdayMaxC = 26.0,
                        unit = com.example.domain.model.TemperatureUnit.CELSIUS,
                        palette = palette
                    )
                    TodaySkeletonLoading(reducedMotion = true)
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("yesterday_comparison_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("3° mais quente que ontem").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_loading_skeleton").assertIsDisplayed()
    }

    @Test
    fun `settings screen hides test notification button and shows compact toggle`() {
        val palette = AtmospherePalettes.resolve(WeatherCategory.CLEAR, isDay = true, temperatureC = 25.0)
        composeTestRule.setContent {
            AtmosTheme {
                SettingsScreen(
                    preferences = UserPreferences(),
                    palette = palette,
                    onBack = {},
                    onTemperatureUnitChange = {},
                    onWindUnitChange = {},
                    onPressureUnitChange = {},
                    onVisibilityUnitChange = {},
                    onReducedMotionChange = {},
                    onCompactTodayLayoutChange = {},
                    onAlertThresholdsChange = {},
                    onRequestNotificationPermission = {},
                    onOpenAbout = {},
                    onClearCache = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Testar notificação").assertDoesNotExist()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasScrollToNodeAction()
        ).performScrollToNode(
            androidx.compose.ui.test.hasTestTag("compact_today_switch")
        )
        composeTestRule.onNodeWithTag("compact_today_switch").assertIsDisplayed()
    }

    @Test
    fun `discreet update banner and solidarity notice render and validate official urls`() {
        val palette = AtmospherePalettes.resolve(WeatherCategory.CLEAR, isDay = true, temperatureC = 25.0)
        val info = AppUpdateInfo(
            currentVersion = "1.1",
            latestVersion = "1.2",
            title = "Versão 1.2",
            notes = "Aviso discreto de atualização e canais oficiais de apoio.",
            downloadUrl = "https://github.com/brunb6b-prog/Meteo/releases/download/v1.2/ATMOS-v1.2.apk",
            sizeLabel = "15,0 MB"
        )

        composeTestRule.setContent {
            AtmosTheme {
                androidx.compose.foundation.layout.Column {
                    DiscreetUpdateBanner(
                        info = info,
                        palette = palette,
                        onOpenDetails = {},
                        onDismiss = {}
                    )
                    SolidarityEmergencyBanner(
                        palette = palette,
                        onClick = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("discreet_update_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dismiss_update_banner_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nova versão 1.2 disponível").assertIsDisplayed()
        composeTestRule.onNodeWithTag("solidarity_emergency_banner").assertIsDisplayed()

        BrazilSolidarityChannels.nationalChannels.forEach { channel ->
            assertTrue(WeatherSecurityValidator.validateExternalHttpsUrl(channel.url) != null)
        }
        assertTrue(
            WeatherSecurityValidator.validateExternalHttpsUrl("https://www.defesacivil.sc.gov.br/") != null
        )
        assertFalse(
            WeatherSecurityValidator.validateExternalHttpsUrl("https://doacao-falsa-exemplo.com/pix") != null
        )
    }

    @Test
    fun `alerts screen scrolls to solidarity card even with duplicate official alert ids`() {
        val duplicateOfficial = listOf(
            OfficialAlert(
                id = "inmet_dup",
                title = "Tempestade",
                description = "Aviso oficial 1.",
                instruction = "Proteja-se.",
                severity = AlertSeverity.HIGH,
                originAgency = "INMET",
                areaLabel = "SC",
                issuedAtLabel = "2026-12-26 10:00",
                expiresAtLabel = "2026-12-26 23:00",
                safeExternalUrl = "https://alertas2.inmet.gov.br/"
            ),
            OfficialAlert(
                id = "inmet_dup",
                title = "Tempestade",
                description = "Aviso oficial 2 duplicado.",
                instruction = "Evite áreas de risco.",
                severity = AlertSeverity.EXTREME,
                originAgency = "INMET",
                areaLabel = "SC",
                issuedAtLabel = "2026-12-26 11:00",
                expiresAtLabel = "2026-12-27 06:00",
                safeExternalUrl = "https://alertas2.inmet.gov.br/"
            )
        )
        val palette = AtmospherePalettes.resolve(WeatherCategory.THUNDERSTORM, isDay = true, temperatureC = 22.0)

        composeTestRule.setContent {
            AtmosTheme {
                AlertsScreen(
                    locationTitle = "Florianópolis, SC",
                    officialState = OfficialAlertsUiState(
                        status = OfficialFeedStatus.LOADED,
                        alerts = duplicateOfficial,
                        sourceLabel = "Avisos oficiais",
                        fetchedAtEpochMs = System.currentTimeMillis()
                    ),
                    preventiveAlerts = emptyList(),
                    notificationsEnabled = false,
                    palette = palette,
                    onConfigureAlerts = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasScrollToNodeAction()
        ).performScrollToNode(
            androidx.compose.ui.test.hasTestTag("brazil_solidarity_card")
        )
        composeTestRule.onNodeWithTag("brazil_solidarity_card").assertIsDisplayed()
    }

    @Test
    fun `forecast daily list handles flat equal temperatures without coerceIn crash`() {
        val flatDaily = listOf(
            com.example.domain.model.DailyForecastPoint(
                isoDate = "2026-12-26",
                dayLabel = "Hoje",
                shortDate = "26/12",
                weatherCode = 0,
                tempMaxC = 25.0,
                tempMinC = 25.0,
                feelsLikeMaxC = 25.0,
                sunriseIso = "2026-12-26T05:30",
                sunsetIso = "2026-12-26T18:50",
                sunriseLabel = "05:30",
                sunsetLabel = "18:50",
                uvIndexMax = 8.0,
                precipitationSumMm = 0.0,
                precipitationProbabilityMax = 0,
                windSpeedMaxKmh = 10.0,
                windGustsMaxKmh = 16.0
            ),
            com.example.domain.model.DailyForecastPoint(
                isoDate = "2026-12-26",
                dayLabel = "Amanhã",
                shortDate = "27/12",
                weatherCode = 1,
                tempMaxC = 25.0,
                tempMinC = 25.0,
                feelsLikeMaxC = 25.0,
                sunriseIso = "2026-12-27T05:30",
                sunsetIso = "2026-12-27T18:50",
                sunriseLabel = "05:30",
                sunsetLabel = "18:50",
                uvIndexMax = 7.0,
                precipitationSumMm = 0.0,
                precipitationProbabilityMax = 5,
                windSpeedMaxKmh = 12.0,
                windGustsMaxKmh = 18.0
            )
        )
        val snapshot = sampleSnapshot().copy(daily = flatDaily)
        val palette = AtmospherePalettes.resolve(WeatherCategory.CLEAR, isDay = true, temperatureC = 25.0)

        composeTestRule.setContent {
            AtmosTheme {
                com.example.ui.screens.ForecastScreen(
                    uiState = ForecastUiState.Success(snapshot),
                    preferences = UserPreferences(),
                    palette = palette
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasScrollToNodeAction()
        ).performScrollToNode(
            androidx.compose.ui.test.hasTestTag("mode_list")
        )
        composeTestRule.onNodeWithTag("mode_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_list").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasScrollToNodeAction()
        ).performScrollToNode(
            androidx.compose.ui.test.hasText("Amanhã")
        )
        composeTestRule.onNodeWithText("Amanhã").assertIsDisplayed()
    }

    @Test
    fun `rain soon evaluator triggers for upcoming rain and skips when already raining`() {
        val dryNowRainSoon = sampleSnapshot().copy(
            current = sampleSnapshot().current.copy(precipitationMm = 0.0, weatherCode = 2),
            hourly = listOf(
                HourlyForecastPoint("2026-12-26T15:00", "Agora", 26.0, 27.0, 15, 0.0, 2, 10.0, 15.0, 4.0, true),
                HourlyForecastPoint("2026-12-26T16:00", "16:00", 24.0, 25.0, 75, 2.4, 63, 14.0, 24.0, 2.0, true)
            )
        )
        val notice = com.example.domain.model.RainSoonEvaluator.evaluate(dryNowRainSoon)
        assertTrue(notice != null)
        assertEquals("16:00", notice?.hourLabel)
        assertFalse(notice?.isStorm == true)

        val alreadyRaining = dryNowRainSoon.copy(
            current = dryNowRainSoon.current.copy(precipitationMm = 3.2, weatherCode = 63)
        )
        assertTrue(com.example.domain.model.RainSoonEvaluator.evaluate(alreadyRaining) == null)
    }

    @Test
    fun `morning summary delay targets today before hour and tomorrow after hour`() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 26, 6, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val oneHour = 60L * 60L * 1000L
        val delaySameDay = com.example.workers.WeatherSyncScheduler.computeDelayUntilNextHourMs(7, cal.timeInMillis)
        assertEquals(oneHour, delaySameDay)

        val delayNextDay = com.example.workers.WeatherSyncScheduler.computeDelayUntilNextHourMs(5, cal.timeInMillis)
        assertEquals(23L * oneHour, delayNextDay)
    }

    @Test
    fun `weather badge renderer renders crisp bitmaps for widget and notifications`() {
        listOf(0, 2, 51, 65, 95, 71).forEach { code ->
            val bmp = com.example.notifications.WeatherBadgeRenderer.render(
                weatherCode = code,
                isDay = code != 0,
                sizePx = 96,
                withBackdrop = false
            )
            assertEquals(96, bmp.width)
            assertEquals(96, bmp.height)
            bmp.recycle()
        }
    }

    @Test
    fun `settings screen shows rain soon, morning hour, background sync, and translucent widget controls`() {
        val palette = AtmospherePalettes.resolve(WeatherCategory.CLEAR, isDay = true, temperatureC = 25.0)
        composeTestRule.setContent {
            AtmosTheme {
                SettingsScreen(
                    preferences = UserPreferences(),
                    palette = palette,
                    onBack = {},
                    onTemperatureUnitChange = {},
                    onWindUnitChange = {},
                    onPressureUnitChange = {},
                    onVisibilityUnitChange = {},
                    onReducedMotionChange = {},
                    onCompactTodayLayoutChange = {},
                    onBackgroundSyncChange = {},
                    onTranslucentWidgetsChange = {},
                    onAlertThresholdsChange = {},
                    onRequestNotificationPermission = {},
                    onOpenAbout = {},
                    onClearCache = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        val scroller = composeTestRule.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        scroller.performScrollToNode(androidx.compose.ui.test.hasTestTag("rain_soon_switch"))
        composeTestRule.onNodeWithTag("rain_soon_switch").assertIsDisplayed()
        scroller.performScrollToNode(androidx.compose.ui.test.hasTestTag("morning_hour_7"))
        composeTestRule.onNodeWithTag("morning_hour_7").assertIsDisplayed()
        scroller.performScrollToNode(androidx.compose.ui.test.hasTestTag("background_sync_switch"))
        composeTestRule.onNodeWithTag("background_sync_switch").assertIsDisplayed()
        scroller.performScrollToNode(androidx.compose.ui.test.hasTestTag("translucent_widgets_switch"))
        composeTestRule.onNodeWithTag("translucent_widgets_switch").assertIsDisplayed()
    }

    @Test
    fun `rain soon evaluator prefers 15-min forecast with pinpoint timestamp`() {
        val snapshot = sampleSnapshot().copy(
            current = sampleSnapshot().current.copy(precipitationMm = 0.0, weatherCode = 2),
            minutelyRain = listOf(
                com.example.domain.model.MinutelyRainPoint("2026-12-26T16:00", "Agora", 0.0, 10, 2),
                com.example.domain.model.MinutelyRainPoint("2026-12-26T16:15", "16:15", 0.0, 20, 2),
                com.example.domain.model.MinutelyRainPoint("2026-12-26T16:30", "16:30", 0.6, 65, 61),
                com.example.domain.model.MinutelyRainPoint("2026-12-26T16:45", "16:45", 1.2, 80, 63)
            )
        )
        val notice = com.example.domain.model.RainSoonEvaluator.evaluate(snapshot)
        assertTrue(notice != null)
        assertEquals("16:30", notice?.hourLabel)
        assertEquals(65, notice?.probability)
        assertFalse(notice?.isStorm == true)
    }

    @Test
    fun `forecast confidence evaluator classifies high medium and low agreement`() {
        val high = com.example.domain.model.ForecastConfidenceEvaluator.buildConfidence(
            ecmwfTempMaxC = 28.0,
            gfsTempMaxC = 27.0,
            ecmwfRainProb = 30,
            gfsRainProb = 40
        )
        assertEquals(com.example.domain.model.ConfidenceLevel.HIGH, high.level)

        val medium = com.example.domain.model.ForecastConfidenceEvaluator.buildConfidence(
            ecmwfTempMaxC = 28.0,
            gfsTempMaxC = 25.5,
            ecmwfRainProb = 30,
            gfsRainProb = 55
        )
        assertEquals(com.example.domain.model.ConfidenceLevel.MEDIUM, medium.level)

        val low = com.example.domain.model.ForecastConfidenceEvaluator.buildConfidence(
            ecmwfTempMaxC = 30.0,
            gfsTempMaxC = 24.0,
            ecmwfRainProb = 20,
            gfsRainProb = 80
        )
        assertEquals(com.example.domain.model.ConfidenceLevel.LOW, low.level)

        val response = com.example.data.remote.dto.OpenMeteoModelComparisonResponse(
            daily = com.example.data.remote.dto.ModelComparisonDailyDto(
                time = listOf("2026-12-26", "2026-12-27"),
                tempMaxEcmwf = listOf(26.0, 29.0),
                tempMaxGfs = listOf(26.5, 22.0),
                rainProbEcmwf = listOf(20, 10),
                rainProbGfs = listOf(25, 80)
            )
        )
        val evaluated = com.example.domain.model.ForecastConfidenceEvaluator.evaluate(response, "2026-12-27")
        assertEquals(com.example.domain.model.ConfidenceLevel.LOW, evaluated?.level)
    }

    @Test
    fun `settings screen shows forecast model selector chips`() {
        val palette = AtmospherePalettes.resolve(WeatherCategory.CLEAR, isDay = true, temperatureC = 25.0)
        composeTestRule.setContent {
            AtmosTheme {
                SettingsScreen(
                    preferences = UserPreferences(
                        forecastModel = com.example.domain.model.ForecastModel.ECMWF
                    ),
                    palette = palette,
                    onBack = {},
                    onTemperatureUnitChange = {},
                    onWindUnitChange = {},
                    onPressureUnitChange = {},
                    onVisibilityUnitChange = {},
                    onReducedMotionChange = {},
                    onAlertThresholdsChange = {},
                    onRequestNotificationPermission = {},
                    onOpenAbout = {},
                    onClearCache = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        val scroller = composeTestRule.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        listOf("auto", "ecmwf", "gfs", "icon").forEach { key ->
            scroller.performScrollToNode(androidx.compose.ui.test.hasTestTag("forecast_model_$key"))
            composeTestRule.onNodeWithTag("forecast_model_$key").assertIsDisplayed()
        }
    }

    @Test
    fun `today and forecast screens render confidence indicators and 15-min rain card`() {
        val confidence = com.example.domain.model.ForecastConfidenceEvaluator.buildConfidence(
            ecmwfTempMaxC = 27.0,
            gfsTempMaxC = 26.5,
            ecmwfRainProb = 60,
            gfsRainProb = 55
        )
        val snapshot = sampleSnapshot().copy(
            minutelyRain = listOf(
                com.example.domain.model.MinutelyRainPoint("2026-12-26T16:00", "Agora", 0.0, 10, 2),
                com.example.domain.model.MinutelyRainPoint("2026-12-26T16:15", "16:15", 0.0, 20, 2),
                com.example.domain.model.MinutelyRainPoint("2026-12-26T16:30", "16:30", 0.8, 70, 61),
                com.example.domain.model.MinutelyRainPoint("2026-12-26T16:45", "16:45", 1.1, 80, 63)
            ),
            confidence = confidence,
            modelLabel = "Automático"
        )
        val palette = AtmospherePalettes.resolve(WeatherCategory.RAIN, isDay = true, temperatureC = 22.0)

        composeTestRule.setContent {
            AtmosTheme {
                TodayScreen(
                    uiState = ForecastUiState.Success(snapshot),
                    officialAlerts = emptyList(),
                    preventiveAlerts = emptyList(),
                    preferences = UserPreferences(),
                    palette = palette,
                    onRefresh = {},
                    onOpenCities = {},
                    onOpenAlerts = {},
                    onOpenForecast = {},
                    onOpenSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_list").performScrollToNode(
            androidx.compose.ui.test.hasTestTag("forecast_confidence_pill")
        )
        composeTestRule.onNodeWithTag("forecast_confidence_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("today_list").performScrollToNode(
            androidx.compose.ui.test.hasTestTag("rain_window_card")
        )
        composeTestRule.onNodeWithText("Chuva · próximas 3h (15 min)", ignoreCase = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Início provável perto das 16:30.").assertIsDisplayed()
    }

    @Test
    fun `smart cache ttl respects window and forecast model match`() {
        val now = 1_760_000_000_000L
        assertTrue(
            com.example.data.repository.WeatherRepository.isSnapshotFresh(
                fetchedAtEpochMs = now - (5L * 60L * 1000L),
                cachedModelLabel = com.example.domain.model.ForecastModel.AUTO.label,
                requestedModel = com.example.domain.model.ForecastModel.AUTO,
                nowMs = now
            )
        )
        assertFalse(
            com.example.data.repository.WeatherRepository.isSnapshotFresh(
                fetchedAtEpochMs = now - (11L * 60L * 1000L),
                cachedModelLabel = com.example.domain.model.ForecastModel.AUTO.label,
                requestedModel = com.example.domain.model.ForecastModel.AUTO,
                nowMs = now
            )
        )
        assertFalse(
            com.example.data.repository.WeatherRepository.isSnapshotFresh(
                fetchedAtEpochMs = now - (2L * 60L * 1000L),
                cachedModelLabel = com.example.domain.model.ForecastModel.AUTO.label,
                requestedModel = com.example.domain.model.ForecastModel.ECMWF,
                nowMs = now
            )
        )
        assertTrue(
            com.example.data.repository.WeatherRepository.isAlertsCacheFresh(
                fetchedAtEpochMs = now - (10L * 60L * 1000L),
                nowMs = now
            )
        )
        assertFalse(
            com.example.data.repository.WeatherRepository.isAlertsCacheFresh(
                fetchedAtEpochMs = now - (16L * 60L * 1000L),
                nowMs = now
            )
        )
    }

    @Test
    fun `network resilience retries transient io error and opens circuit breaker`() = runBlocking {
        var fakeTime = 1_000L
        val breaker = com.example.core.network.ServiceCircuitBreaker(
            failureThreshold = 3,
            openCooldownMs = 60_000L,
            clockMs = { fakeTime }
        )

        var attempts = 0
        val recovered = com.example.core.network.NetworkResilience.execute(
            serviceKey = "forecast",
            maxAttempts = 2,
            initialDelayMs = 1L,
            breaker = breaker,
            delayFn = {}
        ) {
            attempts++
            if (attempts == 1) throw java.io.IOException("temporary glitch")
            "ok"
        }
        assertEquals("ok", recovered)
        assertEquals(2, attempts)
        assertFalse(breaker.isOpen("forecast"))

        repeat(3) {
            runCatching {
                com.example.core.network.NetworkResilience.execute<String>(
                    serviceKey = "inmet_alerts",
                    maxAttempts = 1,
                    breaker = breaker,
                    delayFn = {}
                ) { throw java.io.IOException("down") }
            }
        }
        assertTrue(breaker.isOpen("inmet_alerts"))

        var fastFailed = false
        try {
            com.example.core.network.NetworkResilience.execute(
                serviceKey = "inmet_alerts",
                maxAttempts = 2,
                breaker = breaker,
                delayFn = {}
            ) { "should not run" }
        } catch (_: com.example.core.network.CircuitOpenException) {
            fastFailed = true
        }
        assertTrue(fastFailed)

        fakeTime += 61_000L
        assertFalse(breaker.isOpen("inmet_alerts"))
        val afterCooldown = com.example.core.network.NetworkResilience.execute(
            serviceKey = "inmet_alerts",
            maxAttempts = 1,
            breaker = breaker,
            delayFn = {}
        ) { "back online" }
        assertEquals("back online", afterCooldown)
    }

    @Test
    fun `room orphan cache cleanup deletes removed city data without affecting saved cities`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testDb = Room.inMemoryDatabaseBuilder(context, AtmosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db = testDb
        val dao = testDb.atmosDao()

        dao.upsertLocation(
            SavedLocationEntity(
                id = "keep_city",
                name = "São Paulo",
                region = "SP",
                country = "Brasil",
                countryCode = "BR",
                latitude = -23.55,
                longitude = -46.63,
                timezone = "America/Sao_Paulo",
                isFromGps = false,
                isPrimary = true,
                addedAtEpochMs = 1L
            )
        )
        dao.upsertSnapshot(
            com.example.data.local.WeatherSnapshotEntity(
                locationKey = "k_keep",
                locationId = "keep_city",
                payloadJson = "{}",
                fetchedAtEpochMs = 1L,
                currentTempC = 22.0,
                weatherCode = 0,
                isDay = true,
                rainProbNext6h = 0
            )
        )
        dao.upsertSnapshot(
            com.example.data.local.WeatherSnapshotEntity(
                locationKey = "k_orphan",
                locationId = "removed_city",
                payloadJson = "{}",
                fetchedAtEpochMs = 1L,
                currentTempC = 19.0,
                weatherCode = 1,
                isDay = true,
                rainProbNext6h = 10
            )
        )
        dao.upsertOfficialAlerts(
            com.example.data.local.OfficialAlertEntity(
                locationKey = "k_keep",
                status = "NONE_ACTIVE",
                payloadJson = "[]",
                fetchedAtEpochMs = 1L
            )
        )
        dao.upsertOfficialAlerts(
            com.example.data.local.OfficialAlertEntity(
                locationKey = "k_orphan",
                status = "NONE_ACTIVE",
                payloadJson = "[]",
                fetchedAtEpochMs = 1L
            )
        )

        dao.deleteOrphanSnapshots()
        dao.deleteOrphanOfficialAlerts()

        assertTrue(dao.getSnapshot("k_keep") != null)
        assertTrue(dao.getSnapshot("k_orphan") == null)
        assertTrue(dao.getOfficialAlerts("k_keep") != null)
        assertTrue(dao.getOfficialAlerts("k_orphan") == null)
    }

    @Test
    fun `location provider prefers accurate recent gps fix over newer coarse cell fix`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val provider = com.example.data.repository.LocationProvider(context)
        val now = 1_760_000_000_000L

        val gpsFix = android.location.Location("gps").apply {
            latitude = -23.5505
            longitude = -46.6333
            accuracy = 15f
            time = now - 60_000L // 1 minute ago, 15 m precision
        }
        val coarseCellFix = android.location.Location("network").apply {
            latitude = -23.5800
            longitude = -46.6900
            accuracy = 2800f
            time = now - 10_000L // 10 seconds ago, 2.8 km error!
        }

        val chosen = provider.selectBestLocation(listOf(coarseCellFix, gpsFix), nowMs = now)
        assertEquals("gps", chosen?.provider)
        assertEquals(15f, chosen?.accuracy)
    }
}

