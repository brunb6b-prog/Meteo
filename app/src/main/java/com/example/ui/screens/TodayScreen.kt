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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.domain.model.OfficialAlert
import com.example.domain.model.PreventiveAlert
import com.example.domain.model.RainWindowInfo
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import com.example.domain.model.WindUnit
import com.example.ui.components.AtmosLogoMark
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MoonPhaseGlyph
import com.example.ui.components.RollingMetricText
import com.example.ui.components.SunHorizonProgressBar
import com.example.ui.components.WeatherGlyph
import com.example.ui.components.WindCompassDial
import com.example.ui.components.isMotionConstrained
import com.example.ui.components.AqiRingGauge
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosAlertCoral
import com.example.ui.theme.AtmosSafeMint
import kotlin.math.roundToInt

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
    modifier: Modifier = Modifier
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
                TodayTopBar(
                    cityTitle = "Carregando…",
                    isFromGps = false,
                    isRefreshing = true,
                    reducedMotion = preferences.reducedMotion,
                    palette = palette,
                    onCityClick = onOpenCities,
                    onRefreshClick = onRefresh,
                    onSettingsClick = onOpenSettings
                )
                Spacer(modifier = Modifier.height(64.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AtmosLogoMark(
                        size = 52.dp,
                        primaryColor = palette.textPrimary,
                        secondaryColor = palette.accent
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Atualizando previsão do tempo…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            is ForecastUiState.Error -> {
                TodayTopBar(
                    cityTitle = "ATMOS",
                    isFromGps = false,
                    isRefreshing = false,
                    reducedMotion = preferences.reducedMotion,
                    palette = palette,
                    onCityClick = onOpenCities,
                    onRefreshClick = onRefresh,
                    onSettingsClick = onOpenSettings
                )
                Spacer(modifier = Modifier.height(36.dp))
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
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Verifique sua conexão ou selecione outra cidade manualmente.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = Color(0xFF0A1420)
                                ),
                                modifier = Modifier.testTag("retry_weather_button")
                            ) {
                                Text("Tentar novamente", maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = onOpenCities,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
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
                    reducedMotion = preferences.reducedMotion,
                    palette = palette,
                    onCityClick = onOpenCities,
                    onRefreshClick = onRefresh,
                    onSettingsClick = onOpenSettings
                )

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 6.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "freshness") {
                        AnimatedVisibility(visible = uiState.offlineNotice != null) {
                            LiquidGlassCard(
                                palette = palette,
                                shape = RoundedCornerShape(16.dp),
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

                    // Draw-phase parallax: reads scroll offset inside graphicsLayer to prevent recomposition
                    item(key = "hero") {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                if (motionAllowed) {
                                    val fraction = if (listState.firstVisibleItemIndex > 0) 1f
                                    else (listState.firstVisibleItemScrollOffset / 520f).coerceIn(0f, 1f)
                                    val s = 1f - fraction * 0.08f
                                    scaleX = s
                                    scaleY = s
                                    alpha = 1f - fraction * 0.55f
                                    translationY = fraction * 42f
                                }
                            }
                        ) {
                            HeroTemperatureBlock(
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

                    item(key = "rain_window") {
                        RainWindowCard(
                            rainWindow = rainWindow,
                            hourly = snapshot.hourly.take(12),
                            reducedMotion = preferences.reducedMotion,
                            palette = palette,
                            onClick = onOpenForecast
                        )
                    }

                    item(key = "hourly_strip") {
                        HourlyForecastCard(
                            hourly = snapshot.hourly.take(24),
                            tempUnit = preferences.temperatureUnit,
                            reducedMotion = preferences.reducedMotion,
                            palette = palette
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
                                label = "PRESSÃO",
                                value = HumanSummaryGenerator.formatPressure(
                                    snapshot.current.pressureHpa,
                                    preferences.pressureUnit
                                ),
                                hint = when {
                                    snapshot.current.pressureHpa < 1007 -> "Baixa · favorece nuvens"
                                    snapshot.current.pressureHpa > 1020 -> "Alta · tempo mais firme"
                                    else -> "Estável"
                                },
                                reducedMotion = preferences.reducedMotion,
                                palette = palette,
                                modifier = Modifier.weight(1f)
                            )
                            CompactMetricTile(
                                icon = Icons.Rounded.Visibility,
                                label = "VISIBILIDADE",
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

                    item(key = "footer") {
                        Text(
                            text = "Dados por Open-Meteo · Atualizado $updatedAgo · Sem anúncios",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 4.dp)
                        )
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
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    onCityClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        LiquidGlassCard(
            palette = palette,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            emphasis = 1.15f,
            reducedMotion = reducedMotion,
            onClick = onCityClick,
            modifier = Modifier
                .weight(1f, fill = false)
                .testTag("city_selector_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isFromGps) Icons.Rounded.MyLocation else Icons.Rounded.LocationOn,
                    contentDescription = stringResource(R.string.cd_city_selector),
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = cityTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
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
        }
    }
}

@Composable
private fun HeroTemperatureBlock(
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
            .padding(top = 6.dp, bottom = 4.dp, start = 4.dp, end = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AtmosLogoMark(
                    size = 18.dp,
                    primaryColor = palette.textPrimary,
                    secondaryColor = palette.accent
                )
                Text(
                    text = "ATMOS",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    letterSpacing = 2.6.sp
                )
            }
            Text(
                text = if (snapshot.isFromCache) "OFFLINE · $updatedAgo" else "ATUALIZADO $updatedAgo",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            RollingMetricText(
                text = mainTemp,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary,
                reducedMotion = reducedMotion,
                modifier = Modifier.testTag("hero_temperature")
            )
            Column(horizontalAlignment = Alignment.End) {
                WeatherGlyph(
                    weatherCode = current.weatherCode,
                    isDay = current.isDay,
                    tint = palette.textPrimary,
                    size = 44.dp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = conditionLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Text(
                text = "Sensação $feelsLike",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = palette.textSecondary
            )
            Text(text = "·", color = palette.textMuted)
            Text(
                text = "Máx $high  Mín $low",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        LiquidGlassCard(
            palette = palette,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
            emphasis = 1.2f,
            reducedMotion = reducedMotion,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_human_summary")
        ) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    lineHeight = 22.sp
                ),
                color = palette.textPrimary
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
    val badge = if (hasOfficial) {
        "OFICIAL · ${officialAlerts.first().originAgency.substringBefore("·").trim()}"
    } else {
        "AVISO PREVENTIVO"
    }

    LiquidGlassCard(
        palette = palette,
        shape = RoundedCornerShape(18.dp),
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
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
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
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun RainWindowCard(
    rainWindow: RainWindowInfo,
    hourly: List<HourlyForecastPoint>,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val motionAllowed = remember(reducedMotion, context) {
        !reducedMotion && !isMotionConstrained(context)
    }
    val waveReveal = remember(hourly) { Animatable(if (motionAllowed) 0f else 1f) }
    LaunchedEffect(hourly, motionAllowed) {
        if (!motionAllowed) {
            waveReveal.snapTo(1f)
            return@LaunchedEffect
        }
        waveReveal.snapTo(0f)
        waveReveal.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
    }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "JANELA DE CHUVA · 12H",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                }
                Text(
                    text = if (rainWindow.hasRainSoon) {
                        "${HumanSummaryGenerator.formatPrecipitation(rainWindow.totalVolumeMm)} · máx ${rainWindow.peakProbability}%"
                    } else "Seco",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (rainWindow.hasRainSoon) palette.accent else palette.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = rainWindow.headline,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )

            Spacer(modifier = Modifier.height(14.dp))

            val barColor = palette.accent
            val trackColor = Color.White.copy(alpha = 0.14f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (hourly.isEmpty()) return@Canvas
                val progress = waveReveal.value
                val slotWidth = size.width / hourly.size
                val barWidth = (slotWidth * 0.50f).coerceAtLeast(4.dp.toPx())
                hourly.forEachIndexed { index, point ->
                    val x = index * slotWidth + (slotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    val localProgress = ((progress * 1.4f) - (index * 0.035f)).coerceIn(0f, 1f)
                    val fraction = (point.precipitationProbability / 100f).coerceIn(0f, 1f)
                    val heightFrac = (if (point.precipitationMm > 0.1) maxOf(fraction, 0.18f) else fraction) * localProgress
                    if (heightFrac > 0.02f) {
                        val barH = size.height * heightFrac
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    barColor,
                                    barColor.copy(alpha = if (point.precipitationMm >= 4.0) 0.85f else 0.55f)
                                ),
                                startY = size.height - barH,
                                endY = size.height
                            ),
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val labels = listOfNotNull(
                    hourly.getOrNull(0)?.hourLabel,
                    hourly.getOrNull(3)?.hourLabel,
                    hourly.getOrNull(6)?.hourLabel,
                    hourly.getOrNull(9)?.hourLabel,
                    hourly.lastOrNull()?.hourLabel
                )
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
                text = "PRÓXIMAS 24 HORAS",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(hourly, key = { it.isoTime }) { point ->
                    val isNow = point.hourLabel == "Agora"
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isNow) Color.White.copy(alpha = 0.16f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .width(50.dp)
                    ) {
                        Text(
                            text = point.hourLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isNow) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isNow) palette.textPrimary else palette.textSecondary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        WeatherGlyph(
                            weatherCode = point.weatherCode,
                            isDay = point.isDay,
                            tint = palette.textPrimary,
                            size = 22.dp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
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
        modifier = modifier.height(166.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            TileHeader(icon = Icons.Rounded.Air, label = "VENTO", palette = palette)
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
                    size = 44.dp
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
        modifier = modifier.height(166.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TileHeader(icon = Icons.Rounded.WaterDrop, label = "UMIDADE", palette = palette)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "$humidityPercent%",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Ponto de orvalho ${HumanSummaryGenerator.formatTemperature(dewPointC, tempUnit)}",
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
        modifier = modifier.height(168.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TileHeader(
                icon = Icons.Rounded.WbSunny,
                label = if (isShowingPeak) "UV MÁX." else "ÍNDICE UV",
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
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fillFrac)
                        .height(5.dp)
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
    val statusLabel = if (isDay) "Durante o dia" else "Após o pôr do sol"

    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = modifier.height(168.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TileHeader(icon = Icons.Rounded.WbSunny, label = "SOL", palette = palette)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.weight(1f))
            SunHorizonProgressBar(
                progress = sunProgress,
                accentColor = if (isDay) Color(0xFFF0C67F) else palette.accent,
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
                    size = 68.dp
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TileHeader(icon = Icons.Rounded.Eco, label = "QUALIDADE DO AR", palette = palette)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = 0.2f))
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
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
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
            MoonPhaseGlyph(
                phaseFraction = phaseFraction,
                size = 64.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                TileHeader(icon = Icons.Rounded.NightsStay, label = "FASE DA LUA", palette = palette)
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
                        text = "$illuminationPercent% visível",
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
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Nascer aprox. $riseHint  ·  Pôr aprox. $setHint",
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
                text = "DICAS DE ESTILO DE VIDA",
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
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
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
