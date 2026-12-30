package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ConfidenceLevel
import com.example.domain.model.ConfidenceMetricBreakdown
import com.example.domain.model.DailyForecastPoint
import com.example.domain.model.DayConfidence
import com.example.domain.model.ForecastConfidence
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.ModelForecastSummary
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WindUnit
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosAlertCoral
import com.example.ui.theme.AtmosSafeMint
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ForecastConfidenceCard(
    confidence: ForecastConfidence,
    daily: List<DailyForecastPoint>,
    modelLabel: String?,
    tempUnit: TemperatureUnit,
    windUnit: WindUnit,
    reducedMotion: Boolean,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val (accentColor, titleText) = when (confidence.level) {
        ConfidenceLevel.HIGH -> AtmosSafeMint to "Alta precisão"
        ConfidenceLevel.MEDIUM -> AtmosAlertAmber to "Precisão média"
        ConfidenceLevel.LOW -> AtmosAlertCoral to "Cenário instável"
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (confidence.scorePercent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 280f),
        label = "confidence_score_bar"
    )

    val dayLabelsByIso = remember(daily) {
        daily.associate { it.isoDate to it.dayLabel.take(3) }
    }

    LiquidGlassCard(
        palette = palette,
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        reducedMotion = reducedMotion,
        modifier = modifier
            .fillMaxWidth()
            .testTag("forecast_confidence_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row: status dot + title + tabular score badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (confidence.consensusApplied) {
                        Text(
                            text = "Consenso",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "${confidence.scorePercent}%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accentColor,
                    maxLines = 1,
                    modifier = Modifier.testTag("confidence_score_text")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Smooth horizontal precision meter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(palette.cardBgAlt)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = if (reducedMotion) confidence.scorePercent / 100f else animatedProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.72f),
                                    accentColor
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = confidence.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val metaParts = buildList {
                    add("${confidence.modelsCount} modelos")
                    if (!modelLabel.isNullOrBlank()) {
                        add(if (confidence.consensusApplied) "Automático" else modelLabel)
                    }
                    add("cob. ${confidence.dataCoveragePercent}%")
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Δ ${formatTempDelta(confidence.tempDiffC, tempUnit)} · ${confidence.rainProbDiff}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }

            // Models grid (2x2 clean layout for up to 4 models, fallback to primary/secondary chips)
            val displayModels = confidence.models
            if (displayModels.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                ModelComparisonGrid(
                    models = displayModels,
                    tempUnit = tempUnit,
                    windUnit = windUnit,
                    palette = palette
                )
            } else if (confidence.primaryModelTempMaxC != null && confidence.secondaryModelTempMaxC != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FallbackModelChip(
                        name = "Europeu",
                        tempMax = HumanSummaryGenerator.formatTemperature(confidence.primaryModelTempMaxC, tempUnit),
                        rainProb = confidence.primaryModelRainProb,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    FallbackModelChip(
                        name = "Americano",
                        tempMax = HumanSummaryGenerator.formatTemperature(confidence.secondaryModelTempMaxC, tempUnit),
                        rainProb = confidence.secondaryModelRainProb,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Expandable deep diagnostics: metric breakdown + 7-day confidence strip
            val hasDetails = confidence.breakdown != null || confidence.dailyConfidence.size >= 2
            if (hasDetails) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 4.dp)
                        .testTag("confidence_expand_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (expanded) "Ocultar análise detalhada" else "Ver análise por métrica e por dia",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textSecondary
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Recolher análise" else "Expandir análise",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        confidence.breakdown?.let { breakdown ->
                            MetricBreakdownSection(
                                breakdown = breakdown,
                                palette = palette
                            )
                        }

                        if (confidence.dailyConfidence.size >= 2) {
                            DailyConfidenceStrip(
                                days = confidence.dailyConfidence,
                                dayLabelsByIso = dayLabelsByIso,
                                palette = palette
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelComparisonGrid(
    models: List<ModelForecastSummary>,
    tempUnit: TemperatureUnit,
    windUnit: WindUnit,
    palette: AtmosphericPalette
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        models.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { model ->
                    ModelDetailTile(
                        model = model,
                        tempUnit = tempUnit,
                        windUnit = windUnit,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ModelDetailTile(
    model: ModelForecastSummary,
    tempUnit: TemperatureUnit,
    windUnit: WindUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    val maxStr = HumanSummaryGenerator.formatTemperature(model.tempMaxC, tempUnit)
    val tempLine = if (model.tempMinC != null) {
        "$maxStr / ${HumanSummaryGenerator.formatTemperature(model.tempMinC, tempUnit)}"
    } else maxStr

    val rainParts = buildList {
        model.rainProb?.let { add("$it%") }
        model.rainSumMm?.let { mm ->
            add(String.format(Locale.US, "%.1f mm", mm).replace('.', ','))
        }
    }
    val rainLine = rainParts.joinToString(" · ").ifBlank { "—" }

    val weightPct = (model.weight * 100.0).roundToInt()
    val windText = model.windMaxKmh?.let { HumanSummaryGenerator.formatWind(it, windUnit) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBgAlt)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = model.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (model.isOutlier) "Outlier" else "$weightPct%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (model.isOutlier) FontWeight.SemiBold else FontWeight.Normal,
                    fontFeatureSettings = "tnum"
                ),
                color = if (model.isOutlier) AtmosAlertCoral else palette.textMuted,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = tempLine,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1
        )
        Text(
            text = buildString {
                append("Chuva ")
                append(rainLine)
                if (windText != null) {
                    append(" · ")
                    append(windText)
                }
            },
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetricBreakdownSection(
    breakdown: ConfidenceMetricBreakdown,
    palette: AtmosphericPalette
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBgAlt)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Concordância por métrica",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary
        )
        MetricBarRow("Temperatura", breakdown.temperatureScore, palette)
        MetricBarRow("Chuva (chance + mm)", breakdown.rainScore, palette)
        breakdown.windScore?.let { MetricBarRow("Vento", it, palette) }
        breakdown.hourlyStabilityScore?.let { MetricBarRow("Estabilidade 24h", it, palette) }
        MetricBarRow("Cobertura de dados", breakdown.coveragePercent, palette)
    }
}

@Composable
private fun MetricBarRow(
    label: String,
    score: Int,
    palette: AtmosphericPalette
) {
    val barColor = scoreColor(score)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = "$score%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = barColor
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(palette.textMuted.copy(alpha = 0.22f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((score / 100f).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun DailyConfidenceStrip(
    days: List<DayConfidence>,
    dayLabelsByIso: Map<String, String>,
    palette: AtmosphericPalette
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Confiança nos próximos dias",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            days.forEachIndexed { idx, day ->
                val color = scoreColor(day.scorePercent)
                val label = dayLabelsByIso[day.isoDate] ?: when (idx) {
                    0 -> "Hoje"
                    1 -> "Ama"
                    else -> day.isoDate.takeLast(2)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardBgAlt)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Text(
                            text = "${day.scorePercent}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackModelChip(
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

private fun scoreColor(score: Int): Color = when {
    score >= 76 -> AtmosSafeMint
    score >= 52 -> AtmosAlertAmber
    else -> AtmosAlertCoral
}

private fun formatTempDelta(diffC: Double, unit: TemperatureUnit): String {
    val value = if (unit == TemperatureUnit.FAHRENHEIT) diffC * 9.0 / 5.0 else diffC
    return String.format(Locale.US, "%.1f°", value).replace('.', ',')
}
