package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.security.WeatherSecurityValidator
import com.example.domain.model.AlertSeverity
import com.example.domain.model.BrazilSolidarityChannels
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.OfficialAlert
import com.example.domain.model.OfficialFeedStatus
import com.example.domain.model.PreventiveAlert
import com.example.domain.model.PreventiveAlertType
import com.example.ui.OfficialAlertsUiState
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.AtmosAlertAmber
import com.example.ui.theme.AtmosAlertCoral
import com.example.ui.theme.AtmosSafeMint

@Composable
fun AlertsScreen(
    locationTitle: String,
    officialState: OfficialAlertsUiState,
    preventiveAlerts: List<PreventiveAlert>,
    notificationsEnabled: Boolean,
    palette: AtmosphericPalette,
    onConfigureAlerts: () -> Unit,
    modifier: Modifier = Modifier,
    naturalEvents: List<com.example.data.repository.NaturalEventItem> = emptyList()
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Central de Avisos",
                style = MaterialTheme.typography.displayMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onConfigureAlerts,
                modifier = Modifier.testTag("alerts_configure_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Limites",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent
                )
            }
        }

        Text(
            text = locationTitle,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textSecondary,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        val officialCount = officialState.alerts.size
        val preventiveCount = preventiveAlerts.size
        val satelliteCount = naturalEvents.size
        val hasAny = officialCount + preventiveCount + satelliteCount > 0
        val summaryText = if (!hasAny) {
            "Tudo calmo · nenhum alerta ativo agora"
        } else {
            buildList {
                if (officialCount > 0) add(if (officialCount == 1) "1 oficial" else "$officialCount oficiais")
                if (preventiveCount > 0) add(if (preventiveCount == 1) "1 preventivo" else "$preventiveCount preventivos")
                if (satelliteCount > 0) add(if (satelliteCount == 1) "1 evento próximo" else "$satelliteCount eventos próximos")
            }.joinToString(" · ")
        }
        val summaryColor = when {
            officialCount > 0 -> AtmosAlertCoral
            preventiveCount > 0 || satelliteCount > 0 -> AtmosAlertAmber
            else -> palette.accent
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .padding(bottom = 12.dp)
                .clip(CircleShape)
                .background(summaryColor.copy(alpha = 0.16f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("alerts_summary_pill")
        ) {
            Icon(
                imageVector = if (hasAny) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = summaryColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // LEVEL 1: Official Public / Government Warnings
            item(key = "level_1_header") {
                SectionBadgeHeader(
                    numberLabel = "Oficial",
                    title = "Alertas Oficiais",
                    subtitle = if (officialState.sourceLabel.isNotBlank()) officialState.sourceLabel
                    else "Comunicados da sua região",
                    accent = palette.accent,
                    palette = palette
                )
            }

            if (officialState.isLoading && officialState.alerts.isEmpty()) {
                item(key = "official_loading") {
                    LiquidGlassCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Verificando avisos oficiais da região…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            } else if (officialState.alerts.isNotEmpty()) {
                itemsIndexed(
                    officialState.alerts,
                    key = { index, alert -> "official_${alert.id}_$index" }
                ) { _, alert ->
                    OfficialAlertCard(
                        alert = alert,
                        palette = palette,
                        onOpenLink = { url ->
                            val validated = WeatherSecurityValidator.validateExternalHttpsUrl(url)
                            if (validated != null) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(validated)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            } else {
                item(key = "official_status") {
                    val (title, body, icon, tint) = when (officialState.status) {
                        OfficialFeedStatus.NONE_ACTIVE -> Quad(
                            "Nenhum aviso oficial ativo",
                            "A fonte oficial não registra comunicados severos para esta área no momento. Última checagem ${
                                if (officialState.fetchedAtEpochMs > 0)
                                    HumanSummaryGenerator.formatRelativeAge(officialState.fetchedAtEpochMs)
                                else "agora"
                            }.",
                            Icons.Rounded.CheckCircle,
                            palette.accent
                        )
                        OfficialFeedStatus.UNAVAILABLE_REGION -> Quad(
                            "Sem avisos oficiais para esta região",
                            "Ainda não há integração oficial para este país. Os avisos preventivos locais continuam funcionando abaixo.",
                            Icons.Rounded.Public,
                            palette.textSecondary
                        )
                        OfficialFeedStatus.FEED_ERROR -> Quad(
                            "Avisos oficiais indisponíveis agora",
                            "Não foi possível consultar os comunicados oficiais no momento. Em situações de risco, acompanhe diretamente a Defesa Civil.",
                            Icons.Rounded.GppMaybe,
                            AtmosAlertAmber
                        )
                        OfficialFeedStatus.LOADED -> Quad(
                            "Nenhum aviso oficial ativo",
                            "Tudo tranquilo nos comunicados oficiais.",
                            Icons.Rounded.CheckCircle,
                            palette.accent
                        )
                    }
                    LiquidGlassCard(
                        palette = palette,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("official_alerts_status_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(22.dp)
                            )
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // LEVEL 2: Local Preventive Alerts
            item(key = "level_2_header") {
                Spacer(modifier = Modifier.height(4.dp))
                SectionBadgeHeader(
                    numberLabel = "Local",
                    title = "Alertas Preventivos Locais",
                    subtitle = "Baseados na previsão das próximas 24h",
                    accent = AtmosAlertAmber,
                    palette = palette
                )
            }

            // Explicit mandatory disclaimer seal
            item(key = "preventive_disclaimer_seal") {
                LiquidGlassCard(
                    palette = palette,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preventive_disclaimer_badge")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = AtmosAlertAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.preventive_disclaimer),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.textPrimary
                        )
                    }
                }
            }

            if (preventiveAlerts.isEmpty()) {
                item(key = "preventive_empty") {
                    LiquidGlassCard(
                        palette = palette,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preventive_alerts_empty_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Sem riscos preventivos nas próximas 24h",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Chuva, tempestade, vento e UV permanecem abaixo dos seus limites configurados.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    preventiveAlerts,
                    key = { index, alert -> "preventive_${alert.id}_$index" }
                ) { _, alert ->
                    PreventiveAlertCard(alert = alert, palette = palette)
                }
            }

            // Notification Opt-In Banner
            if (!notificationsEnabled) {
                item(key = "notification_prompt") {
                    LiquidGlassCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Notificações locais",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Receba avisos preventivos ao atualizar.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onConfigureAlerts,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                ),
                                modifier = Modifier.testTag("enable_alert_notifications_cta")
                            ) {
                                Text("Ativar")
                            }
                        }
                    }
                }
            }

            // LEVEL 2.5: Global Natural Events near active city (NASA EONET)
            if (naturalEvents.isNotEmpty()) {
                item(key = "natural_events_header") {
                    Spacer(modifier = Modifier.height(6.dp))
                    SectionBadgeHeader(
                        numberLabel = "Satélite",
                        title = "Eventos naturais próximos",
                        subtitle = "Ocorrências ativas em até 950 km da região",
                        accent = AtmosAlertCoral,
                        palette = palette
                    )
                }

                itemsIndexed(
                    naturalEvents,
                    key = { index, ev -> "nat_ev_${ev.id}_$index" }
                ) { _, event ->
                    LiquidGlassCard(
                        palette = palette,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("natural_event_${event.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (event.categoryId.equals("wildfires", ignoreCase = true)) {
                                    Icons.Rounded.LocalFireDepartment
                                } else {
                                    Icons.Rounded.Public
                                },
                                contentDescription = null,
                                tint = AtmosAlertCoral,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = event.categoryLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = AtmosAlertCoral
                                    )
                                    Text(
                                        text = "${event.distanceKm} km · ${event.dateLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // LEVEL 3: Verified Brazil-wide emergency support & solidarity channels
            item(key = "brazil_solidarity_section") {
                Spacer(modifier = Modifier.height(6.dp))
                SectionBadgeHeader(
                    numberLabel = "Brasil",
                    title = "Apoio e doações oficiais",
                    subtitle = "Canais verificados em casos de enchentes e emergências",
                    accent = palette.accent,
                    palette = palette
                )
            }

            item(key = "brazil_solidarity_card") {
                LiquidGlassCard(
                    palette = palette,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("brazil_solidarity_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolunteerActivism,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Receba alertas gratuitos da Defesa Civil enviando o seu CEP por SMS para ${BrazilSolidarityChannels.DEFESA_CIVIL_SMS_CODE}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_SENDTO,
                                            Uri.parse("smsto:${BrazilSolidarityChannels.DEFESA_CIVIL_SMS_CODE}")
                                        ).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.testTag("defesa_civil_sms_button")
                        ) {
                            Text(
                                text = "Enviar SMS para ${BrazilSolidarityChannels.DEFESA_CIVIL_SMS_CODE}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        BrazilSolidarityChannels.nationalChannels.forEach { channel ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.cardBgAlt)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = channel.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = channel.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val safeUrl = WeatherSecurityValidator.validateExternalHttpsUrl(channel.url)
                                        if (safeUrl != null) {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("solidarity_link_${channel.id}")
                                ) {
                                    Text("Abrir", color = palette.accent, maxLines = 1, softWrap = false)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = stringResource(R.string.cd_external_link),
                                        tint = palette.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Para sua segurança, doe apenas pelos portais oficiais do governo do seu estado ou instituições reconhecidas.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionBadgeHeader(
    numberLabel: String,
    title: String,
    subtitle: String,
    accent: Color,
    palette: AtmosphericPalette
) {
    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = numberLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted
        )
    }
}

@Composable
private fun OfficialAlertCard(
    alert: OfficialAlert,
    palette: AtmosphericPalette,
    onOpenLink: (String) -> Unit
) {
    val accent = severityColor(alert.severity)
    LiquidGlassCard(
        palette = palette,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("official_alert_${alert.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.24f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "OFICIAL · ${alert.severity.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = alert.issuedAtLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = alert.title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${alert.originAgency} · ${alert.areaLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = alert.description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            if (alert.instruction.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Orientação: ${alert.instruction}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Validade: ${alert.expiresAtLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                alert.safeExternalUrl?.let { url ->
                    TextButton(onClick = { onOpenLink(url) }) {
                        Text(
                            text = "Fonte oficial",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.cd_external_link),
                            tint = palette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreventiveAlertCard(
    alert: PreventiveAlert,
    palette: AtmosphericPalette
) {
    val accent = severityColor(alert.severity)
    val icon = when (alert.type) {
        PreventiveAlertType.INTENSE_RAIN -> Icons.Rounded.WaterDrop
        PreventiveAlertType.THUNDERSTORM -> Icons.Rounded.Thunderstorm
        PreventiveAlertType.HEAT_UV -> Icons.Rounded.WbSunny
        PreventiveAlertType.STRONG_WIND -> Icons.Rounded.Air
    }

    LiquidGlassCard(
        palette = palette,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preventive_alert_${alert.type.name.lowercase()}")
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
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = alert.severity.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                Text(
                    text = alert.windowLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = alert.headline,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = alert.metricDetail,
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = alert.guidance,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Análise local preventiva · não substitui Defesa Civil.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }
    }
}

private fun severityColor(severity: AlertSeverity): Color = when (severity) {
    AlertSeverity.EXTREME, AlertSeverity.HIGH -> AtmosAlertCoral
    AlertSeverity.MODERATE -> AtmosAlertAmber
    AlertSeverity.LOW -> AtmosSafeMint
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
