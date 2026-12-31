package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.LightPhase
import com.example.domain.model.MinutelyRainPoint
import com.example.domain.model.SolarMoment
import com.example.domain.model.TemperatureUnit
import com.example.ui.theme.EditorialFont
import com.example.ui.theme.InterFont
import kotlin.math.PI
import kotlin.math.sin

/**
 * ATMOS Signature Horizon Crest.
 * Gently curves from the open painted sky into the continuous editorial journal sheet below,
 * creating the app's unmistakable two-realm "sky + almanac" silhouette.
 */
@Composable
fun AtmosHorizonWaveEdge(
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val fillTop = palette.skyTop.copy(alpha = 0.80f)
    val rimColor = palette.accent.copy(alpha = 0.40f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val w = size.width
        val h = size.height
        val crestY = h * 0.14f
        val sideY = h * 0.88f

        val wavePath = Path().apply {
            moveTo(0f, sideY)
            cubicTo(
                w * 0.24f, sideY,
                w * 0.34f, crestY,
                w * 0.56f, crestY
            )
            cubicTo(
                w * 0.78f, crestY,
                w * 0.88f, sideY * 0.72f,
                w, sideY * 0.54f
            )
        }

        val fillPath = Path().apply {
            addPath(wavePath)
            lineTo(w, h + 2f)
            lineTo(0f, h + 2f)
            close()
        }

        drawPath(path = fillPath, color = fillTop)

        drawPath(
            path = wavePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    rimColor.copy(alpha = 0.55f),
                    palette.textPrimary.copy(alpha = 0.34f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Hairline divider rule used throughout the ATMOS editorial journal instead of boxed cards.
 */
@Composable
fun AtmosJournalRule(
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.6.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        palette.textPrimary.copy(alpha = 0.22f),
                        palette.textPrimary.copy(alpha = 0.12f),
                        Color.Transparent
                    )
                )
            )
    )
}

/**
 * Title-case editorial serif section heading — ATMOS's quiet voice.
 * Replaces uppercase icon-badge headers.
 */
@Composable
fun AtmosSectionHeading(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = EditorialFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    letterSpacing = (-0.25).sp
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp
                    ),
                    color = palette.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * "O Fio do Tempo" — continuous unbroken silk temperature spline threading behind all 24 hours.
 */
@Composable
fun AtmosHourlySilkRibbon(
    hourly: List<HourlyForecastPoint>,
    selectedIndex: Int?,
    tempUnit: TemperatureUnit,
    palette: AtmosphericPalette,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (hourly.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val slotWidthDp = 62.dp
    val totalWidthDp = slotWidthDp * hourly.size

    val temps = remember(hourly) { hourly.map { it.temperatureC } }
    val minTemp = remember(temps) { temps.minOrNull() ?: 0.0 }
    val maxTemp = remember(temps) { temps.maxOrNull() ?: 1.0 }
    val tempSpan = (maxTemp - minTemp).coerceAtLeast(1.0)
    val accent = palette.accent
    val ivory = palette.textPrimary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
    ) {
        Box(
            modifier = Modifier
                .width(totalWidthDp)
                .height(142.dp)
        ) {
            // Continuous unbroken thermal ribbon drawn across the entire hourly timeline
            Canvas(
                modifier = Modifier
                    .width(totalWidthDp)
                    .height(142.dp)
            ) {
                val n = hourly.size
                if (n < 2) return@Canvas
                val slotW = size.width / n
                val topY = 44.dp.toPx()
                val bottomY = 92.dp.toPx()
                val pts = List(n) { i ->
                    val norm = ((hourly[i].temperatureC - minTemp) / tempSpan).toFloat().coerceIn(0f, 1f)
                    Offset(
                        x = slotW * (i + 0.5f),
                        y = bottomY - norm * (bottomY - topY)
                    )
                }

                val curvePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.size - 1) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val cx = (p0.x + p1.x) * 0.5f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                val areaPath = Path().apply {
                    addPath(curvePath)
                    lineTo(pts.last().x, bottomY + 14.dp.toPx())
                    lineTo(pts.first().x, bottomY + 14.dp.toPx())
                    close()
                }

                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.22f),
                            accent.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        startY = topY,
                        endY = bottomY + 14.dp.toPx()
                    )
                )

                drawPath(
                    path = curvePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            ivory.copy(alpha = 0.85f),
                            accent.copy(alpha = 0.90f),
                            ivory.copy(alpha = 0.65f)
                        )
                    ),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )

                pts.forEachIndexed { idx, pt ->
                    val isSelected = selectedIndex == idx || (selectedIndex == null && idx == 0)
                    if (isSelected) {
                        drawCircle(
                            color = accent.copy(alpha = 0.28f),
                            radius = 10.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = ivory,
                            radius = 4.2.dp.toPx(),
                            center = pt
                        )
                    } else {
                        drawCircle(
                            color = ivory.copy(alpha = 0.52f),
                            radius = 2.4.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            // Clickable hourly columns floating effortlessly over the silk spline
            Row(modifier = Modifier.width(totalWidthDp)) {
                hourly.forEachIndexed { idx, point ->
                    val isNow = idx == 0
                    val isActive = selectedIndex == idx || (selectedIndex == null && isNow)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(slotWidthDp)
                            .height(142.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectIndex(idx)
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isNow) "Agora" else point.hourLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFont,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isActive) ivory else palette.textMuted,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = HumanSummaryGenerator.formatTemperature(point.temperatureC, tempUnit),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = InterFont,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 15.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isActive) ivory else palette.textSecondary,
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        WeatherGlyph(
                            weatherCode = point.weatherCode,
                            isDay = point.isDay,
                            tint = if (isActive) ivory else palette.textSecondary,
                            size = 18.dp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (point.precipitationProbability >= 20) "${point.precipitationProbability}%" else " ",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFont,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * ATMOS original Thermal Meridian Marker (replaces Apple Weather's rainbow capsule pill).
 * Draws a razor-fine week horizon line with a minimal ivory/amber range span and a
 * delicate vertical diamond notch for the live temperature.
 */
@Composable
fun AtmosThermalMeridianBar(
    dayMinC: Double,
    dayMaxC: Double,
    weekMinC: Double,
    weekMaxC: Double,
    palette: AtmosphericPalette,
    currentTempC: Double? = null,
    modifier: Modifier = Modifier
) {
    val span = (weekMaxC - weekMinC).coerceAtLeast(1.0)
    val startF = ((dayMinC - weekMinC) / span).toFloat().coerceIn(0f, 0.94f)
    val endF = ((dayMaxC - weekMinC) / span).toFloat().coerceIn(startF + 0.06f, 1f)
    val currentF = currentTempC?.let {
        ((it - weekMinC) / span).toFloat().coerceIn(startF, endF)
    }

    Canvas(
        modifier = modifier.height(14.dp)
    ) {
        val cy = size.height / 2f
        // Full-week quiet baseline rule
        drawLine(
            color = palette.textPrimary.copy(alpha = 0.16f),
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )

        val sx = startF * size.width
        val ex = endF * size.width

        // Refined warm-mineral day span
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    palette.textPrimary.copy(alpha = 0.56f),
                    palette.accent.copy(alpha = 0.96f)
                ),
                startX = sx,
                endX = ex
            ),
            start = Offset(sx, cy),
            end = Offset(ex, cy),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Subtle terminal tick caps
        val tickHalf = 2.6.dp.toPx()
        drawLine(
            color = palette.textPrimary.copy(alpha = 0.62f),
            start = Offset(sx, cy - tickHalf),
            end = Offset(sx, cy + tickHalf),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = palette.accent,
            start = Offset(ex, cy - tickHalf),
            end = Offset(ex, cy + tickHalf),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )

        if (currentF != null) {
            val nx = (currentF * size.width).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
            val d = 4.2.dp.toPx()
            val diamond = Path().apply {
                moveTo(nx, cy - d)
                lineTo(nx + d * 0.72f, cy)
                lineTo(nx, cy + d)
                lineTo(nx - d * 0.72f, cy)
                close()
            }
            drawPath(path = diamond, color = palette.textPrimary)
        }
    }
}

/**
 * Silky precipitation area wave (replaces Apple's vertical rounded rain bars).
 */
@Composable
fun AtmosRainWaveChart(
    useMinutely: Boolean,
    hourly: List<HourlyForecastPoint>,
    minutelyRain: List<MinutelyRainPoint>,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val levels = remember(useMinutely, hourly, minutelyRain) {
        val count = if (useMinutely) minutelyRain.size else hourly.size
        List(count) { i ->
            val prob = if (useMinutely) minutelyRain[i].precipitationProbability else hourly[i].precipitationProbability
            val mm = if (useMinutely) minutelyRain[i].precipitationMm else hourly[i].precipitationMm
            ((prob / 100f).coerceAtLeast((mm / 4.0).toFloat())).coerceIn(0f, 1f)
        }
    }
    val labels = remember(useMinutely, hourly, minutelyRain) {
        if (useMinutely && minutelyRain.size >= 4) {
            listOf(
                minutelyRain.first().timeLabel,
                minutelyRain[minutelyRain.size / 2].timeLabel,
                minutelyRain.last().timeLabel
            )
        } else if (hourly.size >= 3) {
            listOf(
                "Agora",
                hourly[hourly.size / 2].hourLabel,
                hourly.last().hourLabel
            )
        } else emptyList()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (levels.size < 2) return@Canvas
            val w = size.width
            val h = size.height
            val baseY = h - 4.dp.toPx()
            val maxPeak = h - 10.dp.toPx()
            val stepX = w / (levels.size - 1)

            // Quiet dashed 50% horizon guide
            val midGuideY = baseY - maxPeak * 0.5f
            drawLine(
                color = palette.textPrimary.copy(alpha = 0.14f),
                start = Offset(0f, midGuideY),
                end = Offset(w, midGuideY),
                strokeWidth = 0.7.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)
            )

            // Baseline rule
            drawLine(
                color = palette.textPrimary.copy(alpha = 0.24f),
                start = Offset(0f, baseY),
                end = Offset(w, baseY),
                strokeWidth = 0.8.dp.toPx()
            )

            val pts = levels.mapIndexed { i, lvl ->
                val y = baseY - lvl * maxPeak
                Offset(i * stepX, y)
            }
            val wave = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val cx = (p0.x + p1.x) * 0.5f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
            val fill = Path().apply {
                addPath(wave)
                lineTo(w, baseY)
                lineTo(0f, baseY)
                close()
            }
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.34f),
                        palette.accent.copy(alpha = 0.06f)
                    ),
                    startY = 0f,
                    endY = baseY
                )
            )
            drawPath(
                path = wave,
                color = palette.accent.copy(alpha = 0.90f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Tiny time-axis notch ticks
            listOf(0f, 0.5f, 1f).forEach { f ->
                val tx = f * w
                drawLine(
                    color = palette.textPrimary.copy(alpha = 0.32f),
                    start = Offset(tx, baseY),
                    end = Offset(tx, baseY + 3.dp.toPx()),
                    strokeWidth = 0.9.dp.toPx()
                )
            }
        }
        if (labels.size == 3) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                labels.forEach { l ->
                    Text(
                        text = l,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFont,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}

/**
 * Full-width daylight & twilight horizon arc inside the journal — ATMOS's poetic timekeeper.
 */
@Composable
fun AtmosHorizonSolarBand(
    solarMoment: SolarMoment,
    countdownLabel: String,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val animProgress by animateFloatAsState(
        targetValue = solarMoment.progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "solarBandProg"
    )
    val beadTint = when (solarMoment.phase) {
        LightPhase.DAWN -> Color(0xFFF3C6A5)
        LightPhase.GOLDEN_HOUR -> Color(0xFFF3CE8B)
        LightPhase.DUSK -> Color(0xFFE3B9AD)
        LightPhase.NIGHT -> Color(0xFFD6E0EA)
        LightPhase.DAY -> Color(0xFFF7E4BC)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "Caminho da luz",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                ),
                color = palette.textPrimary
            )
            Text(
                text = countdownLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.accent
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
        ) {
            val padX = 8.dp.toPx()
            val spanW = (size.width - padX * 2f).coerceAtLeast(1f)
            val horizonY = size.height * 0.80f
            val peakH = size.height * 0.62f
            val steps = 48

            val arc = Path()
            for (i in 0..steps) {
                val f = i.toFloat() / steps
                val x = padX + f * spanW
                val y = horizonY - sin(f * PI).toFloat() * peakH
                if (i == 0) arc.moveTo(x, y) else arc.lineTo(x, y)
            }
            drawPath(
                path = arc,
                color = palette.textPrimary.copy(alpha = 0.22f),
                style = Stroke(
                    width = 1.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
                )
            )
            drawLine(
                color = palette.textPrimary.copy(alpha = 0.20f),
                start = Offset(0f, horizonY),
                end = Offset(size.width, horizonY),
                strokeWidth = 0.7.dp.toPx()
            )

            val elapsedCount = (steps * animProgress).toInt().coerceAtLeast(1)
            val elapsed = Path()
            for (i in 0..elapsedCount) {
                val f = (i.toFloat() / steps).coerceAtMost(animProgress)
                val x = padX + f * spanW
                val y = horizonY - sin(f * PI).toFloat() * peakH
                if (i == 0) elapsed.moveTo(x, y) else elapsed.lineTo(x, y)
            }
            drawPath(
                path = elapsed,
                brush = Brush.horizontalGradient(
                    colors = listOf(beadTint.copy(alpha = 0.25f), beadTint.copy(alpha = 0.90f))
                ),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            )

            val bx = padX + animProgress * spanW
            val by = horizonY - sin(animProgress * PI).toFloat() * peakH
            drawCircle(color = beadTint.copy(alpha = 0.26f), radius = 11.dp.toPx(), center = Offset(bx, by))
            drawCircle(color = Color(0xFFFAF7F2), radius = 3.8.dp.toPx(), center = Offset(bx, by))

            drawCircle(color = palette.textPrimary.copy(alpha = 0.48f), radius = 2.dp.toPx(), center = Offset(padX, horizonY))
            drawCircle(color = palette.textPrimary.copy(alpha = 0.48f), radius = 2.dp.toPx(), center = Offset(padX + spanW, horizonY))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Nascer  ${solarMoment.sunriseLabel ?: "--:--"}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFont,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textMuted
            )
            Text(
                text = solarMoment.eyebrowLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = "Pôr  ${solarMoment.sunsetLabel ?: "--:--"}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFont,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textMuted
            )
        }
    }
}

/**
 * Editorial crosshair 2-column ledger row — replaces Apple Weather's rounded square bento grid.
 */
@Composable
fun AtmosLedgerRow(
    palette: AtmosphericPalette,
    left: @Composable RowScope.() -> Unit,
    right: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp, top = 16.dp, bottom = 16.dp),
            content = left
        )
        Box(
            modifier = Modifier
                .width(0.6.dp)
                .fillMaxHeight()
                .padding(vertical = 12.dp)
                .background(palette.textPrimary.copy(alpha = 0.14f))
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, top = 16.dp, bottom = 16.dp),
            content = right
        )
    }
}

/**
 * Print-almanac notched linear scale ruler (used for UV Index and Air Quality).
 */
@Composable
fun AtmosNotchedRuler(
    fraction: Float,
    accentColors: List<Color>,
    palette: AtmosphericPalette,
    ticks: Int = 20,
    modifier: Modifier = Modifier
) {
    val animFrac by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 200f),
        label = "notchedRuler"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val w = size.width
        val baseY = size.height - 4.dp.toPx()
        val brush = Brush.horizontalGradient(colors = accentColors, startX = 0f, endX = w)
        drawLine(
            brush = brush,
            start = Offset(0f, baseY),
            end = Offset(w, baseY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        for (i in 0..ticks) {
            val f = i.toFloat() / ticks
            val x = f * w
            val major = i % 5 == 0
            val th = if (major) 7.dp.toPx() else 3.5.dp.toPx()
            drawLine(
                color = palette.textPrimary.copy(alpha = if (major) 0.42f else 0.18f),
                start = Offset(x, baseY - th - 2.dp.toPx()),
                end = Offset(x, baseY - 2.dp.toPx()),
                strokeWidth = 0.9.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        val nx = (animFrac * w).coerceIn(3.dp.toPx(), w - 3.dp.toPx())
        drawLine(
            color = palette.textPrimary,
            start = Offset(nx, 2.dp.toPx()),
            end = Offset(nx, baseY + 2.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = palette.textPrimary,
            radius = 3.dp.toPx(),
            center = Offset(nx, 2.dp.toPx())
        )
    }
}

/**
 * Compact geometric wind bearing vector arrow (replaces Apple's heavy compass dial).
 */
@Composable
fun AtmosWindVectorGlyph(
    directionDeg: Int,
    palette: AtmosphericPalette,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val animDeg by animateFloatAsState(
        targetValue = directionDeg.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 140f),
        label = "windVecDeg"
    )
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(
            color = palette.textPrimary.copy(alpha = 0.24f),
            radius = r - 1.dp.toPx(),
            center = c,
            style = Stroke(width = 0.9.dp.toPx())
        )
        drawLine(
            color = palette.textPrimary.copy(alpha = 0.40f),
            start = Offset(c.x, c.y - r + 1.dp.toPx()),
            end = Offset(c.x, c.y - r + 4.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        rotate(degrees = animDeg, pivot = c) {
            val arrow = Path().apply {
                moveTo(c.x, c.y - r * 0.68f)
                lineTo(c.x + r * 0.28f, c.y + r * 0.44f)
                lineTo(c.x, c.y + r * 0.20f)
                lineTo(c.x - r * 0.28f, c.y + r * 0.44f)
                close()
            }
            drawPath(path = arrow, color = palette.accent)
        }
    }
}

/**
 * Minimal horizontal barometric pressure trend line (falling, steady, or rising).
 */
@Composable
fun AtmosPressureTrendSpark(
    trendHpa3h: Double?,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val slope = ((trendHpa3h ?: 0.0) / 4.0).toFloat().coerceIn(-1f, 1f)
    Canvas(
        modifier = modifier
            .width(38.dp)
            .height(22.dp)
    ) {
        val midY = size.height / 2f
        val startY = midY + slope * 6.dp.toPx()
        val endY = midY - slope * 6.dp.toPx()
        drawLine(
            color = palette.textPrimary.copy(alpha = 0.16f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 0.7.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 4f), 0f)
        )
        val p = Path().apply {
            moveTo(2.dp.toPx(), startY)
            cubicTo(
                size.width * 0.35f, startY,
                size.width * 0.65f, endY,
                size.width - 4.dp.toPx(), endY
            )
        }
        drawPath(
            path = p,
            color = palette.accent,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
        drawCircle(
            color = palette.textPrimary,
            radius = 2.6.dp.toPx(),
            center = Offset(size.width - 4.dp.toPx(), endY)
        )
    }
}
