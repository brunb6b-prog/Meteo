package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CitySummary
import com.example.domain.model.DailyForecastPoint
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.SolarMoment
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherLocation
import com.example.domain.model.WeatherSnapshot
import com.example.domain.model.WindUnit
import com.example.ui.theme.InterFont

/**
 * Centered classic ATMOS hero matching the user's v2.6 layout floating over
 * the pure smooth gradient atmospheric sky (no real-life background photo):
 * - Top-right subtle icon row (audio, share, refresh, settings)
 * - Centered location eyebrow + city name
 * - Sculptural centered temperature, condition label, and high/low range
 */
@Composable
fun SkyGlassHero(
    snapshot: WeatherSnapshot,
    today: DailyForecastPoint?,
    solarMoment: SolarMoment,
    humanSummary: String,
    tempUnit: TemperatureUnit,
    windUnit: WindUnit,
    theme: SkyGlassTheme,
    reducedMotion: Boolean,
    isRefreshing: Boolean,
    hasUpdate: Boolean,
    ambientAudioEnabled: Boolean,
    onToggleAmbientAudio: () -> Unit,
    onShareClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onCityClick: () -> Unit,
    savedCities: List<CitySummary> = emptyList(),
    onSelectCity: (WeatherLocation) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val current = snapshot.current
    val condition = WeatherCodeMapper.toLabel(current.weatherCode, current.isDay)
    val mainTemp = HumanSummaryGenerator.formatTemperature(current.temperatureC, tempUnit)
    val high = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMaxC, tempUnit) } ?: "--"
    val low = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMinC, tempUnit) } ?: "--"
    val softShadow = remember {
        Shadow(color = Color(0x3D0B1626), offset = Offset(0f, 2f), blurRadius = 10f)
    }
    val remoteLocalTime = remember(snapshot.location.timezone, snapshot.location.isFromGps) {
        if (!snapshot.location.isFromGps &&
            HumanSummaryGenerator.isDifferentFromDeviceZone(snapshot.location.timezone)
        ) {
            HumanSummaryGenerator.formatLocalTimeForZone(snapshot.location.timezone)
        } else null
    }
    val eyebrowText = when {
        snapshot.location.isFromGps -> "MINHA LOCALIZAÇÃO"
        remoteLocalTime != null -> "${solarMoment.eyebrowLabel.uppercase()} · $remoteLocalTime"
        else -> solarMoment.eyebrowLabel.uppercase()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Minimal top-right action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(
                onClick = onToggleAmbientAudio,
                modifier = Modifier.testTag("ambient_audio_toggle")
            ) {
                Icon(
                    imageVector = if (ambientAudioEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = if (ambientAudioEnabled) "Silenciar ambiente" else "Ouvir clima",
                    tint = if (ambientAudioEnabled) theme.accent else theme.inkPrimary.copy(alpha = 0.88f),
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(
                onClick = onShareClick,
                modifier = Modifier.testTag("share_weather_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Compartilhar",
                    tint = theme.inkPrimary.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onRefreshClick,
                modifier = Modifier.testTag("refresh_weather_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        color = theme.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Atualizar",
                        tint = theme.inkPrimary.copy(alpha = 0.88f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.testTag("open_settings_button")
            ) {
                Box {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Ajustes",
                        tint = theme.inkPrimary.copy(alpha = 0.88f),
                        modifier = Modifier.size(21.dp)
                    )
                    if (hasUpdate) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(theme.accent)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 2. Centered location eyebrow + city name (tappable to change city)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onCityClick)
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("city_selector_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (snapshot.location.isFromGps) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = theme.inkSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = eyebrowText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.1.sp,
                        fontSize = 11.sp,
                        shadow = softShadow
                    ),
                    color = theme.inkSecondary
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = snapshot.location.name,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 30.sp,
                    letterSpacing = (-0.4).sp,
                    shadow = softShadow
                ),
                color = theme.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        // 3. Sculptural centered temperature, condition, and min/max range
        RollingMetricText(
            text = mainTemp,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = InterFont,
                fontSize = 96.sp,
                lineHeight = 96.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-3.5).sp,
                fontFeatureSettings = "tnum",
                shadow = softShadow
            ),
            color = theme.inkPrimary,
            reducedMotion = reducedMotion,
            modifier = Modifier.testTag("hero_temperature")
        )
        Text(
            text = condition,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = InterFont,
                fontWeight = FontWeight.Normal,
                fontSize = 21.sp,
                shadow = softShadow
            ),
            color = theme.inkPrimary.copy(alpha = 0.96f),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Máx.: $high   Mín.: $low",
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = InterFont,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                fontFeatureSettings = "tnum",
                shadow = softShadow
            ),
            color = theme.inkPrimary.copy(alpha = 0.90f),
            textAlign = TextAlign.Center
        )

        if (savedCities.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                savedCities.take(6).forEachIndexed { idx, city ->
                    val active = city.location.id == snapshot.location.id
                    Box(
                        modifier = Modifier
                            .height(20.dp)
                            .width(if (active) 20.dp else 10.dp)
                            .clip(CircleShape)
                            .clickable { onSelectCity(city.location) }
                            .testTag("city_dot_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(5.dp)
                                .width(if (active) 16.dp else 5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) theme.inkPrimary
                                    else theme.inkPrimary.copy(alpha = 0.36f)
                                )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}
