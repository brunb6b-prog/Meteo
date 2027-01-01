package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.AppUpdateInfo
import com.example.data.repository.RadarTileRepository
import com.example.data.repository.RadarTimeline
import com.example.domain.model.AlertSeverity
import com.example.domain.model.AstronomicalAndLifestyle
import com.example.domain.model.CitySummary
import com.example.domain.model.ForecastUiState
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.OfficialAlert
import com.example.domain.model.PreventiveAlert
import com.example.domain.model.SolarLightCycle
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherLocation
import com.example.domain.model.WeatherSnapshot
import com.example.ui.components.AppleRainRadarCard
import com.example.ui.components.AtmosHorizonSolarBand
import com.example.ui.components.AtmosRainWaveChart
import com.example.ui.components.AtmosThermalMeridianBar
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.DiscreetUpdateBanner
import com.example.ui.components.ForecastConfidencePill
import com.example.ui.components.MoonPhaseGlyph
import com.example.ui.components.SkyGlassArcGaugeCard
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.SkyGlassCompassCard
import com.example.ui.components.SkyGlassHero
import com.example.ui.components.SkyGlassIcon
import com.example.ui.components.SkyGlassSectionHeader
import com.example.ui.components.SkyGlassSparkCard
import com.example.ui.components.SkyGlassTheme
import com.example.ui.components.SkyGlassThemes
import com.example.ui.components.SkyGlassTipRow
import com.example.ui.components.SolidarityEmergencyBanner
import com.example.ui.components.TodaySkeletonLoading
import com.example.ui.components.YesterdayComparisonPill
import com.example.ui.components.isMotionConstrained
import com.example.ui.theme.InterFont
import java.util.Calendar
import kotlinx.coroutines.launch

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
    onToggleAmbientAudio: () -> Unit = {},
    diaryEntries: List<com.example.data.local.WeatherDiaryEntity> = emptyList(),
    skillSummaries: List<com.example.domain.verification.ModelSkillSummary> = emptyList()
) {
    val context = LocalContext.current
    val motionAllowed = remember(preferences.reducedMotion, context) {
        !preferences.reducedMotion && !isMotionConstrained(context)
    }

    val activeTheme = when (uiState) {
        is ForecastUiState.Success -> {
            val cat = WeatherCodeMapper.toCategory(uiState.snapshot.current.weatherCode)
            SkyGlassThemes.resolve(cat, uiState.snapshot.current.isDay)
        }
        else -> null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (activeTheme != null) {
                    Modifier.background(
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.32f to activeTheme.scrimMid.copy(alpha = 0.28f),
                            0.62f to activeTheme.scrimMid,
                            1.00f to activeTheme.scrimBottom
                        )
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        when (uiState) {
            is ForecastUiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp)
                ) {
                    TodaySkeletonLoading(reducedMotion = !motionAllowed)
                }
            }

            is ForecastUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .statusBarsPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(palette.skyTop.copy(alpha = 0.65f))
                            .border(0.7.dp, palette.textPrimary.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = uiState.userMessage,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Verifique sua conexão ou escolha outra cidade.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.textPrimary,
                                    contentColor = palette.skyTop
                                ),
                                modifier = Modifier.testTag("retry_weather_button")
                            ) { Text("Tentar novamente", maxLines = 1, softWrap = false) }
                            Button(
                                onClick = onOpenCities,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.cardBgAlt,
                                    contentColor = palette.textPrimary
                                ),
                                modifier = Modifier.testTag("error_open_cities_button")
                            ) { Text("Buscar cidade", maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }

            is ForecastUiState.Success -> {
                val snapshot = uiState.snapshot
                val theme = activeTheme ?: SkyGlassThemes.resolve(
                    WeatherCodeMapper.toCategory(snapshot.current.weatherCode),
                    snapshot.current.isDay
                )
                val compatPalette = remember(theme) { theme.toAtmosphericPalette() }
                val today = snapshot.daily.firstOrNull()
                val listState = rememberLazyListState()
                val haptic = LocalHapticFeedback.current
                val scope = rememberCoroutineScope()
                var selectedHourIndex by remember(snapshot.location.id) { mutableStateOf<Int?>(null) }

                val weatherCategory = remember(snapshot.current.weatherCode) {
                    WeatherCodeMapper.toCategory(snapshot.current.weatherCode)
                }
                val solarMoment = remember(
                    snapshot.location.id,
                    today?.sunriseIso,
                    today?.sunsetIso,
                    snapshot.location.timezone,
                    snapshot.current.isDay,
                    weatherCategory,
                    snapshot.fetchedAtEpochMs
                ) {
                    SolarLightCycle.compute(
                        sunriseIso = today?.sunriseIso,
                        sunsetIso = today?.sunsetIso,
                        sunriseLabel = today?.sunriseLabel,
                        sunsetLabel = today?.sunsetLabel,
                        timezone = snapshot.location.timezone,
                        isDayFallback = snapshot.current.isDay,
                        category = weatherCategory
                    )
                }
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

                val heroCollapse by remember(listState) {
                    derivedStateOf {
                        when {
                            listState.firstVisibleItemIndex >= 1 -> 1f
                            else -> (listState.firstVisibleItemScrollOffset / 320f).coerceIn(0f, 1f)
                        }
                    }
                }
                val showStickyBar by remember(listState) {
                    derivedStateOf { listState.firstVisibleItemIndex >= 1 }
                }
                LaunchedEffect(listState) {
                    snapshotFlow { heroCollapse }.collect { onScrollProgressChanged(it) }
                }

                val pullState = rememberPullToRefreshState()

                Box(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        state = pullState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = pullState,
                                isRefreshing = uiState.isRefreshing,
                                containerColor = theme.dockFill,
                                color = theme.accent,
                                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                            )
                        }
                    ) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = 114.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("today_list")
                        ) {
                            // ── 1. Open-Air Living Sky Hero + 4-Stat Pill Bar ───────
                            item(key = "hero") {
                                SkyGlassHero(
                                    snapshot = snapshot,
                                    today = today,
                                    solarMoment = solarMoment,
                                    humanSummary = summary,
                                    tempUnit = preferences.temperatureUnit,
                                    windUnit = preferences.windUnit,
                                    theme = theme,
                                    reducedMotion = !motionAllowed,
                                    isRefreshing = uiState.isRefreshing,
                                    hasUpdate = availableUpdate != null,
                                    ambientAudioEnabled = ambientAudioEnabled,
                                    onToggleAmbientAudio = onToggleAmbientAudio,
                                    onShareClick = { onShareWeather(snapshot) },
                                    onRefreshClick = onRefresh,
                                    onSettingsClick = onOpenSettings,
                                    onCityClick = onOpenCities,
                                    savedCities = savedCities,
                                    onSelectCity = onSelectLocation
                                )
                            }

                            // ── 2. Active Alert Banner (matches v2.6 flow) ──────────
                            if (officialAlerts.isNotEmpty() || preventiveAlerts.isNotEmpty()) {
                                item(key = "active_alert") {
                                    SkyGlassAlertBanner(
                                        officialAlerts = officialAlerts,
                                        preventiveAlerts = preventiveAlerts,
                                        theme = theme,
                                        onClick = onOpenAlerts,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }

                            if (showUpdateBanner && availableUpdate != null) {
                                item(key = "update_banner") {
                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        DiscreetUpdateBanner(
                                            info = availableUpdate,
                                            palette = compatPalette,
                                            onOpenDetails = onOpenUpdateDialog,
                                            onDismiss = onDismissUpdateBanner
                                        )
                                    }
                                }
                            }

                            if (hasSevereOfficialAlert) {
                                item(key = "solidarity_banner") {
                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        SolidarityEmergencyBanner(
                                            palette = compatPalette,
                                            onClick = onOpenAlerts
                                        )
                                    }
                                }
                            }

                            // ── 3. Frosted Hourly Card (summary + strip + pills) ────
                            item(key = "hourly_unified") {
                                val hourly = snapshot.hourly.take(24)
                                val selectedPt = selectedHourIndex?.let { hourly.getOrNull(it) }
                                val note = remember(selectedPt, preferences.temperatureUnit, preferences.windUnit) {
                                    selectedPt?.let { pt ->
                                        val t = HumanSummaryGenerator.formatTemperature(pt.temperatureC, preferences.temperatureUnit)
                                        val cond = WeatherCodeMapper.toLabel(pt.weatherCode, pt.isDay)
                                        val rain = if (pt.precipitationProbability > 0) " · ${pt.precipitationProbability}%" else ""
                                        "${pt.hourLabel}: $t, $cond$rain"
                                    }
                                }
                                val hasYesterday = today != null && snapshot.yesterdayTempMaxC != null
                                val hasHistorical = today != null && snapshot.historicalAvgMaxC != null
                                val hasConfidence = snapshot.confidence != null

                                SkyGlassCard(
                                    theme = theme,
                                    contentPadding = PaddingValues(vertical = 16.dp),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        AnimatedContent(
                                            targetState = note ?: summary,
                                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                            label = "skyHourlyHeadline"
                                        ) { headline ->
                                            Text(
                                                text = headline,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontFamily = InterFont,
                                                    fontWeight = if (note != null) FontWeight.Medium else FontWeight.Normal,
                                                    fontSize = 15.sp,
                                                    lineHeight = 21.sp,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = if (note != null) theme.accent else theme.inkPrimary.copy(alpha = 0.96f),
                                                modifier = if (note == null) Modifier.testTag("hero_human_summary") else Modifier
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(start = 12.dp, end = 24.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                            .drawWithContent {
                                                drawContent()
                                                drawRect(
                                                    brush = Brush.horizontalGradient(
                                                        0.0f to Color.Black,
                                                        0.88f to Color.Black,
                                                        1.0f to Color.Transparent
                                                    ),
                                                    blendMode = BlendMode.DstIn
                                                )
                                            }
                                    ) {
                                        itemsIndexed(hourly) { idx, point ->
                                            val isNow = idx == 0
                                            val isActive = selectedHourIndex == idx || (selectedHourIndex == null && isNow)
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier
                                                    .width(62.dp)
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .background(
                                                        if (isActive) theme.dockActiveBg.copy(alpha = 0.22f)
                                                        else Color.Transparent
                                                    )
                                                    .border(
                                                        width = if (isActive) 0.8.dp else 0.dp,
                                                        color = if (isActive) theme.cardBorder else Color.Transparent,
                                                        shape = RoundedCornerShape(20.dp)
                                                    )
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedHourIndex = if (selectedHourIndex == idx) null else idx
                                                    }
                                                    .padding(vertical = 10.dp, horizontal = 4.dp)
                                            ) {
                                                Text(
                                                    text = if (isNow) "Agora" else point.hourLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = InterFont,
                                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = if (isActive) theme.inkPrimary else theme.inkMuted
                                                )
                                                SkyGlassIcon(
                                                    weatherCode = point.weatherCode,
                                                    isDay = point.isDay,
                                                    size = 32.dp
                                                )
                                                Text(
                                                    text = HumanSummaryGenerator.formatTemperature(point.temperatureC, preferences.temperatureUnit),
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontFamily = InterFont,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = theme.inkPrimary
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = "${point.precipitationProbability}%",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontFamily = InterFont,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = if (point.precipitationProbability >= 20) theme.rainTint else theme.inkMuted.copy(alpha = 0.65f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (hasYesterday || hasHistorical || hasConfidence) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        FlowRow(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (today != null && snapshot.yesterdayTempMaxC != null) {
                                                YesterdayComparisonPill(
                                                    todayMaxC = today.tempMaxC,
                                                    yesterdayMaxC = snapshot.yesterdayTempMaxC,
                                                    unit = preferences.temperatureUnit,
                                                    palette = compatPalette
                                                )
                                            }
                                            if (today != null && snapshot.historicalAvgMaxC != null) {
                                                val diffC = today.tempMaxC - snapshot.historicalAvgMaxC
                                                val diffUnit = if (preferences.temperatureUnit == com.example.domain.model.TemperatureUnit.FAHRENHEIT) {
                                                    kotlin.math.round(diffC * 9.0 / 5.0).toInt()
                                                } else {
                                                    kotlin.math.round(diffC).toInt()
                                                }
                                                val histLabel = when {
                                                    diffUnit > 0 -> "+${diffUnit}° acima da média histórica"
                                                    diffUnit < 0 -> "${diffUnit}° abaixo da média histórica"
                                                    else -> "Na média histórica"
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(theme.inkPrimary.copy(alpha = 0.12f))
                                                        .border(0.6.dp, theme.cardBorder, CircleShape)
                                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                                        .testTag("historical_avg_pill")
                                                ) {
                                                    Text(
                                                        text = histLabel,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = InterFont,
                                                            fontWeight = FontWeight.Medium,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = theme.inkPrimary
                                                    )
                                                }
                                            }
                                            snapshot.confidence?.let { conf ->
                                                ForecastConfidencePill(
                                                    confidence = conf,
                                                    palette = compatPalette
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // ── 4. Rain Window Card (preserves exact test contract) ─
                            item(key = "rain_window") {
                                val useMinutely = snapshot.minutelyRain.size >= 4
                                val headline = remember(useMinutely, snapshot.minutelyRain, rainWindow) {
                                    if (useMinutely) {
                                        val activeNow = snapshot.minutelyRain.firstOrNull()?.let {
                                            it.precipitationMm >= 0.1 || it.precipitationProbability >= 60
                                        } == true
                                        val firstRain = snapshot.minutelyRain.firstOrNull {
                                            it.precipitationMm >= 0.1 || it.precipitationProbability >= 50
                                        }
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

                                SkyGlassCard(
                                    theme = theme,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                        .clickable(onClick = onOpenForecast)
                                        .testTag("rain_window_card")
                                ) {
                                    SkyGlassSectionHeader(
                                        title = titleLabel,
                                        icon = Icons.Rounded.WaterDrop,
                                        theme = theme
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = headline,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InterFont),
                                        color = theme.inkSecondary
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    AtmosRainWaveChart(
                                        useMinutely = useMinutely,
                                        hourly = snapshot.hourly.take(12),
                                        minutelyRain = snapshot.minutelyRain,
                                        palette = compatPalette
                                    )
                                }
                            }

                            // ── 5. 7-Day Forecast Frosted Card ──────────────────────
                            if (snapshot.daily.isNotEmpty()) {
                                item(key = "daily_inline") {
                                    val days = snapshot.daily.take(7)
                                    val weekMin = remember(days) { days.minOf { it.tempMinC } }
                                    val weekMax = remember(days) { days.maxOf { it.tempMaxC } }

                                    SkyGlassCard(
                                        theme = theme,
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp)
                                            .clickable(onClick = onOpenForecast)
                                            .testTag("inline_daily_forecast_card")
                                    ) {
                                        SkyGlassSectionHeader(
                                            title = "Próximos 7 dias",
                                            icon = Icons.Rounded.CalendarMonth,
                                            theme = theme,
                                            trailing = {
                                                Icon(
                                                    imageVector = Icons.Rounded.ChevronRight,
                                                    contentDescription = "Ver previsão completa",
                                                    tint = theme.inkMuted,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        days.forEachIndexed { idx, day ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = formatSkyDay(idx, day.dayLabel),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = InterFont,
                                                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = theme.inkPrimary,
                                                    modifier = Modifier.width(66.dp),
                                                    maxLines = 1
                                                )
                                                SkyGlassIcon(
                                                    weatherCode = day.weatherCode,
                                                    isDay = true,
                                                    size = 24.dp
                                                )
                                                Text(
                                                    text = if (day.precipitationProbabilityMax >= 20) "${day.precipitationProbabilityMax}%" else "",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = InterFont,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = theme.rainTint,
                                                    modifier = Modifier.width(30.dp),
                                                    textAlign = TextAlign.End
                                                )
                                                Text(
                                                    text = HumanSummaryGenerator.formatTemperature(day.tempMinC, preferences.temperatureUnit),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = InterFont,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = theme.inkMuted,
                                                    modifier = Modifier.width(30.dp),
                                                    textAlign = TextAlign.End
                                                )
                                                AtmosThermalMeridianBar(
                                                    dayMinC = day.tempMinC,
                                                    dayMaxC = day.tempMaxC,
                                                    weekMinC = weekMin,
                                                    weekMaxC = weekMax,
                                                    palette = compatPalette,
                                                    currentTempC = if (idx == 0) snapshot.current.temperatureC else null,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = HumanSummaryGenerator.formatTemperature(day.tempMaxC, preferences.temperatureUnit),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = InterFont,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = theme.inkPrimary,
                                                    modifier = Modifier.width(30.dp),
                                                    textAlign = TextAlign.End
                                                )
                                            }
                                            if (idx < days.lastIndex) {
                                                HorizontalDivider(thickness = 0.5.dp, color = theme.hairline)
                                            }
                                        }
                                    }
                                }
                            }

                            // ── 6. Live Radar Preview ───────────────────────────────
                            if (radarRepository != null) {
                                item(key = "radar_preview") {
                                    SkyGlassCard(
                                        theme = theme,
                                        contentPadding = PaddingValues(16.dp),
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        AppleRainRadarCard(
                                            latitude = snapshot.location.latitude,
                                            longitude = snapshot.location.longitude,
                                            cityName = snapshot.location.name,
                                            timeline = radarTimeline,
                                            repository = radarRepository,
                                            palette = compatPalette,
                                            reducedMotion = !motionAllowed,
                                            onOpenFullRadar = onOpenRadar
                                        )
                                    }
                                }
                            }

                            // ── 7. Arc Gauges: UV & Humidity ────────────────────────
                            item(key = "gauges_uv_humidity") {
                                val uv = snapshot.current.uvIndex
                                val (uvLabel, _) = HumanSummaryGenerator.uvGuidance(uv)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SkyGlassArcGaugeCard(
                                        title = "Índice UV",
                                        icon = Icons.Rounded.WbSunny,
                                        valueText = "${uv.toInt()}",
                                        noteText = uvLabel,
                                        fraction = (uv / 11.0).toFloat(),
                                        arcColor = theme.accent,
                                        theme = theme,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SkyGlassArcGaugeCard(
                                        title = "Umidade",
                                        icon = Icons.Rounded.Opacity,
                                        valueText = "${snapshot.current.humidityPercent}%",
                                        noteText = "Orvalho ${HumanSummaryGenerator.formatTemperature(snapshot.current.dewPointC, preferences.temperatureUnit)}",
                                        fraction = snapshot.current.humidityPercent / 100f,
                                        arcColor = theme.inkPrimary.copy(alpha = 0.86f),
                                        theme = theme,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // ── 8. Compass Wind & Barometric Pressure Sparkline ─────
                            item(key = "gauges_wind_pressure") {
                                val cardinal = HumanSummaryGenerator.windDirectionLabel(snapshot.current.windDirectionDeg)
                                val trendLabel = HumanSummaryGenerator.pressureTendencyLabel(snapshot.current.pressureTrendHpa3h) ?: "Estável"
                                val pressureSamples = remember(snapshot.current.pressureHpa, snapshot.current.pressureTrendHpa3h) {
                                    val nowP = snapshot.current.pressureHpa
                                    val d = snapshot.current.pressureTrendHpa3h ?: 0.0
                                    listOf(nowP - d, nowP - d * 0.65, nowP - d * 0.35, nowP - d * 0.12, nowP)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SkyGlassCompassCard(
                                        title = "Vento",
                                        icon = Icons.Rounded.Air,
                                        windValue = HumanSummaryGenerator.formatWind(snapshot.current.windSpeedKmh, preferences.windUnit),
                                        cardinal = cardinal,
                                        directionDeg = snapshot.current.windDirectionDeg.toDouble(),
                                        theme = theme,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val pressureAlert = AstronomicalAndLifestyle.computePressureAlertHint(snapshot.current.pressureTrendHpa3h)
                                    SkyGlassSparkCard(
                                        title = "Pressão",
                                        icon = Icons.Rounded.Speed,
                                        valueText = HumanSummaryGenerator.formatPressure(snapshot.current.pressureHpa, preferences.pressureUnit),
                                        noteText = pressureAlert ?: trendLabel,
                                        samples = pressureSamples,
                                        theme = theme,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // ── 9. Feels Like & Visibility Compact Frosted Pair ─────
                            item(key = "gauges_feels_vis") {
                                val feelsDiff = snapshot.current.feelsLikeC - snapshot.current.temperatureC
                                val feelsNote = when {
                                    feelsDiff >= 1.5 -> "Acima da real"
                                    feelsDiff <= -1.5 -> "Vento refresca"
                                    else -> "Igual à real"
                                }
                                val visKm = snapshot.current.visibilityKm
                                val visNote = when {
                                    visKm >= 10 -> "Visão limpa"
                                    visKm >= 5 -> "Boa visão"
                                    visKm >= 2 -> "Neblina leve"
                                    else -> "Reduzida"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SkyGlassCard(
                                        theme = theme,
                                        contentPadding = PaddingValues(16.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        SkyGlassSectionHeader("Sensação", Icons.Rounded.Thermostat, theme)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = HumanSummaryGenerator.formatTemperature(snapshot.current.feelsLikeC, preferences.temperatureUnit),
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = InterFont,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = theme.inkPrimary
                                        )
                                        Text(
                                            text = feelsNote,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFont),
                                            color = theme.inkSecondary
                                        )
                                    }
                                    SkyGlassCard(
                                        theme = theme,
                                        contentPadding = PaddingValues(16.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        SkyGlassSectionHeader("Visibilidade", Icons.Rounded.Visibility, theme)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = HumanSummaryGenerator.formatVisibility(visKm, preferences.visibilityUnit),
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = InterFont,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = theme.inkPrimary
                                        )
                                        Text(
                                            text = visNote,
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFont),
                                            color = theme.inkSecondary
                                        )
                                    }
                                }
                            }

                            // ── 10. Sun & Moon Card ─────────────────────────────────
                            if (today != null) {
                                item(key = "sun_moon") {
                                    SkyGlassCard(
                                        theme = theme,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        SkyGlassSectionHeader("Sol & Lua", Icons.Rounded.WbTwilight, theme)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        AtmosHorizonSolarBand(
                                            solarMoment = solarMoment,
                                            countdownLabel = computeSunCountdownSky(
                                                today.sunriseLabel,
                                                today.sunsetLabel,
                                                snapshot.location.timezone,
                                                snapshot.current.isDay
                                            ),
                                            palette = compatPalette
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(theme.inkPrimary.copy(alpha = 0.08f))
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            MoonPhaseGlyph(phaseFraction = moon.phaseFraction, size = 36.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${moon.phaseName} · ${moon.illuminationPercent}%",
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = InterFont,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = theme.inkPrimary
                                                )
                                                Text(
                                                    text = moon.summary,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                                                    color = theme.inkSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // ── 11. Air Quality Card ────────────────────────────────
                            snapshot.airQuality?.let { aq ->
                                val aqi = aq.primaryAqi
                                if (aqi != null) {
                                    item(key = "air_quality") {
                                        val (label, guidance) = HumanSummaryGenerator.airQualityGuidance(aq)
                                        val tint = if (aqi > 80) theme.alertTint else theme.accent
                                        SkyGlassCard(
                                            theme = theme,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        ) {
                                            SkyGlassSectionHeader(
                                                title = "Qualidade do ar",
                                                icon = Icons.Rounded.Eco,
                                                theme = theme,
                                                trailing = {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(tint.copy(alpha = 0.22f))
                                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    ) {
                                                        Text(
                                                            text = "$label · $aqi",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontFamily = InterFont,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFeatureSettings = "tnum"
                                                            ),
                                                            color = tint
                                                        )
                                                    }
                                                }
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = guidance,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InterFont),
                                                color = theme.inkSecondary
                                            )
                                            val metricChips = remember(aq) {
                                                buildList {
                                                    aq.europeanAqi?.let { add("AQI EU $it") }
                                                    aq.usAqi?.let { add("AQI US $it") }
                                                    aq.pm25?.let { add("PM2.5 ${it.toInt()}") }
                                                    aq.pm10?.let { add("PM10 ${it.toInt()}") }
                                                    aq.dust?.takeIf { it >= 5.0 }?.let { add("Poeira ${it.toInt()} µg") }
                                                    aq.pollenPeakLevel?.let { add("Pólen $it") }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Estimativa regional (Open-Meteo CAMS) · escalas EU e US não são equivalentes.",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                                                color = theme.inkMuted
                                            )
                                            if (metricChips.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(10.dp))
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    metricChips.forEach { chipText ->
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(theme.inkPrimary.copy(alpha = 0.09f))
                                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                                        ) {
                                                            Text(
                                                                text = chipText,
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontFamily = InterFont,
                                                                    fontFeatureSettings = "tnum"
                                                                ),
                                                                color = theme.inkSecondary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (aq.hourlyAqi.size >= 6) {
                                                Spacer(modifier = Modifier.height(12.dp))
                                                val maxBar = (aq.hourlyAqi.maxOrNull() ?: 100).coerceAtLeast(60).toFloat()
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(34.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                    verticalAlignment = Alignment.Bottom
                                                ) {
                                                    aq.hourlyAqi.take(24).forEach { value ->
                                                        val frac = (value / maxBar).coerceIn(0.18f, 1f)
                                                        val barTint = if (value > 80) theme.alertTint else theme.accent
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height((34f * frac).dp)
                                                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                                                .background(barTint.copy(alpha = 0.72f))
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = aq.hourlyAqiLabels.firstOrNull() ?: "Agora",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        color = theme.inkMuted
                                                    )
                                                    Text(
                                                        text = "Tendência 24h",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        color = theme.inkMuted
                                                    )
                                                    Text(
                                                        text = aq.hourlyAqiLabels.take(24).lastOrNull() ?: "+24h",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        color = theme.inkMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // ── 12. Daily Recommendations ───────────────────────────
                            if (tips.isNotEmpty()) {
                                item(key = "lifestyle_tips") {
                                    SkyGlassCard(
                                        theme = theme,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        SkyGlassSectionHeader("Para o seu dia", Icons.Rounded.TipsAndUpdates, theme)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            tips.take(6).forEach { tip ->
                                                SkyGlassTipRow(tip = tip, theme = theme)
                                            }
                                        }
                                    }
                                }
                            }

                            // ── 12.5. Intelligence, Stability, Impacts, Explainability & Diary ──
                            item(key = "weather_intelligence") {
                                val stability = remember(snapshot) {
                                    com.example.domain.stability.WeatherStabilityEvaluator.evaluate(snapshot)
                                }
                                val transitions = remember(snapshot) {
                                    com.example.domain.transition.WeatherTransitionDetector.detect(snapshot)
                                }
                                val impacts = remember(snapshot) {
                                    com.example.domain.impact.WeatherImpactEngine.evaluate(snapshot)
                                }
                                val explanation = remember(snapshot) {
                                    com.example.domain.explainability.WeatherExplainabilityEngine.explain(snapshot)
                                }
                                com.example.ui.components.WeatherIntelligenceCard(
                                    stability = stability,
                                    transitions = transitions,
                                    impacts = impacts,
                                    explanation = explanation,
                                    diaryEntries = diaryEntries,
                                    skillSummaries = skillSummaries,
                                    theme = theme,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }

                            // ── 13. Subtle Footer ───────────────────────────────────
                            item(key = "footer") {
                                Text(
                                    text = "${snapshot.sourceName} · Atualizado $updatedAgo",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                                    color = theme.inkMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 10.dp)
                                )
                            }
                        }
                    }

                    // Frosted sticky pill bar once scrolled past hero
                    AnimatedVisibility(
                        visible = showStickyBar,
                        enter = slideInVertically(tween(220)) { -it } + fadeIn(tween(180)),
                        exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(CircleShape)
                                .background(theme.dockFill)
                                .border(0.7.dp, theme.cardBorder, CircleShape)
                                .clickable {
                                    scope.launch { listState.animateScrollToItem(0) }
                                }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = snapshot.location.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = InterFont,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = theme.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = theme.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SkyGlassIcon(
                                    weatherCode = snapshot.current.weatherCode,
                                    isDay = snapshot.current.isDay,
                                    size = 24.dp
                                )
                                Text(
                                    text = HumanSummaryGenerator.formatTemperature(
                                        snapshot.current.temperatureC,
                                        preferences.temperatureUnit
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = InterFont,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = theme.inkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkyGlassAlertBanner(
    officialAlerts: List<OfficialAlert>,
    preventiveAlerts: List<PreventiveAlert>,
    theme: SkyGlassTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasOfficial = officialAlerts.isNotEmpty()
    val severity = if (hasOfficial) {
        officialAlerts.maxByOrNull { it.severity.priority }?.severity ?: AlertSeverity.MODERATE
    } else {
        preventiveAlerts.maxByOrNull { it.severity.priority }?.severity ?: AlertSeverity.MODERATE
    }
    val tint = if (severity == AlertSeverity.EXTREME || severity == AlertSeverity.HIGH) theme.alertTint else theme.warnTint
    val headline = if (hasOfficial) officialAlerts.first().title else preventiveAlerts.first().headline

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(tint.copy(alpha = 0.24f))
            .border(0.8.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (hasOfficial) "Aviso oficial" else "Atenção preventiva",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Bold
                ),
                color = tint
            )
            Text(
                text = headline,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = InterFont),
                color = theme.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = theme.inkSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun computeSunCountdownSky(
    sunrise: String,
    sunset: String,
    timezone: String,
    isDay: Boolean
): String {
    val tz = HumanSummaryGenerator.resolveTimeZone(timezone)
    val cal = if (tz != null) Calendar.getInstance(tz) else Calendar.getInstance()
    val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val target = if (isDay) parseSkyMins(sunset) else parseSkyMins(sunrise)
    if (target == null) return if (isDay) "Nascer $sunrise" else "Pôr $sunset"
    var diff = target - now
    if (isDay && diff < 0) return "Nascer $sunrise"
    if (!isDay && diff < 0) diff += 1440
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

private fun formatSkyDay(idx: Int, rawLabel: String): String {
    if (idx == 0) return "Hoje"
    val clean = rawLabel.trim().lowercase()
    return when {
        clean.startsWith("aman") -> "Amanhã"
        clean.startsWith("seg") -> "Segunda"
        clean.startsWith("ter") -> "Terça"
        clean.startsWith("qua") -> "Quarta"
        clean.startsWith("qui") -> "Quinta"
        clean.startsWith("sex") -> "Sexta"
        clean.startsWith("sáb") || clean.startsWith("sab") -> "Sábado"
        clean.startsWith("dom") -> "Domingo"
        else -> rawLabel.replaceFirstChar { it.uppercase() }.take(8)
    }
}

private fun parseSkyMins(hhmm: String): Int? {
    val parts = hhmm.split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    return h * 60 + m
}
