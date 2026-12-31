package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalCarWash
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.PestControl
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.repository.AppUpdateInfo
import com.example.data.repository.RadarTileRepository
import com.example.data.repository.RadarTimeline
import com.example.domain.model.AlertSeverity
import com.example.domain.model.AstronomicalAndLifestyle
import com.example.domain.model.CitySummary
import com.example.domain.model.DailyForecastPoint
import com.example.domain.model.ForecastUiState
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.LifestyleIcon
import com.example.domain.model.LifestyleTip
import com.example.domain.model.MinutelyRainPoint
import com.example.domain.model.OfficialAlert
import com.example.domain.model.PreventiveAlert
import com.example.domain.model.PressureUnit
import com.example.domain.model.RainWindowInfo
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.VisibilityUnit
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherLocation
import com.example.domain.model.WeatherSnapshot
import com.example.domain.model.WindUnit
import com.example.ui.components.AppleCompassDial
import com.example.ui.components.ApplePressureGauge
import com.example.ui.components.AppleSectionHeader
import com.example.ui.components.AppleRainRadarCard
import com.example.ui.components.AppleSpectrumSlider
import com.example.ui.components.AppleSunArcGraph
import com.example.ui.components.AppleTempRangeBar
import com.example.ui.components.AppleWeatherCard
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.DiscreetUpdateBanner
import com.example.ui.components.ForecastConfidencePill
import com.example.ui.components.MoonPhaseGlyph
import com.example.ui.components.RollingMetricText
import com.example.ui.components.SolidarityEmergencyBanner
import com.example.ui.components.TodaySkeletonLoading
import com.example.ui.components.WeatherGlyph
import com.example.ui.components.YesterdayComparisonPill
import com.example.ui.components.isMotionConstrained
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosAlertCoral
import java.util.Calendar
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    uiState: ForecastUiState,
    officialAlerts: List<OfficialAlert>,
    preventiveAlerts: List<PreventiveAlert>,
    preferences: UserPreferences,
    palette: AtmosphericPalette,
    onRefresh: () -> Unit,
    onOpenCities: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenForecast: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    savedCities: List<CitySummary> = emptyList(),
    onSelectLocation: (WeatherLocation) -> Unit = {},
    onShareWeather: (WeatherSnapshot) -> Unit = {},
    availableUpdate: AppUpdateInfo? = null,
    showUpdateBanner: Boolean = false,
    onOpenUpdateDialog: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onScrollProgressChanged: (Float) -> Unit = {},
    radarTimeline: RadarTimeline? = null,
    radarRepository: RadarTileRepository? = null,
    onOpenRadar: () -> Unit = {},
    ambientAudioEnabled: Boolean = false,
    onToggleAmbientAudio: () -> Unit = {}
) {
    val context = LocalContext.current
    val motionAllowed = remember(preferences.reducedMotion, context) {
        !preferences.reducedMotion && !isMotionConstrained(context)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp)
    ) {
        when (uiState) {
            is ForecastUiState.Loading -> {
                SkyTopActions(
                    canShare = false,
                    isRefreshing = true,
                    hasUpdate = false,
                    onShareClick = {},
                    onRefreshClick = onRefresh,
                    onSettingsClick = onOpenSettings
                )
                TodaySkeletonLoading(reducedMotion = !motionAllowed)
            }

            is ForecastUiState.Error -> {
                SkyTopActions(
                    canShare = false,
                    isRefreshing = false,
                    hasUpdate = availableUpdate != null,
                    onShareClick = {},
                    onRefreshClick = onRefresh,
                    onSettingsClick = onOpenSettings
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppleWeatherCard(
                        palette = palette,
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = AtmosAlertAmber,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = uiState.userMessage,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Verifique sua conexão ou escolha outra cidade.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onRefresh,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF0E2C52)
                                    ),
                                    modifier = Modifier.testTag("retry_weather_button")
                                ) {
                                    Text("Tentar novamente", maxLines = 1, softWrap = false)
                                }
                                Button(
                                    onClick = onOpenCities,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White.copy(alpha = 0.18f),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("error_open_cities_button")
                                ) {
                                    Text("Buscar cidade", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            is ForecastUiState.Success -> {
                val snapshot = uiState.snapshot
                val today = snapshot.daily.firstOrNull()
                val listState = rememberLazyListState()
                val rainWindow = remember(snapshot.hourly) {
                    HumanSummaryGenerator.computeRainWindow(snapshot.hourly)
                }
                val summary = remember(snapshot, preferences.temperatureUnit) {
                    HumanSummaryGenerator.buildHeroSummary(
                        current = snapshot.current,
                        hourly = snapshot.hourly,
                        today = today,
                        unit = preferences.temperatureUnit
                    )
                }
                val updatedAgo = remember(snapshot.fetchedAtEpochMs) {
                    HumanSummaryGenerator.formatRelativeAge(snapshot.fetchedAtEpochMs)
                }
                val tips = remember(snapshot) {
                    AstronomicalAndLifestyle.buildLifestyleTips(snapshot)
                }
                val moon = remember(snapshot.fetchedAtEpochMs) {
                    AstronomicalAndLifestyle.computeMoonPhase()
                }
                val hasSevereOfficialAlert = remember(officialAlerts) {
                    officialAlerts.any { it.severity == AlertSeverity.HIGH || it.severity == AlertSeverity.EXTREME }
                }
                val pullState = rememberPullToRefreshState()
                val scope = rememberCoroutineScope()
                val heroCollapse by remember(listState) {
                    derivedStateOf {
                        when {
                            listState.firstVisibleItemIndex >= 2 -> 1f
                            listState.firstVisibleItemIndex == 1 ->
                                (0.28f + listState.firstVisibleItemScrollOffset / 340f).coerceIn(0f, 1f)
                            else -> (listState.firstVisibleItemScrollOffset / 420f).coerceIn(0f, 1f)
                        }
                    }
                }
                val showStickyBar by remember(listState) {
                    derivedStateOf { heroCollapse > 0.72f }
                }

                LaunchedEffect(listState) {
                    snapshotFlow { heroCollapse }.collect { frac ->
                        onScrollProgressChanged(frac)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                    state = pullState,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullState,
                            isRefreshing = uiState.isRefreshing,
                            containerColor = palette.skyMiddle,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                ) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("today_list")
                    ) {
                        // Subtle top-right actions floating over the sky
                        item(key = "top_actions") {
                            SkyTopActions(
                                canShare = true,
                                isRefreshing = uiState.isRefreshing,
                                hasUpdate = availableUpdate != null,
                                ambientAudioEnabled = ambientAudioEnabled,
                                onToggleAmbientAudio = onToggleAmbientAudio,
                                onShareClick = { onShareWeather(snapshot) },
                                onRefreshClick = onRefresh,
                                onSettingsClick = onOpenSettings
                            )
                        }

                        // Iconic centered Apple Weather open-sky hero with GPU parallax collapse
                        item(key = "hero") {
                            AppleSkyHero(
                                snapshot = snapshot,
                                today = today,
                                tempUnit = preferences.temperatureUnit,
                                reducedMotion = preferences.reducedMotion,
                                collapseFraction = { heroCollapse },
                                onCityClick = onOpenCities
                            )
                        }

                        // Discreet update banner
                        if (showUpdateBanner && availableUpdate != null) {
                            item(key = "update_banner") {
                                DiscreetUpdateBanner(
                                    info = availableUpdate,
                                    palette = palette,
                                    onOpenDetails = onOpenUpdateDialog,
                                    onDismiss = onDismissUpdateBanner
                                )
                            }
                        }

                        // Inline alert banner right below hero when active
                        if (officialAlerts.isNotEmpty() || preventiveAlerts.isNotEmpty()) {
                            item(key = "active_alert") {
                                AppleAlertModule(
                                    officialAlerts = officialAlerts,
                                    preventiveAlerts = preventiveAlerts,
                                    palette = palette,
                                    reducedMotion = preferences.reducedMotion,
                                    onClick = onOpenAlerts
                                )
                            }
                        }

                        if (hasSevereOfficialAlert) {
                            item(key = "solidarity_banner") {
                                SolidarityEmergencyBanner(
                                    palette = palette,
                                    onClick = onOpenAlerts
                                )
                            }
                        }

                        // Unified hourly card with human summary at top + 24h strip
                        item(key = "hourly_unified") {
                            AppleHourlyModule(
                                summary = summary,
                                snapshot = snapshot,
                                today = today,
                                hourly = snapshot.hourly.take(24),
                                tempUnit = preferences.temperatureUnit,
                                updatedAgo = updatedAgo,
                                palette = palette,
                                windUnit = preferences.windUnit,
                                reducedMotion = preferences.reducedMotion
                            )
                        }

                        // Inline 7-Day Forecast (signature Apple Weather layout!)
                        if (snapshot.daily.isNotEmpty()) {
                            item(key = "daily_inline") {
                                AppleDailyForecastModule(
                                    daily = snapshot.daily.take(7),
                                    currentTempC = snapshot.current.temperatureC,
                                    tempUnit = preferences.temperatureUnit,
                                    palette = palette,
                                    reducedMotion = preferences.reducedMotion,
                                    onOpenDetails = onOpenForecast
                                )
                            }
                        }

                        // Short-term 3h precipitation timeline
                        item(key = "rain_window") {
                            AppleRainModule(
                                rainWindow = rainWindow,
                                hourly = snapshot.hourly.take(12),
                                minutelyRain = snapshot.minutelyRain,
                                palette = palette,
                                reducedMotion = preferences.reducedMotion,
                                onClick = onOpenForecast
                            )
                        }

                        // Live animated RainViewer + CARTO precipitation radar preview
                        if (radarRepository != null) {
                            item(key = "rain_radar_preview") {
                                AppleRainRadarCard(
                                    latitude = snapshot.location.latitude,
                                    longitude = snapshot.location.longitude,
                                    cityName = snapshot.location.name,
                                    timeline = radarTimeline,
                                    repository = radarRepository,
                                    palette = palette,
                                    reducedMotion = preferences.reducedMotion,
                                    onOpenFullRadar = onOpenRadar
                                )
                            }
                        }

                        // Square 2-Column Bento Grid in Apple Weather order
                        item(key = "bento_row_1") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppleUvTile(
                                    uvIndex = snapshot.current.uvIndex,
                                    uvMax = today?.uvIndexMax ?: snapshot.current.uvIndex,
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                                AppleSunTile(
                                    isDay = snapshot.current.isDay,
                                    sunrise = today?.sunriseLabel ?: "--:--",
                                    sunset = today?.sunsetLabel ?: "--:--",
                                    timezone = snapshot.location.timezone,
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item(key = "bento_row_2") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppleWindTile(
                                    speedKmh = snapshot.current.windSpeedKmh,
                                    gustsKmh = snapshot.current.windGustsKmh,
                                    directionDeg = snapshot.current.windDirectionDeg,
                                    windUnit = preferences.windUnit,
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                                AppleRainTotalTile(
                                    precipTodayMm = today?.precipitationSumMm ?: snapshot.current.precipitationMm,
                                    rainProb = today?.precipitationProbabilityMax ?: 0,
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item(key = "bento_row_3") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppleFeelsLikeTile(
                                    tempC = snapshot.current.temperatureC,
                                    feelsLikeC = snapshot.current.feelsLikeC,
                                    tempUnit = preferences.temperatureUnit,
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                                AppleHumidityTile(
                                    humidityPercent = snapshot.current.humidityPercent,
                                    dewPointC = snapshot.current.dewPointC,
                                    tempUnit = preferences.temperatureUnit,
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item(key = "bento_row_4") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppleVisibilityTile(
                                    visibilityKm = snapshot.current.visibilityKm,
                                    unit = preferences.visibilityUnit,
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                                ApplePressureTile(
                                    pressureHpa = snapshot.current.pressureHpa,
                                    pressureTrendHpa3h = snapshot.current.pressureTrendHpa3h,
                                    unit = preferences.pressureUnit,
                                    palette = palette,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Full-width Air Quality spectrum card
                        snapshot.airQuality?.primaryAqi?.let { aqi ->
                            item(key = "air_quality") {
                                AppleAirQualityModule(
                                    aqiValue = aqi,
                                    airQuality = snapshot.airQuality,
                                    palette = palette
                                )
                            }
                        }

                        // Moon Phase wide card
                        item(key = "moon_phase") {
                            AppleWeatherCard(
                                palette = palette,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        AppleSectionHeader(
                                            icon = Icons.Rounded.Brightness2,
                                            label = "Lua"
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = moon.phaseName,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Iluminação aproximada: ${moon.illuminationPercent}%",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.72f)
                                        )
                                        if (moon.nextMajorPhaseLabel.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = moon.nextMajorPhaseLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFF9ED8FF)
                                            )
                                        }
                                    }
                                    MoonPhaseGlyph(
                                        phaseFraction = moon.phaseFraction,
                                        size = 54.dp
                                    )
                                }
                            }
                        }

                        // Lifestyle tips grid
                        if (tips.isNotEmpty() && !preferences.compactTodayLayout) {
                            item(key = "lifestyle") {
                                AppleWeatherCard(
                                    palette = palette,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        AppleSectionHeader(
                                            icon = Icons.Rounded.WbSunny,
                                            label = "Para o seu dia"
                                        )
                                        tips.chunked(2).forEach { pair ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                pair.forEach { tip ->
                                                    AppleTipCell(tip = tip, modifier = Modifier.weight(1f))
                                                }
                                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Minimal footer
                        item(key = "footer") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Previsão para ${snapshot.location.name} · Modelo ${snapshot.modelLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.62f),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Atualizado $updatedAgo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.50f)
                                )
                            }
                        }
                    }
                }

                // Frosted sticky top compact header appearing as hero collapses
                androidx.compose.animation.AnimatedVisibility(
                    visible = showStickyBar,
                    enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -it / 2 },
                    exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.skyTop.copy(alpha = 0.94f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                            .clickable {
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = snapshot.location.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, preferences.temperatureUnit)}  ·  ${WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun SkyTopActions(
    canShare: Boolean,
    isRefreshing: Boolean,
    hasUpdate: Boolean,
    onShareClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit,
    ambientAudioEnabled: Boolean = false,
    onToggleAmbientAudio: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (canShare && onToggleAmbientAudio != null) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleAmbientAudio()
                },
                modifier = Modifier.testTag("toggle_ambient_audio_button")
            ) {
                Icon(
                    imageVector = if (ambientAudioEnabled) Icons.AutoMirrored.Rounded.VolumeUp
                    else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = if (ambientAudioEnabled) "Desativar som ambiente" else "Ativar som ambiente",
                    tint = if (ambientAudioEnabled) Color(0xFF8FD4FF) else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        if (canShare) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onShareClick()
                },
                modifier = Modifier.testTag("share_weather_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.cd_share_weather),
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        IconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRefreshClick()
            },
            enabled = !isRefreshing,
            modifier = Modifier.testTag("refresh_weather_button")
        ) {
            if (isRefreshing) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(17.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh),
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Box(contentAlignment = Alignment.Center) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSettingsClick()
                },
                modifier = Modifier.testTag("open_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp)
                )
            }
            if (hasUpdate) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(AtmosAlertAmber)
                        .testTag("settings_update_dot")
                )
            }
        }
    }
}

@Composable
private fun AppleSkyHero(
    snapshot: WeatherSnapshot,
    today: DailyForecastPoint?,
    tempUnit: TemperatureUnit,
    reducedMotion: Boolean,
    collapseFraction: () -> Float = { 0f },
    onCityClick: () -> Unit
) {
    val current = snapshot.current
    val condition = WeatherCodeMapper.toLabel(current.weatherCode, current.isDay)
    val mainTemp = HumanSummaryGenerator.formatTemperature(current.temperatureC, tempUnit)
    val high = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMaxC, tempUnit) } ?: "--"
    val low = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMinC, tempUnit) } ?: "--"
    val softShadow = remember { Shadow(color = Color(0x38001430), offset = Offset(0f, 2f), blurRadius = 10f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                if (!reducedMotion) {
                    val p = collapseFraction().coerceIn(0f, 1f)
                    alpha = (1f - p * 0.92f).coerceIn(0f, 1f)
                    translationY = -p * 34f
                    val s = 1f - p * 0.08f
                    scaleX = s
                    scaleY = s
                }
            }
            .padding(top = 2.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val remoteLocalTime = remember(snapshot.location.timezone, snapshot.location.isFromGps) {
            if (!snapshot.location.isFromGps && HumanSummaryGenerator.isDifferentFromDeviceZone(snapshot.location.timezone)) {
                HumanSummaryGenerator.formatLocalTimeForZone(snapshot.location.timezone)
            } else {
                null
            }
        }
        if (snapshot.location.isFromGps) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "MINHA LOCALIZAÇÃO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp,
                        shadow = softShadow
                    ),
                    color = Color.White.copy(alpha = 0.90f)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        }

        Text(
            text = snapshot.location.name,
            style = MaterialTheme.typography.displayMedium.copy(
                fontWeight = FontWeight.Normal,
                shadow = softShadow
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onCityClick)
                .padding(horizontal = 12.dp, vertical = 2.dp)
                .testTag("city_selector_pill")
        )

        RollingMetricText(
            text = mainTemp,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 92.sp,
                lineHeight = 90.sp,
                fontWeight = FontWeight.Thin,
                fontFeatureSettings = "tnum",
                shadow = softShadow
            ),
            color = Color.White,
            reducedMotion = reducedMotion,
            modifier = Modifier.testTag("hero_temperature")
        )

        Text(
            text = condition,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 19.sp,
                shadow = softShadow
            ),
            color = Color.White.copy(alpha = 0.96f),
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = if (remoteLocalTime != null) {
                "Máx.: $high   Mín.: $low   ·   $remoteLocalTime"
            } else {
                "Máx.: $high   Mín.: $low"
            },
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
                shadow = softShadow
            ),
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 1
        )
    }
}

@Composable
private fun AppleAlertModule(
    officialAlerts: List<OfficialAlert>,
    preventiveAlerts: List<PreventiveAlert>,
    palette: AtmosphericPalette,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val hasOfficial = officialAlerts.isNotEmpty()
    val severity = if (hasOfficial) {
        officialAlerts.maxByOrNull { it.severity.priority }?.severity ?: AlertSeverity.MODERATE
    } else {
        preventiveAlerts.maxByOrNull { it.severity.priority }?.severity ?: AlertSeverity.MODERATE
    }
    val tint = if (severity == AlertSeverity.EXTREME || severity == AlertSeverity.HIGH) AtmosAlertCoral else AtmosAlertAmber
    val headline = if (hasOfficial) officialAlerts.first().title else preventiveAlerts.first().headline

    AppleWeatherCard(
        palette = palette,
        reducedMotion = reducedMotion,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasOfficial) "AVISO OFICIAL" else "ATENÇÃO PREVENTIVA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = tint
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppleHourlyModule(
    summary: String,
    snapshot: WeatherSnapshot,
    today: DailyForecastPoint?,
    hourly: List<HourlyForecastPoint>,
    tempUnit: TemperatureUnit,
    updatedAgo: String,
    palette: AtmosphericPalette,
    windUnit: WindUnit = WindUnit.KMH,
    reducedMotion: Boolean
) {
    val haptic = LocalHapticFeedback.current
    var selectedHourIndex by remember(snapshot.location.id) { mutableStateOf<Int?>(null) }
    val selectedPoint = selectedHourIndex?.let { hourly.getOrNull(it) }
    val displayedSummary = remember(selectedPoint, summary, tempUnit, windUnit) {
        if (selectedPoint == null) {
            summary
        } else {
            val t = HumanSummaryGenerator.formatTemperature(selectedPoint.temperatureC, tempUnit)
            val cond = WeatherCodeMapper.toLabel(selectedPoint.weatherCode, selectedPoint.isDay)
            val rain = if (selectedPoint.precipitationProbability > 0) {
                " · ${selectedPoint.precipitationProbability}% chuva"
            } else ""
            val wind = HumanSummaryGenerator.formatWind(selectedPoint.windSpeedKmh, windUnit)
            "${selectedPoint.hourLabel}: $t, $cond$rain · vento $wind."
        }
    }

    AppleWeatherCard(
        palette = palette,
        contentPadding = PaddingValues(vertical = 12.dp),
        reducedMotion = reducedMotion,
        showRimFx = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = displayedSummary,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "hourlyScrubSummary"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 19.sp
                    ),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("hero_human_summary")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.20f))
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    hourly,
                    key = { index, pt -> "aw_h_${pt.isoTime}_$index" }
                ) { index, point ->
                    val isNow = point.hourLabel == "Agora"
                    val isHighlighted = selectedHourIndex == index || (selectedHourIndex == null && isNow)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    selectedHourIndex == index -> Color.White.copy(alpha = 0.26f)
                                    isHighlighted -> Color.White.copy(alpha = 0.14f)
                                    else -> Color.Transparent
                                }
                            )
                            .let { m ->
                                if (selectedHourIndex == index) {
                                    m.border(0.8.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                } else m
                            }
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedHourIndex = if (selectedHourIndex == index || isNow) null else index
                            }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = point.hourLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isHighlighted) Color.White else Color.White.copy(alpha = 0.80f),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        WeatherGlyph(
                            weatherCode = point.weatherCode,
                            isDay = point.isDay,
                            tint = Color.White,
                            size = 21.dp
                        )
                        Text(
                            text = if (point.precipitationProbability >= 20) "${point.precipitationProbability}%" else " ",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color(0xFF7DD3FF),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = HumanSummaryGenerator.formatTemperature(point.temperatureC, tempUnit),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                    }
                }
            }

            val yesterdayMax = snapshot.yesterdayTempMaxC
            val confidence = snapshot.confidence
            if ((today != null && yesterdayMax != null) || confidence != null || snapshot.isFromCache) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (today != null && yesterdayMax != null) {
                        YesterdayComparisonPill(
                            todayMaxC = today.tempMaxC,
                            yesterdayMaxC = yesterdayMax,
                            unit = tempUnit,
                            palette = palette
                        )
                    }
                    if (confidence != null) {
                        ForecastConfidencePill(
                            confidence = confidence,
                            palette = palette
                        )
                    }
                    if (snapshot.isFromCache) {
                        Text(
                            text = "Salvo $updatedAgo",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleDailyForecastModule(
    daily: List<DailyForecastPoint>,
    currentTempC: Double,
    tempUnit: TemperatureUnit,
    palette: AtmosphericPalette,
    reducedMotion: Boolean,
    onOpenDetails: () -> Unit
) {
    val weekMin = remember(daily) { daily.minOf { it.tempMinC } }
    val weekMax = remember(daily) { daily.maxOf { it.tempMaxC } }

    AppleWeatherCard(
        palette = palette,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        reducedMotion = reducedMotion,
        showRimFx = true,
        onClick = onOpenDetails,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inline_daily_forecast_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AppleSectionHeader(
                    icon = Icons.Rounded.CalendarMonth,
                    label = "Previsão para ${daily.size} dias"
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Ver detalhes",
                    tint = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            daily.forEachIndexed { idx, day ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(Color.White.copy(alpha = 0.18f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatShortPortugueseDay(idx, day.dayLabel),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.width(64.dp)
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(34.dp)
                    ) {
                        WeatherGlyph(
                            weatherCode = day.weatherCode,
                            isDay = true,
                            tint = Color.White,
                            size = 20.dp
                        )
                        if (day.precipitationProbabilityMax >= 20) {
                            Text(
                                text = "${day.precipitationProbabilityMax}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF7DD3FF),
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = HumanSummaryGenerator.formatTemperature(day.tempMinC, tempUnit),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White.copy(alpha = 0.62f),
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(34.dp)
                    )
                    AppleTempRangeBar(
                        dayMinC = day.tempMinC,
                        dayMaxC = day.tempMaxC,
                        weekMinC = weekMin,
                        weekMaxC = weekMax,
                        currentTempC = if (idx == 0) currentTempC else null,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = HumanSummaryGenerator.formatTemperature(day.tempMaxC, tempUnit),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(34.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleRainModule(
    rainWindow: RainWindowInfo,
    hourly: List<HourlyForecastPoint>,
    minutelyRain: List<MinutelyRainPoint>,
    palette: AtmosphericPalette,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val useMinutely = minutelyRain.size >= 4
    val minutelyHasRain = remember(minutelyRain) {
        minutelyRain.any { it.precipitationMm >= 0.1 || it.precipitationProbability >= 35 }
    }
    val headline = remember(minutelyRain, rainWindow, useMinutely) {
        if (useMinutely) {
            val activeNow = minutelyRain.firstOrNull()?.let { it.precipitationMm >= 0.15 } == true
            val firstRain = minutelyRain.firstOrNull { it.precipitationMm >= 0.15 || it.precipitationProbability >= 45 }
            when {
                activeNow -> "Chuva ocorrendo agora — acompanhe a evolução."
                firstRain != null -> "Início provável perto das ${firstRain.timeLabel}."
                else -> "Sem chuva prevista nas próximas 3 horas."
            }
        } else {
            rainWindow.headline
        }
    }
    val titleLabel = if (useMinutely) "Chuva · próximas 3h (15 min)" else "Chuva nas próximas 12h"

    AppleWeatherCard(
        palette = palette,
        reducedMotion = reducedMotion,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rain_window_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AppleSectionHeader(icon = Icons.Rounded.WaterDrop, label = titleLabel)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = headline,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            ) {
                val count = if (useMinutely) minutelyRain.size else hourly.size
                if (count == 0) return@Canvas
                val slotW = size.width / count
                val barW = (slotW * 0.50f).coerceAtLeast(4.dp.toPx())
                for (i in 0 until count) {
                    val x = i * slotW + (slotW - barW) / 2f
                    val prob = if (useMinutely) minutelyRain[i].precipitationProbability else hourly[i].precipitationProbability
                    val mm = if (useMinutely) minutelyRain[i].precipitationMm else hourly[i].precipitationMm
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.12f),
                        topLeft = Offset(x, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    val level = ((prob / 100f).coerceAtLeast((mm / 4.0).toFloat())).coerceIn(0f, 1f)
                    if (level > 0.05f || minutelyHasRain) {
                        val h = (size.height * level).coerceAtLeast(if (mm > 0.05) 4.dp.toPx() else 0f)
                        if (h > 0f) {
                            drawRoundRect(
                                color = Color(0xFF7DD3FF),
                                topLeft = Offset(x, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleUvTile(
    uvIndex: Double,
    uvMax: Double,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val label = when {
        uvIndex >= 11 -> "Extremo"
        uvIndex >= 8 -> "Muito alto"
        uvIndex >= 6 -> "Alto"
        uvIndex >= 3 -> "Moderado"
        else -> "Baixo"
    }
    AppleWeatherCard(palette = palette, modifier = modifier.height(166.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AppleSectionHeader(icon = Icons.Rounded.WbSunny, label = "Índice UV")
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${uvIndex.roundToInt()}",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, fontFeatureSettings = "tnum"),
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(10.dp))
            AppleSpectrumSlider(
                fraction = (uvIndex / 11.0).toFloat(),
                colors = listOf(
                    Color(0xFF4ADE80),
                    Color(0xFFFACC15),
                    Color(0xFFFB923C),
                    Color(0xFFF43F5E),
                    Color(0xFFC084FC)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Pico de ${uvMax.roundToInt()} hoje.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AppleSunTile(
    isDay: Boolean,
    sunrise: String,
    sunset: String,
    timezone: String,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val sunProgress = remember(sunrise, sunset, timezone) { computeSunProgress(sunrise, sunset, timezone) }
    val countdownLabel = remember(sunrise, sunset, timezone, isDay) {
        computeSunCountdown(sunrise, sunset, timezone, isDay)
    }
    AppleWeatherCard(palette = palette, modifier = modifier.height(166.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AppleSectionHeader(
                icon = Icons.Rounded.WbTwilight,
                label = if (isDay) "Pôr do sol" else "Nascer do sol"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isDay) sunset else sunrise,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, fontFeatureSettings = "tnum"),
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppleSunArcGraph(
                progress = sunProgress,
                isDay = isDay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = countdownLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppleWindTile(
    speedKmh: Double,
    gustsKmh: Double,
    directionDeg: Int,
    windUnit: WindUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val speedVal = if (windUnit == WindUnit.MS) (speedKmh / 3.6).roundToInt() else speedKmh.roundToInt()
    val unitStr = if (windUnit == WindUnit.MS) "m/s" else "km/h"
    AppleWeatherCard(palette = palette, modifier = modifier.height(166.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                AppleSectionHeader(icon = Icons.Rounded.Air, label = "Vento")
            }
            Spacer(modifier = Modifier.height(4.dp))
            AppleCompassDial(
                degrees = directionDeg,
                speedText = "$speedVal",
                unitLabel = unitStr,
                size = 86.dp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Rajadas ${HumanSummaryGenerator.formatWind(gustsKmh, windUnit)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.70f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AppleRainTotalTile(
    precipTodayMm: Double,
    rainProb: Int,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    AppleWeatherCard(palette = palette, modifier = modifier.height(166.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AppleSectionHeader(icon = Icons.Rounded.WaterDrop, label = "Precipitação")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = HumanSummaryGenerator.formatPrecipitation(precipTodayMm),
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp, fontFeatureSettings = "tnum"),
                color = Color.White
            )
            Text(
                text = "Hoje",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.90f)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (rainProb >= 25) "Máx. de $rainProb% nas próximas horas."
                else "Baixa probabilidade hoje.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 3
            )
        }
    }
}

@Composable
private fun AppleFeelsLikeTile(
    tempC: Double,
    feelsLikeC: Double,
    tempUnit: TemperatureUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val diff = (feelsLikeC - tempC).roundToInt()
    val note = when {
        diff >= 2 -> "O vento e a umidade aumentam o calor."
        diff <= -2 -> "O vento deixa a sensação mais fresca."
        else -> "Semelhante à temperatura real."
    }
    AppleWeatherCard(palette = palette, modifier = modifier.height(164.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AppleSectionHeader(icon = Icons.Rounded.Thermostat, label = "Sensação")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = HumanSummaryGenerator.formatTemperature(feelsLikeC, tempUnit),
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, fontFeatureSettings = "tnum"),
                color = Color.White
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.74f),
                maxLines = 2
            )
        }
    }
}

@Composable
private fun AppleHumidityTile(
    humidityPercent: Int,
    dewPointC: Double,
    tempUnit: TemperatureUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    AppleWeatherCard(palette = palette, modifier = modifier.height(164.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AppleSectionHeader(icon = Icons.Rounded.Opacity, label = "Umidade")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$humidityPercent%",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, fontFeatureSettings = "tnum"),
                color = Color.White
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Ponto de orvalho em ${HumanSummaryGenerator.formatTemperature(dewPointC, tempUnit)}.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.74f),
                maxLines = 2
            )
        }
    }
}

@Composable
private fun AppleVisibilityTile(
    visibilityKm: Double,
    unit: VisibilityUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val note = when {
        visibilityKm >= 10 -> "Céu perfeitamente limpo ao horizonte."
        visibilityKm >= 5 -> "Boa visibilidade no momento."
        else -> "Reduzida por névoa ou chuva."
    }
    AppleWeatherCard(palette = palette, modifier = modifier.height(166.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AppleSectionHeader(icon = Icons.Rounded.Visibility, label = "Visibilidade")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = HumanSummaryGenerator.formatVisibility(visibilityKm, unit),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, fontFeatureSettings = "tnum"),
                color = Color.White
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.74f),
                maxLines = 2
            )
        }
    }
}

@Composable
private fun ApplePressureTile(
    pressureHpa: Double,
    pressureTrendHpa3h: Double?,
    unit: PressureUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val valueText = if (unit == PressureUnit.MMHG) "${(pressureHpa * 0.750062).roundToInt()}" else "${pressureHpa.roundToInt()}"
    val unitStr = if (unit == PressureUnit.MMHG) "mmHg" else "hPa"
    val tendency = HumanSummaryGenerator.pressureTendencyLabel(pressureTrendHpa3h)
    AppleWeatherCard(palette = palette, modifier = modifier.height(166.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                AppleSectionHeader(icon = Icons.Rounded.Speed, label = "Pressão")
            }
            Spacer(modifier = Modifier.height(6.dp))
            ApplePressureGauge(
                pressureHpa = pressureHpa,
                valueText = valueText,
                unitText = unitStr,
                size = if (tendency != null) 78.dp else 86.dp
            )
            if (tendency != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tendency,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AppleAirQualityModule(
    aqiValue: Int,
    airQuality: com.example.domain.model.AirQualityData,
    palette: AtmosphericPalette
) {
    val isEuropean = airQuality.europeanAqi != null
    val scaleMax = if (isEuropean) 100f else 200f
    val (rating, desc) = HumanSummaryGenerator.airQualityGuidance(airQuality)
    val pm25 = airQuality.pm25
    val pm10 = airQuality.pm10
    AppleWeatherCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AppleSectionHeader(icon = Icons.Rounded.Air, label = "Qualidade do ar")
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$aqiValue · $rating",
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = Color.White
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            AppleSpectrumSlider(
                fraction = (aqiValue / scaleMax).coerceIn(0f, 1f),
                colors = listOf(
                    Color(0xFF4ADE80),
                    Color(0xFFFACC15),
                    Color(0xFFFB923C),
                    Color(0xFFEF4444),
                    Color(0xFFA855F7)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (pm25 != null || pm10 != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pm25?.let {
                        Text(
                            text = "PM2.5: ${it.roundToInt()} µg/m³",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.76f)
                        )
                    }
                    pm10?.let {
                        Text(
                            text = "PM10: ${it.roundToInt()} µg/m³",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.76f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleTipCell(
    tip: LifestyleTip,
    modifier: Modifier = Modifier
) {
    val iconVec = when (tip.icon) {
        LifestyleIcon.CAR_WASH -> Icons.Rounded.LocalCarWash
        LifestyleIcon.WORKOUT -> Icons.Rounded.FitnessCenter
        LifestyleIcon.TRAFFIC -> Icons.Rounded.DirectionsCar
        LifestyleIcon.TRAVEL -> Icons.Rounded.DirectionsCar
        LifestyleIcon.SUN_CARE -> Icons.Rounded.WbSunny
        LifestyleIcon.MOSQUITOES -> Icons.Rounded.PestControl
        LifestyleIcon.CLOTHING -> Icons.Rounded.Checkroom
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(11.dp)
    ) {
        Icon(
            imageVector = iconVec,
            contentDescription = null,
            tint = if (tip.isPositive) Color(0xFF8CD5FF) else AtmosAlertAmber,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = tip.title,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = tip.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.70f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun computeSunProgress(sunrise: String, sunset: String, timezone: String): Float {
    val tz = HumanSummaryGenerator.resolveTimeZone(timezone)
    val cal = if (tz != null) Calendar.getInstance(tz) else Calendar.getInstance()
    val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val start = parseMinutes(sunrise) ?: 360
    val end = parseMinutes(sunset) ?: 1080
    if (end <= start) return 0.5f
    return ((now - start).toFloat() / (end - start).toFloat()).coerceIn(0.03f, 0.97f)
}

private fun computeSunCountdown(
    sunrise: String,
    sunset: String,
    timezone: String,
    isDay: Boolean
): String {
    val tz = HumanSummaryGenerator.resolveTimeZone(timezone)
    val cal = if (tz != null) Calendar.getInstance(tz) else Calendar.getInstance()
    val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val target = if (isDay) parseMinutes(sunset) else parseMinutes(sunrise)
    if (target == null) {
        return if (isDay) "Nascer: $sunrise" else "Pôr do sol: $sunset"
    }
    var diff = target - now
    if (isDay && diff < 0) {
        return "Nascer: $sunrise"
    }
    if (!isDay && diff < 0) {
        diff += 1440
    }
    val prefix = if (isDay) "Pôr em" else "Nascer em"
    return when {
        diff <= 1 -> if (isDay) "Pôr do sol agora" else "Nascer agora"
        diff < 60 -> "$prefix ${diff}min"
        else -> {
            val h = diff / 60
            val m = diff % 60
            if (m == 0) "$prefix ${h}h" else "$prefix ${h}h ${m}min"
        }
    }
}

private fun formatShortPortugueseDay(idx: Int, rawLabel: String): String {
    if (idx == 0) return "Hoje"
    val clean = rawLabel.trim().lowercase()
    return when {
        clean.startsWith("aman") -> "Amanhã"
        clean.startsWith("seg") -> "Seg."
        clean.startsWith("ter") -> "Ter."
        clean.startsWith("qua") -> "Qua."
        clean.startsWith("qui") -> "Qui."
        clean.startsWith("sex") -> "Sex."
        clean.startsWith("sáb") || clean.startsWith("sab") -> "Sáb."
        clean.startsWith("dom") -> "Dom."
        else -> rawLabel.replaceFirstChar { it.uppercase() }.take(6)
    }
}

private fun parseMinutes(hhmm: String): Int? {
    val parts = hhmm.split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    return h * 60 + m
}
