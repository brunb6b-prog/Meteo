package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.time.WeatherTimeNormalizer
import com.example.data.local.WeatherDiaryEntity
import com.example.domain.explainability.ForecastExplanation
import com.example.domain.forecast.RegionalCityComparisonItem
import com.example.domain.forecast.WeatherJourneySummary
import com.example.domain.impact.ImpactLevel
import com.example.domain.impact.WeatherImpactItem
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.TemperatureUnit
import com.example.domain.recommendations.BestWeatherWindow
import com.example.domain.stability.StabilityStatus
import com.example.domain.stability.WeatherStabilityAssessment
import com.example.domain.transition.WeatherTransition
import com.example.domain.verification.ModelSkillSummary
import com.example.ui.theme.InterFont
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compact, collapsible SkyGlass card for TodayScreen summarizing:
 * - Stability classification (separate from calibrated probabilities)
 * - Meaningful upcoming weather transitions
 * - Practical daily impacts
 * - Explainability, sources, and limitations
 * - Automatic Weather Diary entries
 */
@Composable
fun WeatherIntelligenceCard(
    stability: WeatherStabilityAssessment,
    transitions: List<WeatherTransition>,
    impacts: List<WeatherImpactItem>,
    explanation: ForecastExplanation,
    diaryEntries: List<WeatherDiaryEntity>,
    skillSummaries: List<ModelSkillSummary>,
    theme: SkyGlassTheme,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val statusTint = when (stability.status) {
        StabilityStatus.STABLE -> theme.accent
        StabilityStatus.POSSIBLE_CHANGES -> theme.warnTint
        StabilityStatus.UNSTABLE -> theme.alertTint
    }

    SkyGlassCard(
        theme = theme,
        modifier = modifier.testTag("intelligence_summary_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timeline,
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = stability.status.labelPt,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = InterFont,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = theme.inkPrimary
                    )
                    Text(
                        text = stability.summary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                        color = theme.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Recolher análise" else "Expandir análise",
                tint = theme.inkSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        // Key transitions always visible succinctly when present
        if (transitions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                transitions.take(if (expanded) 4 else 2).forEach { tr ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(theme.inkPrimary.copy(alpha = 0.06f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr.type.labelPt,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = theme.inkPrimary
                            )
                            Text(
                                text = tr.explanation,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                                color = theme.inkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = tr.magnitudeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = theme.accent
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Practical impacts
                if (impacts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Impacto no dia",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = theme.inkPrimary
                        )
                        impacts.forEach { item ->
                            val badgeColor = when (item.level) {
                                ImpactLevel.FAVORABLE -> theme.accent
                                ImpactLevel.CAUTION -> theme.warnTint
                                ImpactLevel.UNFAVORABLE -> theme.alertTint
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.category.labelPt} · ${item.windowLabel}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFont,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = theme.inkPrimary
                                    )
                                    Text(
                                        text = item.explanation,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                                        color = theme.inkSecondary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = item.level.labelPt,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFont,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = badgeColor
                                    )
                                }
                            }
                        }
                    }
                }

                // Explainability & honest limitations
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = explanation.headline,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = theme.inkPrimary
                        )
                    }
                    explanation.reasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                            color = theme.inkSecondary
                        )
                    }
                    explanation.limitations.forEach { limit ->
                        Text(
                            text = "Nota: $limit",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                            color = theme.inkMuted
                        )
                    }
                    if (explanation.sources.isNotEmpty()) {
                        Text(
                            text = "Fontes: " + explanation.sources.joinToString(" · ") { "${it.sourceName} (${it.nature.labelPt})" },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                            color = theme.inkMuted
                        )
                    }
                }

                // Local skill summary (only displays real verified samples)
                if (skillSummaries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Desempenho histórico local (verificado)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = theme.inkPrimary
                        )
                        skillSummaries.take(3).forEach { s ->
                            val maeText = String.format(Locale.forLanguageTag("pt-BR"), "%.1f°C", s.tempMaeC)
                            Text(
                                text = "• ${s.modelName}: erro médio $maeText (${s.sampleCount} amostras${if (s.hasEnoughSamplesForAdaptiveWeights) " · peso ativo" else " · coletando"})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFont,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = theme.inkSecondary
                            )
                        }
                    }
                }

                // Automatic Weather Diary
                if (diaryEntries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = theme.warnTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Diário meteorológico",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = theme.inkPrimary
                            )
                        }
                        diaryEntries.take(5).forEach { entry ->
                            val time = WeatherTimeNormalizer.formatHourMinute(entry.recordedAtEpochMs)
                            Text(
                                text = "$time · ${entry.title} — ${entry.detail}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                                color = theme.inkSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BestWindowsAndJourneyCard(
    windows: List<BestWeatherWindow>,
    journey: WeatherJourneySummary?,
    tempUnit: TemperatureUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier,
    onCycleDestination: (() -> Unit)? = null
) {
    if (windows.isEmpty() && journey == null) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(palette.cardBg)
            .border(0.7.dp, palette.glassEdgeTop, RoundedCornerShape(22.dp))
            .padding(16.dp)
            .testTag("best_windows_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (windows.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Melhores janelas (próximas 24h)",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = InterFont,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textPrimary
                )
            }
            windows.forEach { w ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardBgAlt)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = w.purpose.labelPt,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = w.justification,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Text(
                        text = "${w.startLabel}–${w.endLabel}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.accent
                    )
                }
            }
        }

        if (journey != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Route,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Trajeto: ${journey.originName} → ${journey.destinationName}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = InterFont,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onCycleDestination != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(palette.accent.copy(alpha = 0.16f))
                            .clickable(onClick = onCycleDestination)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("journey_cycle_destination_pill"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Trocar",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                journey.checkpoints.forEach { cp ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardBgAlt)
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (cp.isInterpolated) "Meio (est.)" else cp.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = HumanSummaryGenerator.formatTemperature(cp.temperatureC, tempUnit),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Chuva ${cp.rainProbability}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                }
            }
            Text(
                text = journey.note,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
    }
}

@Composable
fun RegionalComparisonCard(
    items: List<RegionalCityComparisonItem>,
    tempUnit: TemperatureUnit,
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier
) {
    if (items.size < 2) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.cardBg)
            .border(0.6.dp, palette.glassEdgeTop, RoundedCornerShape(20.dp))
            .padding(14.dp)
            .testTag("regional_comparison_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Comparação regional",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary
            )
        }
        items.forEach { item ->
            val deltaStr = when {
                item.deltaFromActiveTempC.roundToInt() == 0 -> "igual"
                item.deltaFromActiveTempC > 0 -> "+${item.deltaFromActiveTempC.roundToInt()}°"
                else -> "${item.deltaFromActiveTempC.roundToInt()}°"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.cityName + if (item.isStale) " · antigo" else "",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Chuva ${item.rainProbNext6h}% · Umid. ${item.humidityPercent}%${item.europeanAqi?.let { " · AQI EU $it" } ?: ""}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
                Text(
                    text = "${HumanSummaryGenerator.formatTemperature(item.temperatureC, tempUnit)} ($deltaStr)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary
                )
            }
        }
        Text(
            text = "Dados em grade de modelos regionais; diferenças entre cidades vizinhas podem não refletir microclimas locais.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
    }
}
