package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.repository.AppUpdateInfo
import com.example.domain.model.CitySummary
import com.example.domain.model.ConfidenceLevel
import com.example.domain.model.ForecastConfidence
import com.example.domain.model.TemperatureUnit
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosAlertCoral
import com.example.ui.theme.AtmosSafeMint
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CityPagerDots(
    savedCities: List<CitySummary>,
    activeLocationId: String?,
    palette: AtmosphericPalette,
    onSelectCity: (CitySummary) -> Unit,
    modifier: Modifier = Modifier
) {
    if (savedCities.size <= 1) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("city_pager_dots"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        savedCities.take(8).forEach { city ->
            val isActive = city.location.id == activeLocationId
            val width by animateDpAsState(
                targetValue = if (isActive) 18.dp else 6.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                label = "dotWidth"
            )
            val color by animateColorAsState(
                targetValue = if (isActive) palette.accent else palette.divider,
                animationSpec = tween(220),
                label = "dotColor"
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onSelectCity(city) }
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
    }
}

@Composable
fun YesterdayComparisonPill(
    todayMaxC: Double,
    yesterdayMaxC: Double,
    unit: TemperatureUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val diffC = todayMaxC - yesterdayMaxC
    val diffValue = if (unit == TemperatureUnit.FAHRENHEIT) (diffC * 9.0 / 5.0).roundToInt() else diffC.roundToInt()
    val unitSuffix = if (unit == TemperatureUnit.FAHRENHEIT) "°F" else "°"

    val (icon, label, tint) = when {
        diffValue >= 1 -> Triple(
            Icons.Rounded.ArrowUpward,
            "$diffValue$unitSuffix mais quente que ontem",
            Color(0xFFFFB97A)
        )
        diffValue <= -1 -> Triple(
            Icons.Rounded.ArrowDownward,
            "${abs(diffValue)}$unitSuffix mais fresco que ontem",
            palette.accent
        )
        else -> Triple(
            Icons.Rounded.Remove,
            "Máxima igual à de ontem",
            palette.textSecondary
        )
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(palette.cardBgAlt)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("yesterday_comparison_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.textSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun TodaySkeletonLoading(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "todayShimmer")
    val shimmerOffset by if (!reducedMotion) {
        transition.animateFloat(
            initialValue = -300f,
            targetValue = 900f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmerX"
        )
    } else {
        transition.animateFloat(
            initialValue = 200f,
            targetValue = 200f,
            animationSpec = infiniteRepeatable(tween(2000)),
            label = "staticShimmer"
        )
    }

    val brush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.20f),
            Color.White.copy(alpha = 0.08f)
        ),
        start = Offset(shimmerOffset - 220f, 0f),
        end = Offset(shimmerOffset + 220f, 160f)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 34.dp)
            .testTag("today_loading_skeleton"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ShimmerBlock(width = 120.dp, height = 18.dp, brush = brush)
        Spacer(modifier = Modifier.height(14.dp))
        ShimmerBlock(width = 164.dp, height = 82.dp, brush = brush, cornerRadius = 28.dp)
        Spacer(modifier = Modifier.height(14.dp))
        ShimmerBlock(width = 210.dp, height = 16.dp, brush = brush)
        Spacer(modifier = Modifier.height(12.dp))
        ShimmerBlock(width = 260.dp, height = 28.dp, brush = brush, cornerRadius = 14.dp)

        Spacer(modifier = Modifier.height(34.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(brush)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(124.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(brush)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(124.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(brush)
            )
        }
    }
}

@Composable
private fun ShimmerBlock(
    width: Dp,
    height: Dp,
    brush: Brush,
    cornerRadius: Dp = 10.dp
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

@Composable
fun DiscreetUpdateBanner(
    info: AppUpdateInfo,
    palette: AtmosphericPalette,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0B2545).copy(alpha = 0.52f))
            .border(0.7.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenDetails)
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .testTag("discreet_update_banner"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = com.example.ui.theme.AtmosAlertAmber,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Nova versão ${info.latestVersion} disponível",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "Baixar",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = com.example.ui.theme.AtmosAlertAmber,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("dismiss_update_banner_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dispensar aviso de atualização",
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun SolidarityEmergencyBanner(
    palette: AtmosphericPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.cardBgAlt)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("solidarity_emergency_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.VolunteerActivism,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Emergências climáticas · Canais oficiais de apoio e doações",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = palette.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ForecastConfidencePill(
    confidence: ForecastConfidence,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val (dotColor, label) = when (confidence.level) {
        ConfidenceLevel.HIGH -> AtmosSafeMint to "Alta precisão · ${confidence.scorePercent}%"
        ConfidenceLevel.MEDIUM -> AtmosAlertAmber to "Precisão média · ${confidence.scorePercent}%"
        ConfidenceLevel.LOW -> AtmosAlertCoral to "Instável · ${confidence.scorePercent}%"
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(palette.cardBgAlt)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("forecast_confidence_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}
