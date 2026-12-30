package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.security.WeatherSecurityValidator
import com.example.domain.model.ConfidenceLevel
import com.example.domain.model.DailyForecastPoint
import com.example.domain.model.ForecastConfidence
import com.example.domain.model.ForecastUiState
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WindUnit
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.WeatherGlyph
import com.example.ui.components.isMotionConstrained
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosAlertCoral
import com.example.ui.theme.AtmosSafeMint
import kotlin.math.roundToInt

private enum class MultiDayViewMode(val label: String) {
    LINE("Linha"),
    LIST("Lista")
}

@Composable
fun ForecastScreen(
    uiState: ForecastUiState,
    preferences: UserPreferences,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier,
    onOpenRadar: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var expandedIndex by remember { mutableIntStateOf(0) }
    var viewMode by remember { mutableStateOf(MultiDayViewMode.LINE) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Previsão & Chuva",
            style = MaterialTheme.typography.displayMedium,
            color = palette.textPrimary,
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
        )

        if (uiState !is ForecastUiState.Success) {
            Spacer(modifier = Modifier.height(24.dp))
            LiquidGlassCard(
                palette = palette,
                reducedMotion = preferences.reducedMotion,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Escolha uma cidade para ver a previsão dos próximos 7 dias.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary
                )
            }
            return
        }

        val snapshot = uiState.snapshot
        val weekMin = remember(snapshot.daily) { snapshot.daily.minOfOrNull { it.tempMinC } ?: 0.0 }
        val weekMax = remember(snapshot.daily) { snapshot.daily.maxOfOrNull { it.tempMaxC } ?: 30.0 }
        val radarSafeUrl = remember(snapshot.location) {
            val raw = "https://www.windy.com/?${snapshot.location.latitude},${snapshot.location.longitude},8"
            WeatherSecurityValidator.validateExternalHttpsUrl(raw, radarOnly = true)
        }

        Text(
            text = snapshot.location.displayTitle,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textSecondary,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        LazyColumn(
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "temp_curve") {
                InteractiveTemperatureCurveCard(
                    hourly = snapshot.hourly.take(24),
                    tempUnit = preferences.temperatureUnit,
                    windUnit = preferences.windUnit,
                    reducedMotion = preferences.reducedMotion,
                    palette = palette
                )
            }

            snapshot.confidence?.let { confidence ->
                item(key = "confidence_card") {
                    ForecastConfidenceCard(
                        confidence = confidence,
                        modelLabel = snapshot.modelLabel,
                        tempUnit = preferences.temperatureUnit,
                        reducedMotion = preferences.reducedMotion,
                        palette = palette
                    )
                }
            }

            item(key = "best_window") {
                val bestWindow = remember(snapshot.hourly, preferences.temperatureUnit) {
                    computeBestOutdoorWindow(snapshot.hourly.take(18), preferences.temperatureUnit)
                }
                if (bestWindow != null) {
                    LiquidGlassCard(
                        palette = palette,
                        reducedMotion = preferences.reducedMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("best_outdoor_window_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(AtmosSafeMint.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbSunny,
                                    contentDescription = null,
                                    tint = AtmosSafeMint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Melhor hora para sair",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textMuted
                                )
                                Text(
                                    text = bestWindow.first,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = bestWindow.second,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            item(key = "precip_trend") {
                PrecipitationVolumeCard(
                    hourly = snapshot.hourly.take(24),
                    reducedMotion = preferences.reducedMotion,
                    palette = palette,
                    radarUrl = radarSafeUrl,
                    onOpenLiveRadar = onOpenRadar,
                    onOpenExternalRadar = { safeUrl ->
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    }
                )
            }

            item(key = "daily_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Próximos 7 dias",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textSecondary
                        )
                    }

                    SegmentedModeToggle(
                        selectedMode = viewMode,
                        palette = palette,
                        onSelectMode = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewMode = it
                        }
                    )
                }
            }

            if (viewMode == MultiDayViewMode.LINE) {
                item(key = "daily_line_chart") {
                    AnimatedContent(
                        targetState = snapshot.daily,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        label = "multiDayChart"
                    ) { dailyList ->
                        MultiDayLineChartCard(
                            daily = dailyList,
                            tempUnit = preferences.temperatureUnit,
                            reducedMotion = preferences.reducedMotion,
                            palette = palette
                        )
                    }
                }
            } else {
                itemsIndexed(
                    snapshot.daily,
                    key = { index, d -> "${d.isoDate}_$index" }
                ) { index, day ->
                    DailyForecastRowCard(
                        day = day,
                        weekMin = weekMin,
                        weekMax = weekMax,
                        tempUnit = preferences.temperatureUnit,
                        windUnit = preferences.windUnit,
                        isExpanded = expandedIndex == index,
                        reducedMotion = preferences.reducedMotion,
                        palette = palette,
                        onToggle = {
                            expandedIndex = if (expandedIndex == index) -1 else index
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedModeToggle(
    selectedMode: MultiDayViewMode,
    palette: AtmosphericPalette,
    onSelectMode: (MultiDayViewMode) -> Unit
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .width(136.dp)
            .height(48.dp)
            .padding(vertical = 6.dp)
            .clip(CircleShape)
            .background(palette.cardBgAlt)
            .padding(3.dp)
            .testTag("forecast_mode_toggle")
    ) {
        val slotW = maxWidth / 2
        val targetX = with(density) { (slotW * selectedMode.ordinal).toPx() }
        val offsetPx by animateFloatAsState(
            targetValue = targetX,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
            label = "modeIndicator"
        )

        Box(
            modifier = Modifier
                .width(slotW)
                .height(30.dp)
                .graphicsLayer { translationX = offsetPx }
                .clip(CircleShape)
                .background(palette.accent)
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            MultiDayViewMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectMode(mode) }
                        .testTag("mode_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (selected) palette.onAccent else palette.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiDayLineChartCard(
    daily: List<DailyForecastPoint>,
    tempUnit: TemperatureUnit,
    reducedMotion: Boolean,
    palette: AtmosphericPalette
) {
    if (daily.isEmpty()) return
    val minT = daily.minOf { it.tempMinC }
    val maxT = daily.maxOf { it.tempMaxC }
    val span = (maxT - minT).coerceAtLeast(2.0)

    val highLineColor = Color(0xFFFFC44D)
    val lowLineColor = Color(0xFF7DD3FF)

    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("multi_day_line_chart")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Day labels + icons
            Row(modifier = Modifier.fillMaxWidth()) {
                daily.forEach { day ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (day.dayLabel.equals("Hoje", ignoreCase = true)) "Hoje" else day.dayLabel.take(3),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = day.shortDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        WeatherGlyph(
                            weatherCode = day.weatherCode,
                            isDay = true,
                            tint = palette.textPrimary,
                            size = 20.dp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Max temperature labels aligned with curve points
            Row(modifier = Modifier.fillMaxWidth()) {
                daily.forEach { day ->
                    Text(
                        text = HumanSummaryGenerator.formatTemperature(day.tempMaxC, tempUnit),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = highLineColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Dual smooth spline curves (Máx & Mín)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                val count = daily.size
                if (count < 2) return@Canvas
                val slotW = size.width / count
                val padY = 12.dp.toPx()
                val usableH = size.height - padY * 2f

                fun pointFor(index: Int, tempC: Double): Offset {
                    val x = index * slotW + slotW / 2f
                    val y = padY + (1f - ((tempC - minT) / span).toFloat()) * usableH
                    return Offset(x, y)
                }

                val highPath = Path()
                val lowPath = Path()
                daily.forEachIndexed { idx, day ->
                    val hp = pointFor(idx, day.tempMaxC)
                    val lp = pointFor(idx, day.tempMinC)
                    if (idx == 0) {
                        highPath.moveTo(hp.x, hp.y)
                        lowPath.moveTo(lp.x, lp.y)
                    } else {
                        val prevH = pointFor(idx - 1, daily[idx - 1].tempMaxC)
                        val prevL = pointFor(idx - 1, daily[idx - 1].tempMinC)
                        val cx = (prevH.x + hp.x) / 2f
                        highPath.cubicTo(cx, prevH.y, cx, hp.y, hp.x, hp.y)
                        lowPath.cubicTo(cx, prevL.y, cx, lp.y, lp.x, lp.y)
                    }
                }

                drawPath(
                    path = highPath,
                    color = highLineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = lowPath,
                    color = lowLineColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )

                daily.forEachIndexed { idx, day ->
                    val hp = pointFor(idx, day.tempMaxC)
                    val lp = pointFor(idx, day.tempMinC)
                    drawCircle(color = highLineColor.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = hp)
                    drawCircle(color = highLineColor, radius = 3.2.dp.toPx(), center = hp)
                    drawCircle(color = lowLineColor.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = lp)
                    drawCircle(color = lowLineColor, radius = 3.2.dp.toPx(), center = lp)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Min temperature labels
            Row(modifier = Modifier.fillMaxWidth()) {
                daily.forEach { day ->
                    Text(
                        text = HumanSummaryGenerator.formatTemperature(day.tempMinC, tempUnit),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = lowLineColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Rain chance indicator per day
            Row(modifier = Modifier.fillMaxWidth()) {
                daily.forEach { day ->
                    val prob = day.precipitationProbabilityMax
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (prob >= 20) {
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "$prob%",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted.copy(alpha = 0.55f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(highLineColor))
                Spacer(modifier = Modifier.width(5.dp))
                Text(text = "Máxima", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Spacer(modifier = Modifier.width(16.dp))
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(lowLineColor))
                Spacer(modifier = Modifier.width(5.dp))
                Text(text = "Mínima", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
        }
    }
}

@Composable
private fun InteractiveTemperatureCurveCard(
    hourly: List<HourlyForecastPoint>,
    tempUnit: TemperatureUnit,
    windUnit: WindUnit,
    reducedMotion: Boolean,
    palette: AtmosphericPalette
) {
    if (hourly.size < 4) return
    val context = LocalContext.current
    val motionAllowed = remember(reducedMotion, context) {
        !reducedMotion && !isMotionConstrained(context)
    }
    var selectedIdx by remember(hourly) { mutableIntStateOf(0) }
    val drawReveal = remember(hourly) { Animatable(if (motionAllowed) 0f else 1f) }
    LaunchedEffect(hourly, motionAllowed) {
        if (!motionAllowed) {
            drawReveal.snapTo(1f)
            return@LaunchedEffect
        }
        drawReveal.snapTo(0f)
        drawReveal.animateTo(1f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
    }

    val minT = hourly.minOf { it.temperatureC }
    val maxT = hourly.maxOf { it.temperatureC }
    val range = (maxT - minT).coerceAtLeast(1.0)
    val safeSelectedIdx = selectedIdx.coerceIn(0, hourly.lastIndex)
    val selected = hourly[safeSelectedIdx]

    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("interactive_temp_curve")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Temperatura · 24h",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                    Text(
                        text = "Deslize para explorar",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted.copy(alpha = 0.8f)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${selected.hourLabel} · ${
                            HumanSummaryGenerator.formatTemperature(selected.temperatureC, tempUnit)
                        }",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Chuva ${selected.precipitationProbability}% · ${
                            HumanSummaryGenerator.formatWind(selected.windSpeedKmh, windUnit)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            val accent = palette.accent
            val curveHaptics = LocalHapticFeedback.current

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .pointerInput(hourly) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width.coerceAtLeast(1)) * (hourly.size - 1))
                                .roundToInt()
                                .coerceIn(0, hourly.lastIndex)
                            if (idx != selectedIdx) {
                                curveHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIdx = idx
                            }
                        }
                    }
                    .pointerInput(hourly) {
                        detectHorizontalDragGestures { change, _ ->
                            val idx = ((change.position.x / size.width.coerceAtLeast(1)) * (hourly.size - 1))
                                .roundToInt()
                                .coerceIn(0, hourly.lastIndex)
                            if (idx != selectedIdx) {
                                curveHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIdx = idx
                            }
                        }
                    }
            ) {
                val reveal = drawReveal.value
                val padY = 14.dp.toPx()
                val usableH = size.height - padY * 2f
                val stepX = size.width / (hourly.size - 1).coerceAtLeast(1)

                val linePath = Path()
                val fillPath = Path()
                hourly.forEachIndexed { idx, p ->
                    val x = idx * stepX
                    val y = padY + (1f - ((p.temperatureC - minT) / range).toFloat()) * usableH
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        val prevX = (idx - 1) * stepX
                        val prevY = padY + (1f - ((hourly[idx - 1].temperatureC - minT) / range).toFloat()) * usableH
                        val ctrlX = (prevX + x) / 2f
                        linePath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                        fillPath.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                    }
                }
                fillPath.lineTo(size.width, size.height)
                fillPath.close()

                clipRect(right = size.width * reveal) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = accent,
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                val selX = safeSelectedIdx * stepX
                val selY = padY + (1f - ((selected.temperatureC - minT) / range).toFloat()) * usableH
                if (reveal > 0.2f) {
                    drawLine(
                        color = palette.divider,
                        start = Offset(selX, 0f),
                        end = Offset(selX, size.height),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                    drawCircle(color = accent.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = Offset(selX, selY))
                    drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(selX, selY))
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(0, 6, 12, 18, hourly.lastIndex).distinct().forEach { idx ->
                    val point = hourly.getOrNull(idx)
                    if (point != null) {
                        Text(
                            text = point.hourLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (idx == safeSelectedIdx) palette.textPrimary else palette.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrecipitationVolumeCard(
    hourly: List<HourlyForecastPoint>,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    radarUrl: String?,
    onOpenLiveRadar: (() -> Unit)? = null,
    onOpenExternalRadar: (String) -> Unit
) {
    val context = LocalContext.current
    val motionAllowed = remember(reducedMotion, context) {
        !reducedMotion && !isMotionConstrained(context)
    }
    val grow = remember(hourly) { Animatable(if (motionAllowed) 0f else 1f) }
    LaunchedEffect(hourly, motionAllowed) {
        if (!motionAllowed) {
            grow.snapTo(1f)
            return@LaunchedEffect
        }
        grow.snapTo(0f)
        grow.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
    }

    val total24 = hourly.sumOf { it.precipitationMm }
    val maxHourly = (hourly.maxOfOrNull { it.precipitationMm } ?: 0.0).coerceAtLeast(2.0)

    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("precipitation_chart_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
                        text = "Volume de chuva · 24h",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                }
                Text(
                    text = "Total ${HumanSummaryGenerator.formatPrecipitation(total24)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            val accent = palette.accent
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                if (hourly.isEmpty()) return@Canvas
                val progress = grow.value
                val slot = size.width / hourly.size
                val barW = (slot * 0.60f).coerceAtLeast(3.dp.toPx())
                drawLine(
                    color = palette.divider,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                hourly.forEachIndexed { idx, p ->
                    val x = idx * slot + (slot - barW) / 2f
                    val hFrac = (p.precipitationMm / maxHourly).toFloat().coerceIn(0f, 1f) * progress
                    val barH = if (p.precipitationMm > 0.05) {
                        (size.height * hFrac).coerceAtLeast(4.dp.toPx())
                    } else 2.dp.toPx()
                    drawRoundRect(
                        color = if (p.precipitationMm > 0.05) accent else palette.track,
                        topLeft = Offset(x, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenLiveRadar != null) {
                    TextButton(
                        onClick = onOpenLiveRadar,
                        modifier = Modifier.testTag("open_live_radar_from_forecast")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Radar ao vivo",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (radarUrl != null) {
                    TextButton(
                        onClick = { onOpenExternalRadar(radarUrl) },
                        modifier = Modifier.testTag("open_external_radar_button")
                    ) {
                        Text(
                            text = "Mapa externo",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun computeBestOutdoorWindow(
    hourly: List<HourlyForecastPoint>,
    tempUnit: TemperatureUnit
): Pair<String, String>? {
    if (hourly.size < 2) return null
    val best = hourly.minByOrNull { p ->
        val rainPenalty = p.precipitationProbability * 1.4 + p.precipitationMm * 30.0
        val tempPenalty = kotlin.math.abs(p.temperatureC - 23.0) * 1.8
        val windPenalty = (p.windSpeedKmh - 22.0).coerceAtLeast(0.0) * 1.2
        val nightBonus = if (p.isDay) 0.0 else 4.0
        rainPenalty + tempPenalty + windPenalty + nightBonus
    } ?: return null
    val tempLabel = HumanSummaryGenerator.formatTemperature(best.temperatureC, tempUnit)
    val headline = "${best.hourLabel} · $tempLabel"
    val detail = if (best.precipitationProbability < 20) {
        "Menor chance de chuva (${best.precipitationProbability}%) e temperatura mais confortável."
    } else {
        "Janela mais favorável disponível (${best.precipitationProbability}% de chuva)."
    }
    return headline to detail
}

@Composable
private fun DailyForecastRowCard(
    day: DailyForecastPoint,
    weekMin: Double,
    weekMax: Double,
    tempUnit: TemperatureUnit,
    windUnit: WindUnit,
    isExpanded: Boolean,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    onToggle: () -> Unit
) {
    val span = (weekMax - weekMin).coerceAtLeast(1.0)
    val startFrac = ((day.tempMinC - weekMin) / span).toFloat().coerceIn(0f, 0.92f)
    val endFrac = ((day.tempMaxC - weekMin) / span).toFloat().coerceIn(startFrac + 0.08f, 1f)
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "chevronRot"
    )

    LiquidGlassCard(
        palette = palette,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        reducedMotion = reducedMotion,
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.84f, stiffness = 320f))
            .testTag("daily_forecast_${day.isoDate}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.width(86.dp)) {
                    Text(
                        text = day.dayLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = day.shortDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(44.dp)
                ) {
                    WeatherGlyph(
                        weatherCode = day.weatherCode,
                        isDay = true,
                        tint = palette.textPrimary,
                        size = 22.dp
                    )
                    if (day.precipitationProbabilityMax >= 20) {
                        Text(
                            text = "${day.precipitationProbabilityMax}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = HumanSummaryGenerator.formatTemperature(day.tempMinC, tempUnit),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textMuted,
                    modifier = Modifier.width(34.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(palette.track)
                ) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                        val barStart = startFrac * size.width
                        val barEnd = endFrac * size.width
                        val barWidth = (barEnd - barStart).coerceAtLeast(8.dp.toPx()).coerceAtMost(size.width)
                        val clampedStart = barStart.coerceAtMost((size.width - barWidth).coerceAtLeast(0f))
                        val clampedEnd = (clampedStart + barWidth).coerceAtLeast(clampedStart + 1f)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF5AC8FA),
                                    Color(0xFF7CE8A0),
                                    Color(0xFFFFD60A),
                                    Color(0xFFFF9500)
                                ),
                                startX = clampedStart,
                                endX = clampedEnd
                            ),
                            topLeft = Offset(clampedStart, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = HumanSummaryGenerator.formatTemperature(day.tempMaxC, tempUnit),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.width(34.dp)
                )

                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.cardBgAlt)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${WeatherCodeMapper.toLabel(day.weatherCode, true)} · ${
                            HumanSummaryGenerator.buildDailySummary(day)
                        }",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DailyDetailChip(
                            icon = Icons.Rounded.WaterDrop,
                            text = HumanSummaryGenerator.formatPrecipitation(day.precipitationSumMm),
                            palette = palette
                        )
                        DailyDetailChip(
                            icon = Icons.Rounded.Air,
                            text = HumanSummaryGenerator.formatWind(day.windGustsMaxKmh, windUnit),
                            palette = palette
                        )
                        DailyDetailChip(
                            icon = Icons.Rounded.WbSunny,
                            text = "UV ${day.uvIndexMax.roundToInt()}",
                            palette = palette
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyDetailChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    palette: AtmosphericPalette
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun ForecastConfidenceCard(
    confidence: ForecastConfidence,
    modelLabel: String?,
    tempUnit: TemperatureUnit,
    reducedMotion: Boolean,
    palette: AtmosphericPalette
) {
    val (dotColor, titleText) = when (confidence.level) {
        ConfidenceLevel.HIGH -> AtmosSafeMint to "Confiança alta"
        ConfidenceLevel.MEDIUM -> AtmosAlertAmber to "Confiança média"
        ConfidenceLevel.LOW -> AtmosAlertCoral to "Cenário instável"
    }

    LiquidGlassCard(
        palette = palette,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        reducedMotion = reducedMotion,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("forecast_confidence_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
                if (!modelLabel.isNullOrBlank()) {
                    Text(
                        text = "Modelo: $modelLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = confidence.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            val ecmwfTemp = confidence.primaryModelTempMaxC
            val gfsTemp = confidence.secondaryModelTempMaxC
            if (ecmwfTemp != null && gfsTemp != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModelComparisonChip(
                        name = "Europeu",
                        tempMax = HumanSummaryGenerator.formatTemperature(ecmwfTemp, tempUnit),
                        rainProb = confidence.primaryModelRainProb,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    ModelComparisonChip(
                        name = "Americano",
                        tempMax = HumanSummaryGenerator.formatTemperature(gfsTemp, tempUnit),
                        rainProb = confidence.secondaryModelRainProb,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelComparisonChip(
    name: String,
    tempMax: String,
    rainProb: Int?,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val detail = if (rainProb != null) "$tempMax · $rainProb% chuva" else tempMax
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBgAlt)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}
