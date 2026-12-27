package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalCarWash
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PestControl
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AlertSeverity
import com.example.domain.model.AstronomicalAndLifestyle
import com.example.domain.model.DailyForecastPoint
import com.example.domain.model.ForecastUiState
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.LifestyleIcon
import com.example.domain.model.LifestyleTip
import com.example.domain.model.MinutelyRainPoint
import com.example.domain.model.OfficialAlert
import com.example.domain.model.PreventiveAlert
import com.example.domain.model.RainWindowInfo
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import com.example.domain.model.WindUnit
import com.example.domain.model.CitySummary
import com.example.domain.model.WeatherLocation
import com.example.ui.components.AqiRingGauge
import com.example.ui.components.AtmosLogoMark
import com.example.ui.components.AtmosphericPalette
import com.example.data.repository.AppUpdateInfo
import com.example.ui.components.CityPagerDots
import com.example.ui.components.DiscreetUpdateBanner
import com.example.ui.components.ForecastConfidencePill
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MoonPhaseGlyph
import com.example.ui.components.RollingMetricText
import com.example.ui.components.SolidarityEmergencyBanner
import com.example.ui.components.SunHorizonProgressBar
import com.example.ui.components.TodaySkeletonLoading
import com.example.ui.components.WeatherGlyph
import com.example.ui.components.WindCompassDial
import com.example.ui.components.YesterdayComparisonPill
import com.example.ui.components.isMotionConstrained
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosAlertCoral
import com.example.ui.theme.AtmosSafeMint
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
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
    onDismissUpdateBanner: () -> Unit = {}
) {
    val context = LocalContext.current
    val motionAllowed = remember(preferences.reducedMotion, context) {
        !preferences.reducedMotion && !isMotionConstrained(context)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = 18.dp)
    ) {
        when (uiState) {
            is ForecastUiState.Loading -> {
                TodayTopBar(
                    cityTitle = "Carregando…",
                    isFromGps = false,
                    isRefreshing = true,
                    canShare = false,
                    reducedMotion = preferences.reducedMotion,
                    palette = palette,
                    onCityClick = onOpenCities,
                    onShareClick = {},
                    onRefreshClick = onRefresh,
                    onSettingsClick = onOpenSettings
                )
                TodaySkeletonLoading(
                    reducedMotion = !motionAllowed
                )
            }

            is ForecastUiState.Error -> {
                TodayTopBar(
                    cityTitle = "ATMOS",
                    isFromGps = false,
                    isRefreshing = false,
                    canShare = false,
                    reducedMotion = preferences.reducedMotion,
                    palette = palette,
                    onCityClick = onOpenCities,
                    onShareClick = {},
                    onRefreshClick = onRefresh,
                    onSettingsClick = onOpenSettings
                )
                Spacer(modifier = Modifier.height(40.dp))
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = preferences.reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = uiState.userMessage,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Verifique sua conexão ou escolha outra cidade.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = Color(0xFF0A121C)
                                ),
                                modifier = Modifier.testTag("retry_weather_button")
                            ) {
                                Text("Tentar novamente", maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = onOpenCities,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.14f),
                                    contentColor = palette.textPrimary
                                ),
                                modifier = Modifier.testTag("error_open_cities_button")
                            ) {
                                Text("Buscar cidade", maxLines = 1, softWrap = false)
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
                val heroSummary = remember(snapshot, preferences.temperatureUnit) {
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
                val moonPhase = remember(snapshot.fetchedAtEpochMs) {
                    AstronomicalAndLifestyle.computeMoonPhase(snapshot.fetchedAtEpochMs)
                }
                val lifestyleTips = remember(snapshot) {
                    AstronomicalAndLifestyle.buildLifestyleTips(snapshot)
                }

                TodayTopBar(
                    cityTitle = snapshot.location.name,
                    isFromGps = snapshot.location.isFromGps,
                    isRefreshing = uiState.isRefreshing,
                    canShare = true,
                    hasUpdate = availableUpdate != null,
                    reducedMotion = preferences.reducedMotion,
                    palette = palette,
                    onCityClick = onOpenCities,
                    onShareClick = { onShareWeather(snapshot) },
                    onRefreshClick = onRefresh,
                    onSettingsClick = onOpenSettings
                )

                CityPagerDots(
                    savedCities = savedCities,
                    activeLocationId = snapshot.location.id,
                    palette = palette,
                    onSelectCity = { onSelectLocation(it.location) }
                )

                if (showUpdateBanner && availableUpdate != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    DiscreetUpdateBanner(
                        info = availableUpdate,
                        palette = palette,
                        onOpenDetails = onOpenUpdateDialog,
                        onDismiss = onDismissUpdateBanner
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh
                ) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 6.dp, bottom = 122.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("today_list")
                    ) {
                    item(key = "freshness") {
                        androidx.compose.animation.AnimatedVisibility(visible = uiState.offlineNotice != null) {
                            LiquidGlassCard(
                                palette = palette,
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                reducedMotion = preferences.reducedMotion,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("offline_notice_banner")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = AtmosAlertAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${uiState.offlineNotice} · Salvo $updatedAgo",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Open-air sculptural centered Hero (draw-phase parallax + horizontal city swipe)
                    item(key = "hero") {
                        Box(
                            modifier = Modifier
                                .pointerInput(savedCities, snapshot.location.id) {
                                    if (savedCities.size <= 1) return@pointerInput
                                    var totalDrag = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { totalDrag = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            totalDrag += dragAmount
                                        },
                                        onDragEnd = {
                                            val idx = savedCities.indexOfFirst { it.location.id == snapshot.location.id }
                                            if (idx < 0) return@detectHorizontalDragGestures
                                            if (totalDrag < -110f && idx < savedCities.lastIndex) {
                                                onSelectLocation(savedCities[idx + 1].location)
                                            } else if (totalDrag > 110f && idx > 0) {
                                                onSelectLocation(savedCities[idx - 1].location)
                                            }
                                        }
                                    )
                                }
                                .graphicsLayer {
                                    if (motionAllowed) {
                                        val fraction = if (listState.firstVisibleItemIndex > 0) 1f
                                        else (listState.firstVisibleItemScrollOffset / 520f).coerceIn(0f, 1f)
                                        val s = 1f - fraction * 0.08f
                                        scaleX = s
                                        scaleY = s
                                        alpha = 1f - fraction * 0.58f
                                        translationY = fraction * 44f
                                    }
                                }
                        ) {
                            EditorialHeroBlock(
                                snapshot = snapshot,
                                today = today,
                                summary = heroSummary,
                                updatedAgo = updatedAgo,
                                tempUnit = preferences.temperatureUnit,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette
                            )
                        }
                    }

                    if (officialAlerts.isNotEmpty() || preventiveAlerts.isNotEmpty()) {
                        item(key = "alert_banner") {
                            ActiveAlertInlineBanner(
                                officialAlerts = officialAlerts,
                                preventiveAlerts = preventiveAlerts,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                onClick = onOpenAlerts
                            )
                        }
                    }

                    val hasSevereOfficial = officialAlerts.any {
                        it.severity == AlertSeverity.HIGH || it.severity == AlertSeverity.EXTREME
                    }
                    if (hasSevereOfficial) {
                        item(key = "solidarity_banner") {
                            SolidarityEmergencyBanner(
                                palette = palette,
                                onClick = onOpenAlerts
                            )
                        }
                    }

                    item(key = "hourly_strip") {
                        HourlyForecastCard(
                            hourly = snapshot.hourly.take(24),
                            tempUnit = preferences.temperatureUnit,
                            reducedMotion = preferences.reducedMotion,
                            palette = palette
                        )
                    }

                    item(key = "rain_window") {
                        RainWindowCard(
                            rainWindow = rainWindow,
                            hourly = snapshot.hourly.take(12),
                            minutelyRain = snapshot.minutelyRain,
                            reducedMotion = preferences.reducedMotion,
                            palette = palette,
                            onClick = onOpenForecast
                        )
                    }

                    item(key = "grid_row_1") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WindTile(
                                windSpeedKmh = snapshot.current.windSpeedKmh,
                                windGustsKmh = snapshot.current.windGustsKmh,
                                windDirectionDeg = snapshot.current.windDirectionDeg,
                                windUnit = preferences.windUnit,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                            HumidityTile(
                                humidityPercent = snapshot.current.humidityPercent,
                                dewPointC = snapshot.current.dewPointC,
                                tempUnit = preferences.temperatureUnit,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item(key = "grid_row_2") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UvIndexTile(
                                uvIndex = if (snapshot.current.isDay) snapshot.current.uvIndex
                                else (today?.uvIndexMax ?: 0.0),
                                isShowingPeak = !snapshot.current.isDay,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                            SunCycleTile(
                                today = today,
                                isDay = snapshot.current.isDay,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item(key = "air_quality") {
                        AirQualityCard(
                            snapshot = snapshot,
                            reducedMotion = preferences.reducedMotion,
                            palette = palette
                        )
                    }

                    item(key = "grid_row_3") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CompactMetricTile(
                                icon = Icons.Rounded.Compress,
                                label = "Pressão",
                                value = HumanSummaryGenerator.formatPressure(
                                    snapshot.current.pressureHpa,
                                    preferences.pressureUnit
                                ),
                                hint = when {
                                    snapshot.current.pressureHpa < 1007 -> "Baixa · mais nuvens"
                                    snapshot.current.pressureHpa > 1020 -> "Alta · tempo firme"
                                    else -> "Estável"
                                },
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                            CompactMetricTile(
                                icon = Icons.Rounded.Visibility,
                                label = "Visibilidade",
                                value = HumanSummaryGenerator.formatVisibility(
                                    snapshot.current.visibilityKm,
                                    preferences.visibilityUnit
                                ),
                                hint = when {
                                    snapshot.current.visibilityKm < 3.0 -> "Reduzida"
                                    snapshot.current.visibilityKm < 8.0 -> "Moderada"
                                    else -> "Ampla"
                                },
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (!preferences.compactTodayLayout) {
                        item(key = "moon_phase") {
                            MoonPhaseCard(
                                phaseFraction = moonPhase.phaseFraction,
                                phaseName = moonPhase.phaseName,
                                illuminationPercent = moonPhase.illuminationPercent,
                                summary = moonPhase.summary,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette
                            )
                        }

                        item(key = "lifestyle_tips") {
                            LifestyleTipsSection(
                                tips = lifestyleTips,
                                reducedMotion = preferences.reducedMotion,
                                palette = palette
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
private fun TodayTopBar(
    cityTitle: String,
    isFromGps: Boolean,
    isRefreshing: Boolean,
    canShare: Boolean,
    hasUpdate: Boolean = false,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    onCityClick: () -> Unit,
    onShareClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        LiquidGlassCard(
            palette = palette,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            emphasis = 1.0f,
            reducedMotion = reducedMotion,
            onClick = onCityClick,
            modifier = Modifier
                .weight(1f, fill = false)
                .testTag("city_selector_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = if (isFromGps) Icons.Rounded.MyLocation else Icons.Rounded.LocationOn,
                    contentDescription = stringResource(R.string.cd_city_selector),
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = cityTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            if (canShare) {
                IconButton(
                    onClick = onShareClick,
                    modifier = Modifier.testTag("share_weather_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_weather),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(
                onClick = onRefreshClick,
                enabled = !isRefreshing,
                modifier = Modifier.testTag("refresh_weather_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        color = palette.textPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Box(contentAlignment = Alignment.Center) {
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (hasUpdate) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 10.dp, end = 10.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .testTag("settings_update_dot")
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialHeroBlock(
    snapshot: WeatherSnapshot,
    today: DailyForecastPoint?,
    summary: String,
    updatedAgo: String,
    tempUnit: TemperatureUnit,
    reducedMotion: Boolean,
    palette: AtmosphericPalette
) {
    val current = snapshot.current
    val conditionLabel = WeatherCodeMapper.toLabel(current.weatherCode, current.isDay)
    val mainTemp = HumanSummaryGenerator.formatTemperature(current.temperatureC, tempUnit)
    val feelsLike = HumanSummaryGenerator.formatTemperature(current.feelsLikeC, tempUnit)
    val high = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMaxC, tempUnit) } ?: "--"
    val low = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMinC, tempUnit) } ?: "--"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 26.dp, bottom = 18.dp, start = 8.dp, end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeatherGlyph(
                weatherCode = current.weatherCode,
                isDay = current.isDay,
                tint = palette.accent,
                size = 20.dp
            )
            Text(
                text = conditionLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        RollingMetricText(
            text = mainTemp,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            reducedMotion = reducedMotion,
            modifier = Modifier.testTag("hero_temperature")
        )

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Sensação $feelsLike",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textSecondary
            )
            Text(text = "·", color = palette.textMuted)
            Text(
                text = "Máx $high",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Text(
                text = "Mín $low",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = summary,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Normal,
                lineHeight = 22.sp
            ),
            color = palette.textPrimary.copy(alpha = 0.90f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .testTag("hero_human_summary")
        )

        val yesterdayMax = snapshot.yesterdayTempMaxC
        if (today != null && yesterdayMax != null) {
            Spacer(modifier = Modifier.height(10.dp))
            YesterdayComparisonPill(
                todayMaxC = today.tempMaxC,
                yesterdayMaxC = yesterdayMax,
                unit = tempUnit,
                palette = palette
            )
        }

        val confidence = snapshot.confidence
        if (confidence != null) {
            Spacer(modifier = Modifier.height(6.dp))
            ForecastConfidencePill(
                confidence = confidence,
                palette = palette
            )
        }

        if (snapshot.isFromCache) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Salvo $updatedAgo",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
    }
}

@Composable
private fun ActiveAlertInlineBanner(
    officialAlerts: List<OfficialAlert>,
    preventiveAlerts: List<PreventiveAlert>,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    onClick: () -> Unit
) {
    val hasOfficial = officialAlerts.isNotEmpty()
    val topSeverity = if (hasOfficial) {
        officialAlerts.maxByOrNull { it.severity.priority }?.severity ?: AlertSeverity.MODERATE
    } else {
        preventiveAlerts.maxByOrNull { it.severity.priority }?.severity ?: AlertSeverity.MODERATE
    }
    val accent = when (topSeverity) {
        AlertSeverity.EXTREME, AlertSeverity.HIGH -> AtmosAlertCoral
        else -> AtmosAlertAmber
    }
    val title = if (hasOfficial) officialAlerts.first().title else preventiveAlerts.first().headline
    val badge = if (hasOfficial) "Comunicado oficial" else "Aviso preventivo"

    LiquidGlassCard(
        palette = palette,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        reducedMotion = reducedMotion,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_alert_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = badge, style = MaterialTheme.typography.labelSmall, color = accent)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HourlyForecastCard(
    hourly: List<HourlyForecastPoint>,
    tempUnit: TemperatureUnit,
    reducedMotion: Boolean,
    palette: AtmosphericPalette
) {
    LiquidGlassCard(
        palette = palette,
        contentPadding = PaddingValues(vertical = 16.dp),
        reducedMotion = reducedMotion,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Próximas 24 horas",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    hourly,
                    key = { index, point -> "hourly_${point.isoTime}_$index" }
                ) { _, point ->
                    val isNow = point.hourLabel == "Agora"
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (isNow) palette.accent.copy(alpha = 0.20f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                            .width(50.dp)
                    ) {
                        Text(
                            text = point.hourLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isNow) palette.textPrimary else palette.textMuted,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(9.dp))
                        WeatherGlyph(
                            weatherCode = point.weatherCode,
                            isDay = point.isDay,
                            tint = if (isNow) palette.accent else palette.textPrimary,
                            size = 21.dp
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = if (point.precipitationProbability >= 20) "${point.precipitationProbability}%" else " ",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = HumanSummaryGenerator.formatTemperature(point.temperatureC, tempUnit),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RainWindowCard(
    rainWindow: RainWindowInfo,
    hourly: List<HourlyForecastPoint>,
    minutelyRain: List<MinutelyRainPoint> = emptyList(),
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    onClick: () -> Unit
) {
    val useMinutely = minutelyRain.size >= 4
    val minutelyTotalMm = remember(minutelyRain) { minutelyRain.sumOf { it.precipitationMm } }
    val minutelyPeakProb = remember(minutelyRain) { minutelyRain.maxOfOrNull { it.precipitationProbability } ?: 0 }
    val minutelyHasRain = remember(minutelyRain) {
        minutelyRain.any { it.precipitationMm >= 0.1 || it.precipitationProbability >= 35 }
    }
    val minutelyHeadline = remember(minutelyRain) {
        val activeNow = minutelyRain.firstOrNull()?.let { it.precipitationMm >= 0.15 } == true
        val firstRain = minutelyRain.firstOrNull { it.precipitationMm >= 0.15 || it.precipitationProbability >= 45 }
        when {
            activeNow -> "Chuva ocorrendo agora — acompanhe a evolução."
            firstRain != null -> "Início provável perto das ${firstRain.timeLabel}."
            else -> "Sem chuva prevista nas próximas 3 horas."
        }
    }

    val context = LocalContext.current
    val motionAllowed = remember(reducedMotion, context) {
        !reducedMotion && !isMotionConstrained(context)
    }
    val revealKey = if (useMinutely) minutelyRain else hourly
    val waveReveal = remember(revealKey) { Animatable(if (motionAllowed) 0f else 1f) }
    LaunchedEffect(revealKey, motionAllowed) {
        if (!motionAllowed) {
            waveReveal.snapTo(1f)
            return@LaunchedEffect
        }
        waveReveal.snapTo(0f)
        waveReveal.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
    }

    val titleLabel = if (useMinutely) "Chuva · próximas 3h (15 min)" else "Chuva nas próximas 12h"
    val showRainMetric = if (useMinutely) minutelyHasRain else rainWindow.hasRainSoon
    val metricText = if (useMinutely) {
        if (minutelyHasRain) {
            "${HumanSummaryGenerator.formatPrecipitation(minutelyTotalMm)} · $minutelyPeakProb%"
        } else "Seco"
    } else {
        if (rainWindow.hasRainSoon) {
            "${HumanSummaryGenerator.formatPrecipitation(rainWindow.totalVolumeMm)} · ${rainWindow.peakProbability}%"
        } else "Seco"
    }
    val headlineText = if (useMinutely) minutelyHeadline else rainWindow.headline

    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rain_window_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TileHeader(icon = Icons.Rounded.WaterDrop, label = titleLabel, palette = palette)
                Text(
                    text = metricText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (showRainMetric) palette.accent else palette.textMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = headlineText,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )

            Spacer(modifier = Modifier.height(14.dp))

            val barColor = palette.accent
            val trackColor = Color.White.copy(alpha = 0.09f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            ) {
                val count = if (useMinutely) minutelyRain.size else hourly.size
                if (count == 0) return@Canvas
                val progress = waveReveal.value
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.44f).coerceAtLeast(4.dp.toPx())
                for (index in 0 until count) {
                    val x = index * slotWidth + (slotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    val localProgress = ((progress * 1.4f) - (index * 0.035f)).coerceIn(0f, 1f)
                    val prob = if (useMinutely) minutelyRain[index].precipitationProbability else hourly[index].precipitationProbability
                    val mm = if (useMinutely) minutelyRain[index].precipitationMm else hourly[index].precipitationMm
                    val fraction = (prob / 100f).coerceIn(0f, 1f)
                    val minVisibleMm = if (useMinutely) 0.05 else 0.1
                    val heightFrac = (if (mm > minVisibleMm) maxOf(fraction, 0.24f) else fraction) * localProgress
                    if (heightFrac > 0.02f) {
                        val barH = size.height * heightFrac
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(barColor, barColor.copy(alpha = 0.45f)),
                                startY = size.height - barH,
                                endY = size.height
                            ),
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val labels = if (useMinutely) {
                    listOfNotNull(
                        minutelyRain.getOrNull(0)?.timeLabel,
                        minutelyRain.getOrNull(4)?.timeLabel,
                        minutelyRain.getOrNull(8)?.timeLabel,
                        minutelyRain.lastOrNull()?.timeLabel
                    ).distinct()
                } else {
                    listOfNotNull(
                        hourly.getOrNull(0)?.hourLabel,
                        hourly.getOrNull(3)?.hourLabel,
                        hourly.getOrNull(6)?.hourLabel,
                        hourly.getOrNull(9)?.hourLabel,
                        hourly.lastOrNull()?.hourLabel
                    )
                }
                labels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun WindTile(
    windSpeedKmh: Double,
    windGustsKmh: Double,
    windDirectionDeg: Int,
    windUnit: WindUnit,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = modifier.height(162.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            TileHeader(icon = Icons.Rounded.Air, label = "Vento", palette = palette)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = HumanSummaryGenerator.formatWind(windSpeedKmh, windUnit),
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = HumanSummaryGenerator.windDirectionLabel(windDirectionDeg),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }
                WindCompassDial(
                    degrees = windDirectionDeg,
                    accentColor = palette.accent,
                    trackColor = palette.textSecondary,
                    size = 42.dp
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Rajadas ${HumanSummaryGenerator.formatWind(windGustsKmh, windUnit)}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HumidityTile(
    humidityPercent: Int,
    dewPointC: Double,
    tempUnit: TemperatureUnit,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = modifier.height(162.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TileHeader(icon = Icons.Rounded.WaterDrop, label = "Umidade", palette = palette)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "$humidityPercent%",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Orvalho ${HumanSummaryGenerator.formatTemperature(dewPointC, tempUnit)}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = HumanSummaryGenerator.humidityComfort(humidityPercent),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UvIndexTile(
    uvIndex: Double,
    isShowingPeak: Boolean,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val (level, advice) = HumanSummaryGenerator.uvGuidance(uvIndex)
    val accentColor = when {
        uvIndex >= 11 -> AtmosAlertCoral
        uvIndex >= 6 -> AtmosAlertAmber
        else -> AtmosSafeMint
    }
    val fillFrac by animateFloatAsState(
        targetValue = (uvIndex / 12.0).toFloat().coerceIn(0.06f, 1f),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "uvFill"
    )
    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = modifier.height(164.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TileHeader(
                icon = Icons.Rounded.WbSunny,
                label = if (isShowingPeak) "UV máx." else "Índice UV",
                palette = palette
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${uvIndex.roundToInt()}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = level,
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fillFrac)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = advice,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SunCycleTile(
    today: DailyForecastPoint?,
    isDay: Boolean,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val sunrise = today?.sunriseLabel ?: "--:--"
    val sunset = today?.sunsetLabel ?: "--:--"
    val sunProgress = remember(today, isDay) {
        if (!isDay) 0.0f else computeApproximateSunProgress(sunrise, sunset)
    }

    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = modifier.height(164.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TileHeader(icon = Icons.Rounded.WbSunny, label = "Sol", palette = palette)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isDay) "Durante o dia" else "Após o pôr do sol",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.weight(1f))
            SunHorizonProgressBar(
                progress = sunProgress,
                accentColor = if (isDay) Color(0xFFF3CFA0) else palette.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Nasce", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Text(
                        text = sunrise,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "Se põe", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    Text(
                        text = sunset,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AirQualityCard(
    snapshot: WeatherSnapshot,
    reducedMotion: Boolean,
    palette: AtmosphericPalette
) {
    val aq = snapshot.airQuality
    val (label, advice) = HumanSummaryGenerator.airQualityGuidance(aq)
    val aqiValue = aq?.primaryAqi
    val badgeColor = when {
        aqiValue == null -> palette.textMuted
        aqiValue <= 40 -> AtmosSafeMint
        aqiValue <= 60 -> AtmosAlertAmber
        else -> AtmosAlertCoral
    }

    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("air_quality_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (aqiValue != null) {
                AqiRingGauge(
                    aqiValue = aqiValue,
                    maxAqi = if (aq.europeanAqi != null) 100 else 150,
                    color = badgeColor,
                    textColor = palette.textPrimary,
                    size = 66.dp
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TileHeader(icon = Icons.Rounded.Eco, label = "Qualidade do ar", palette = palette)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = badgeColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = advice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
                if (aq?.pm25 != null || aq?.pm10 != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        aq.pm25?.let { pm25 ->
                            MetricPill(text = "PM2.5: ${pm25.roundToInt()} µg/m³", palette = palette)
                        }
                        aq.pm10?.let { pm10 ->
                            MetricPill(text = "PM10: ${pm10.roundToInt()} µg/m³", palette = palette)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(text: String, palette: AtmosphericPalette) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun MoonPhaseCard(
    phaseFraction: Float,
    phaseName: String,
    illuminationPercent: Int,
    summary: String,
    reducedMotion: Boolean,
    palette: AtmosphericPalette
) {
    val (riseHint, setHint) = remember(phaseFraction) {
        AstronomicalAndLifestyle.formatMoonScheduleHint(phaseFraction)
    }
    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("moon_phase_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MoonPhaseGlyph(phaseFraction = phaseFraction, size = 60.dp)
            Column(modifier = Modifier.weight(1f)) {
                TileHeader(icon = Icons.Rounded.NightsStay, label = "Lua", palette = palette)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = phaseName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "$illuminationPercent%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Nascer $riseHint  ·  Pôr $setHint",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }
    }
}

@Composable
private fun LifestyleTipsSection(
    tips: List<LifestyleTip>,
    reducedMotion: Boolean,
    palette: AtmosphericPalette
) {
    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lifestyle_tips_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Dicas para o dia",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            tips.chunked(2).forEachIndexed { rowIdx, pair ->
                if (rowIdx > 0) Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { tip ->
                        LifestyleTipCell(
                            tip = tip,
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LifestyleTipCell(
    tip: LifestyleTip,
    palette: AtmosphericPalette,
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
    val tint = if (tip.isPositive) palette.accent else AtmosAlertAmber

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.055f))
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        Icon(
            imageVector = iconVec,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = tip.title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tip.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    hint: String,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TileHeader(icon = icon, label = label, palette = palette)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = palette.textPrimary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TileHeader(
    icon: ImageVector,
    label: String,
    palette: AtmosphericPalette
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun computeApproximateSunProgress(sunrise: String, sunset: String): Float {
    val cal = java.util.Calendar.getInstance()
    val nowMinutes = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    val startMin = parseMinutes(sunrise) ?: (6 * 60)
    val endMin = parseMinutes(sunset) ?: (18 * 60)
    if (endMin <= startMin) return 0.5f
    return ((nowMinutes - startMin).toFloat() / (endMin - startMin).toFloat()).coerceIn(0.05f, 0.95f)
}

private fun parseMinutes(hhmm: String): Int? {
    val parts = hhmm.split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    return h * 60 + m
}
