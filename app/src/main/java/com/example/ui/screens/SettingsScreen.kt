package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AlertThresholds
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.WindUnit
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.isMotionConstrained
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    palette: AtmosphericPalette,
    onBack: () -> Unit,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onWindUnitChange: (WindUnit) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onAlertThresholdsChange: (AlertThresholds) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val systemMotionConstrained = isMotionConstrained(context)
    val thresholds = preferences.alertThresholds

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Ajustes & Privacidade",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Units
            item(key = "units") {
                LiquidGlassCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "UNIDADES",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Temperatura",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TemperatureUnit.entries.forEach { unit ->
                                FilterChip(
                                    selected = preferences.temperatureUnit == unit,
                                    onClick = { onTemperatureUnitChange(unit) },
                                    label = { Text(unit.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = Color(0xFF0A1420),
                                        containerColor = Color.White.copy(alpha = 0.08f),
                                        labelColor = palette.textPrimary
                                    ),
                                    modifier = Modifier.testTag("temp_unit_${unit.name.lowercase()}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Velocidade do vento",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WindUnit.entries.forEach { unit ->
                                FilterChip(
                                    selected = preferences.windUnit == unit,
                                    onClick = { onWindUnitChange(unit) },
                                    label = { Text(unit.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = Color(0xFF0A1420),
                                        containerColor = Color.White.copy(alpha = 0.08f),
                                        labelColor = palette.textPrimary
                                    ),
                                    modifier = Modifier.testTag("wind_unit_${unit.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // Motion & Battery
            item(key = "motion") {
                LiquidGlassCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "ANIMAÇÕES E BATERIA",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingSwitchRow(
                            title = "Reduzir animações atmosféricas",
                            subtitle = if (systemMotionConstrained) {
                                "Economia de bateria ou redução de movimento do Android já está ativa."
                            } else {
                                "Mantém o céu estático para economizar bateria e reduzir distrações."
                            },
                            checked = preferences.reducedMotion || systemMotionConstrained,
                            palette = palette,
                            testTag = "reduced_motion_switch",
                            onCheckedChange = onReducedMotionChange
                        )
                    }
                }
            }

            // Preventive Alert Rules & Notifications
            item(key = "alerts_config") {
                LiquidGlassCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "ALERTAS PREVENTIVOS LOCAIS",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        SettingSwitchRow(
                            title = "Notificações no aparelho",
                            subtitle = "Avisa quando chuva, tempestade ou vento atingem seus limites.",
                            checked = thresholds.notificationsEnabled,
                            palette = palette,
                            testTag = "notifications_master_switch",
                            onCheckedChange = { enable ->
                                if (enable) {
                                    onRequestNotificationPermission()
                                } else {
                                    onAlertThresholdsChange(thresholds.copy(notificationsEnabled = false))
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingSwitchRow(
                            title = "Chuva intensa",
                            subtitle = "Avisar a partir de ${thresholds.rainHourlyMmThreshold.roundToInt()} mm/h",
                            checked = thresholds.rainEnabled,
                            palette = palette,
                            testTag = "rain_alert_switch",
                            onCheckedChange = { onAlertThresholdsChange(thresholds.copy(rainEnabled = it)) }
                        )
                        Slider(
                            value = thresholds.rainHourlyMmThreshold,
                            onValueChange = {
                                onAlertThresholdsChange(thresholds.copy(rainHourlyMmThreshold = it))
                            },
                            valueRange = 4f..25f,
                            steps = 20,
                            enabled = thresholds.rainEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent
                            )
                        )

                        SettingSwitchRow(
                            title = "Vento forte e rajadas",
                            subtitle = "Avisar a partir de ${thresholds.windGustKmhThreshold.roundToInt()} km/h",
                            checked = thresholds.windEnabled,
                            palette = palette,
                            testTag = "wind_alert_switch",
                            onCheckedChange = { onAlertThresholdsChange(thresholds.copy(windEnabled = it)) }
                        )
                        Slider(
                            value = thresholds.windGustKmhThreshold,
                            onValueChange = {
                                onAlertThresholdsChange(thresholds.copy(windGustKmhThreshold = it))
                            },
                            valueRange = 35f..95f,
                            steps = 11,
                            enabled = thresholds.windEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent
                            )
                        )

                        SettingSwitchRow(
                            title = "Tempestade e raios",
                            subtitle = "Baseado em códigos meteorológicos de trovoada",
                            checked = thresholds.stormEnabled,
                            palette = palette,
                            testTag = "storm_alert_switch",
                            onCheckedChange = { onAlertThresholdsChange(thresholds.copy(stormEnabled = it)) }
                        )
                        SettingSwitchRow(
                            title = "Calor e índice UV elevado",
                            subtitle = "Sensação ≥ 36 °C ou UV ≥ 8",
                            checked = thresholds.heatUvEnabled,
                            palette = palette,
                            testTag = "heat_uv_alert_switch",
                            onCheckedChange = { onAlertThresholdsChange(thresholds.copy(heatUvEnabled = it)) }
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onSendTestNotification,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = palette.textPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("test_notification_button")
                        ) {
                            Text("Testar notificação local")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.preventive_disclaimer),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }

            // Security, Privacy & Open Data Transparency
            item(key = "security") {
                LiquidGlassCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "SEGURANÇA E TRANSPARÊNCIA",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        SecurityBullet("Conexões exclusivamente HTTPS/TLS 1.2+ (tráfego em texto claro bloqueado).", palette)
                        SecurityBullet("Zero chaves privadas, anúncios, rastreadores ou WebViews embarcadas.", palette)
                        SecurityBullet("Validação estrita dos dados meteorológicos e links externos antes de abrir.", palette)
                        SecurityBullet("Localização opcional e aproximada; busca manual funciona sem GPS.", palette)
                        SecurityBullet("Backup em nuvem desativado para o cache local do aplicativo.", palette)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Dados: Open-Meteo · INMET · NWS",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                            TextButton(
                                onClick = onClearCache,
                                modifier = Modifier.testTag("clear_cache_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Limpar cache",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent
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
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: AtmosphericPalette,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A1420),
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SecurityBullet(text: String, palette: AtmosphericPalette) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(14.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
    }
}
