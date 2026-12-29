package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AppleWeatherCard(
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    reducedMotion: Boolean = false,
    showRimFx: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && !reducedMotion) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 440f),
        label = "awCardScale"
    )
    val haptic = LocalHapticFeedback.current
    val bgBrush = remember(palette) {
        Brush.verticalGradient(
            colors = listOf(
                palette.cardBg.copy(alpha = (palette.cardBg.alpha * 1.12f).coerceAtMost(0.65f)),
                palette.cardBg
            )
        )
    }
    val borderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                if (onClick != null) {
                    scaleX = scale
                    scaleY = scale
                }
            }
            .clip(shape)
            .background(bgBrush)
            .border(width = 0.7.dp, brush = borderBrush, shape = shape)
            .let { m ->
                if (onClick != null) {
                    m.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(
                            color = Color.White.copy(alpha = 0.14f)
                        )
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                } else m
            }
    ) {
        if (showRimFx) {
            WeatherGlassRimOverlay(
                seed = 23,
                modifier = Modifier
                    .matchParentSize()
                    .align(Alignment.TopCenter)
            )
        }
        Box(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun AppleSectionHeader(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.62f),
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label.uppercase(Locale("pt", "BR")),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            ),
            color = Color.White.copy(alpha = 0.62f),
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Iconic Apple Weather thermal spectrum temperature range capsule for daily rows.
 */
@Composable
fun AppleTempRangeBar(
    dayMinC: Double,
    dayMaxC: Double,
    weekMinC: Double,
    weekMaxC: Double,
    currentTempC: Double? = null,
    modifier: Modifier = Modifier
) {
    val weekSpan = (weekMaxC - weekMinC).coerceAtLeast(1.0)
    val startFrac = ((dayMinC - weekMinC) / weekSpan).toFloat().coerceIn(0f, 0.94f)
    val endFrac = ((dayMaxC - weekMinC) / weekSpan).toFloat().coerceIn(startFrac + 0.06f, 1f)
    val currentFrac = currentTempC?.let {
        ((it - weekMinC) / weekSpan).toFloat().coerceIn(startFrac, endFrac)
    }

    Box(
        modifier = modifier
            .height(10.dp)
            .drawWithCache {
                val trackH = 4.5.dp.toPx()
                val cy = size.height / 2f
                val top = cy - trackH / 2f
                val cr = CornerRadius(trackH / 2f, trackH / 2f)
                val gradient = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF56CCF2),
                        Color(0xFF6CE5B1),
                        Color(0xFFFFD84D),
                        Color(0xFFFF9636)
                    ),
                    startX = 0f,
                    endX = size.width
                )
                val segStart = startFrac * size.width
                val segWidth = ((endFrac - startFrac) * size.width).coerceAtLeast(trackH * 2f)
                val clampedStart = segStart.coerceAtMost((size.width - segWidth).coerceAtLeast(0f))
                val dotOuterR = 5.dp.toPx()
                val dotInnerR = 3.2.dp.toPx()

                onDrawBehind {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.18f),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, trackH),
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        brush = gradient,
                        topLeft = Offset(clampedStart, top),
                        size = Size(segWidth, trackH),
                        cornerRadius = cr
                    )
                    if (currentFrac != null) {
                        val dotX = (currentFrac * size.width).coerceIn(dotOuterR, size.width - dotOuterR)
                        drawCircle(color = Color(0xFF1B3552), radius = dotOuterR, center = Offset(dotX, cy))
                        drawCircle(color = Color.White, radius = dotInnerR, center = Offset(dotX, cy))
                    }
                }
            }
    )
}

@Composable
fun AppleSpectrumSlider(
    fraction: Float,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    val animatedFrac = animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(600),
        label = "spectrumDot"
    )
    Box(
        modifier = modifier
            .height(10.dp)
            .drawWithCache {
                val trackH = 4.5.dp.toPx()
                val cy = size.height / 2f
                val top = cy - trackH / 2f
                val cr = CornerRadius(trackH / 2f, trackH / 2f)
                val brush = Brush.horizontalGradient(colors = colors, startX = 0f, endX = size.width)
                val dotOuterR = 5.dp.toPx()
                val dotInnerR = 3.2.dp.toPx()
                onDrawBehind {
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(0f, top),
                        size = Size(size.width, trackH),
                        cornerRadius = cr
                    )
                    val dotX = (animatedFrac.value * size.width).coerceIn(dotOuterR, size.width - dotOuterR)
                    drawCircle(color = Color(0xFF0E2238), radius = dotOuterR, center = Offset(dotX, cy))
                    drawCircle(color = Color.White, radius = dotInnerR, center = Offset(dotX, cy))
                }
            }
    )
}

/**
 * Iconic Apple Weather sine-wave sunrise/sunset horizon curve.
 * Pre-caches curves via drawWithCache and reads the shared clock strictly inside draw scope
 * — zero recompositions and zero per-frame Path/Brush allocations.
 */
@Composable
fun AppleSunArcGraph(
    progress: Float,
    isDay: Boolean,
    modifier: Modifier = Modifier
) {
    val animated = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "sunArcProg"
    )
    val atmosphere = LocalWeatherAtmosphere.current
    val sharedClock = atmosphere.sharedClock

    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.62f
            val amp = h * 0.42f

            val fullPath = Path()
            val steps = 40
            for (i in 0..steps) {
                val f = i.toFloat() / steps
                val x = f * w
                val y = horizonY + sin((f * 2.0 * PI) + PI * 0.5).toFloat() * amp
                if (i == 0) fullPath.moveTo(x, y) else fullPath.lineTo(x, y)
            }
            val dashStroke = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            val dayPath = Path()
            val dStart = 0.25f
            val dEnd = 0.75f
            for (i in 0..24) {
                val f = dStart + (i.toFloat() / 24f) * (dEnd - dStart)
                val x = f * w
                val y = horizonY + sin((f * 2.0 * PI) + PI * 0.5).toFloat() * amp
                if (i == 0) dayPath.moveTo(x, y) else dayPath.lineTo(x, y)
            }
            val dayStroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            val baseDotR = 4.4.dp.toPx()
            val auraBaseR = 11.dp.toPx()

            onDrawBehind {
                drawPath(path = fullPath, color = Color.White.copy(alpha = 0.28f), style = dashStroke)
                drawPath(path = dayPath, color = Color.White.copy(alpha = 0.85f), style = dayStroke)
                drawLine(
                    color = Color.White.copy(alpha = 0.45f),
                    start = Offset(0f, horizonY),
                    end = Offset(w, horizonY),
                    strokeWidth = 1.dp.toPx()
                )

                val dotF = if (isDay) dStart + animated.value * (dEnd - dStart) else 0.12f
                val dotX = dotF * w
                val dotY = horizonY + sin((dotF * 2.0 * PI) + PI * 0.5).toFloat() * amp
                if (isDay) {
                    val t = sharedClock?.value ?: 0f
                    val pulse = 1.0f + 0.18f * sin(t * 2.2f)
                    drawCircle(
                        color = Color(0xFFFFDC85).copy(alpha = 0.20f),
                        radius = auraBaseR * pulse,
                        center = Offset(dotX, dotY)
                    )
                    drawCircle(
                        color = Color(0xFFFFF5BD).copy(alpha = 0.36f),
                        radius = auraBaseR * 0.62f * pulse,
                        center = Offset(dotX, dotY)
                    )
                }
                drawCircle(
                    color = if (isDay) Color.White else Color.White.copy(alpha = 0.78f),
                    radius = baseDotR,
                    center = Offset(dotX, dotY)
                )
            }
        }
    )
}

/**
 * Full Apple Weather circular wind compass dial with centered speed readout.
 * Pre-caches dial geometry and arrow Path; reads the shared clock strictly inside draw scope
 * so it causes zero recompositions.
 */
@Composable
fun AppleCompassDial(
    degrees: Int,
    speedText: String,
    unitLabel: String,
    size: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val animatedDeg = animateFloatAsState(
        targetValue = degrees.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 140f),
        label = "awCompassDeg"
    )
    val atmosphere = LocalWeatherAtmosphere.current
    val sharedClock = atmosphere.sharedClock

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .drawWithCache {
                    val r = this.size.minDimension / 2f
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val tickOuter = r - 3.dp.toPx()
                    val majorLen = 6.dp.toPx()
                    val minorLen = 3.dp.toPx()
                    val majorStroke = 1.5.dp.toPx()
                    val minorStroke = 0.9.dp.toPx()
                    val majorColor = Color.White.copy(alpha = 0.78f)
                    val minorColor = Color.White.copy(alpha = 0.25f)

                    val majorStarts = ArrayList<Offset>(4)
                    val majorEnds = ArrayList<Offset>(4)
                    val minorStarts = ArrayList<Offset>(32)
                    val minorEnds = ArrayList<Offset>(32)

                    for (i in 0 until 36) {
                        val angle = (i * 10.0) * PI / 180.0
                        val c = cos(angle).toFloat()
                        val s = sin(angle).toFloat()
                        val isMajor = i % 9 == 0
                        val inner = if (isMajor) tickOuter - majorLen else tickOuter - minorLen
                        val st = Offset(center.x + inner * c, center.y + inner * s)
                        val en = Offset(center.x + tickOuter * c, center.y + tickOuter * s)
                        if (isMajor) {
                            majorStarts.add(st); majorEnds.add(en)
                        } else {
                            minorStarts.add(st); minorEnds.add(en)
                        }
                    }

                    val tip = Path().apply {
                        moveTo(center.x, center.y - r + 2.dp.toPx())
                        lineTo(center.x + 4.dp.toPx(), center.y - r + 10.dp.toPx())
                        lineTo(center.x - 4.dp.toPx(), center.y - r + 10.dp.toPx())
                        close()
                    }
                    val tailCenter = Offset(center.x, center.y + r - 5.dp.toPx())
                    val tailR = 2.6.dp.toPx()

                    onDrawBehind {
                        for (i in minorStarts.indices) {
                            drawLine(minorColor, minorStarts[i], minorEnds[i], minorStroke, StrokeCap.Round)
                        }
                        for (i in majorStarts.indices) {
                            drawLine(majorColor, majorStarts[i], majorEnds[i], majorStroke, StrokeCap.Round)
                        }
                        val t = sharedClock?.value ?: 0f
                        val gustJitter = if (atmosphere.enableRimFx && !atmosphere.reducedMotion) {
                            sin(t * 2.1f) * 3.2f
                        } else 0f
                        rotate(degrees = animatedDeg.value + gustJitter, pivot = center) {
                            drawPath(tip, color = Color.White)
                            drawCircle(color = Color.White.copy(alpha = 0.85f), radius = tailR, center = tailCenter)
                        }
                    }
                }
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = speedText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = unitLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1
            )
        }
    }
}

/**
 * Classic Apple Weather semicircular barometric pressure gauge.
 */
@Composable
fun ApplePressureGauge(
    pressureHpa: Double,
    valueText: String,
    unitText: String,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val norm = ((pressureHpa - 980.0) / 60.0).toFloat().coerceIn(0f, 1f)
    val animatedNorm = animateFloatAsState(
        targetValue = norm,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 120f),
        label = "awPressure"
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val r = this.size.minDimension / 2f - 4.dp.toPx()
            val center = Offset(this.size.width / 2f, this.size.height / 2f + 2.dp.toPx())
            val startDeg = 135f
            val sweep = 270f
            val tickCount = 24
            for (i in 0..tickCount) {
                val deg = startDeg + (i.toFloat() / tickCount) * sweep
                val rad = deg * PI / 180.0
                val inner = r - 6.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = if (i % 6 == 0) 0.72f else 0.25f),
                    start = Offset(center.x + inner * cos(rad).toFloat(), center.y + inner * sin(rad).toFloat()),
                    end = Offset(center.x + r * cos(rad).toFloat(), center.y + r * sin(rad).toFloat()),
                    strokeWidth = if (i % 6 == 0) 1.6.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            val needleDeg = startDeg + animatedNorm.value * sweep
            val nRad = needleDeg * PI / 180.0
            drawLine(
                color = Color.White,
                start = Offset(center.x + (r - 11.dp.toPx()) * cos(nRad).toFloat(), center.y + (r - 11.dp.toPx()) * sin(nRad).toFloat()),
                end = Offset(center.x + (r + 1.dp.toPx()) * cos(nRad).toFloat(), center.y + (r + 1.dp.toPx()) * sin(nRad).toFloat()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 6.dp)) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = unitText,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1
            )
        }
    }
}
