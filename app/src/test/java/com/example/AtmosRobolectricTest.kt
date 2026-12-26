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
}

