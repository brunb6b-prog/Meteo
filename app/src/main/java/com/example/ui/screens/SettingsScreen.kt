package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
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
import com.example.BuildConfig
import com.example.R
import com.example.domain.model.AlertThresholds
import com.example.domain.model.ForecastModel
import com.example.domain.model.PressureUnit
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UserPreferences
import com.example.domain.model.VisibilityUnit
import com.example.domain.model.WindUnit
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.isMotionConstrained
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    palette: AtmosphericPalette,
    onBack: () -> Unit,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onWindUnitChange: (WindUnit) -> Unit,
    onPressureUnitChange: (PressureUnit) -> Unit,
    onVisibilityUnitChange: (VisibilityUnit) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onCompactTodayLayoutChange: (Boolean) -> Unit = {},
    onBackgroundSyncChange: (Boolean) -> Unit = {},
    onDataSaverChange: (Boolean) -> Unit = {},
    onTranslucentWidgetsChange: (Boolean) -> Unit = {},
    onForecastModelChange: (ForecastModel) -> Unit = {},
    onAlertThresholdsChange: (AlertThresholds) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAbout: () -> Unit,
    onClearCache: () -> Unit,
    memoryDiagnostics: com.example.data.repository.MemoryDiagnostics = com.example.data.repository.MemoryDiagnostics(),
    onExportJson: () -> Unit = {},
    onExportCsv: () -> Unit = {},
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
                text = "Ajustes",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Notifications
            item(key = "notifications_config") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = preferences.reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SectionHeaderRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Notificações",
                            palette = palette
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        SettingSwitchRow(
                            title = "Notificações ativas",
                            subtitle = "Receba avisos de chuva, vento e resumo do dia.",
                            checked = thresholds.notificationsEnabled,
                            palette = palette,
                            testTag = "notifications_master_switch",
                            onCheckedChange = { enable ->
                                if (enable) {
                                    onRequestNotificationPermission()
                                } else {
                                    onAlertThresholdsChange(
                                        thresholds.copy(
                                            notificationsEnabled = false,
                                            ongoingLiveEnabled = false
                                        )
                                    )
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        SettingSwitchRow(
                            title = "Clima em tempo real na barra",
                            subtitle = "Mostra temperatura e condição atual discretamente.",
                            checked = thresholds.ongoingLiveEnabled,
                            palette = palette,
                            testTag = "ongoing_live_switch",
                            onCheckedChange = { enable ->
                                if (enable && !thresholds.notificationsEnabled) {
                                    onRequestNotificationPermission()
                                }
                                onAlertThresholdsChange(thresholds.copy(ongoingLiveEnabled = enable))
                            }
                        )
                        SettingSwitchRow(
                            title = "Aviso de chuva chegando",
                            subtitle = "Avisa quando a chuva deve começar em 1 a 2 horas.",
                            checked = thresholds.rainSoonEnabled,
                            palette = palette,
                            testTag = "rain_soon_switch",
                            onCheckedChange = {
                                onAlertThresholdsChange(thresholds.copy(rainSoonEnabled = it))
                            }
                        )
                        SettingSwitchRow(
                            title = "Resumo matinal",
                            subtitle = "Todo dia perto das ${thresholds.morningSummaryHour}h com mínima, máxima e chuva.",
                            checked = thresholds.dailySummaryEnabled,
                            palette = palette,
                            testTag = "daily_summary_switch",
                            onCheckedChange = {
                                onAlertThresholdsChange(thresholds.copy(dailySummaryEnabled = it))
                            }
                        )
                        if (thresholds.dailySummaryEnabled) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 6.dp)
                            ) {
                                listOf(6, 7, 8, 9, 10).forEach { hour ->
                                    UnitChip(
                                        label = "${hour}h",
                                        selected = thresholds.morningSummaryHour == hour,
                                        palette = palette,
                                        testTag = "morning_hour_$hour",
                                        onClick = {
                                            onAlertThresholdsChange(thresholds.copy(morningSummaryHour = hour))
                                        }
                                    )
                                }
                            }
                        }
                        SettingSwitchRow(
                            title = "Previsão semanal",
                            subtitle = "Panorama leve para planejar a semana.",
                            checked = thresholds.weeklyForecastEnabled,
                            palette = palette,
                            testTag = "weekly_forecast_switch",
                            onCheckedChange = {
                                onAlertThresholdsChange(thresholds.copy(weeklyForecastEnabled = it))
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        SettingSwitchRow(
                            title = "Alerta de chuva",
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
                            subtitle = "Avisa quando houver previsão de trovoadas.",
                            checked = thresholds.stormEnabled,
                            palette = palette,
                            testTag = "storm_alert_switch",
                            onCheckedChange = { onAlertThresholdsChange(thresholds.copy(stormEnabled = it)) }
                        )
                        SettingSwitchRow(
                            title = "Calor e sol forte",
                            subtitle = "Sensação acima de 36 °C ou UV alto.",
                            checked = thresholds.heatUvEnabled,
                            palette = palette,
                            testTag = "heat_uv_alert_switch",
                            onCheckedChange = { onAlertThresholdsChange(thresholds.copy(heatUvEnabled = it)) }
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.preventive_disclaimer),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }

            // 1b. Forecast model selection
            item(key = "forecast_model") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = preferences.reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SectionHeaderRow(
                            icon = Icons.Rounded.Public,
                            title = "Modelo de previsão",
                            palette = palette
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ForecastModel.entries.forEach { model ->
                                UnitChip(
                                    label = model.label,
                                    selected = preferences.forecastModel == model,
                                    palette = palette,
                                    testTag = "forecast_model_${model.name.lowercase()}",
                                    onClick = { onForecastModelChange(model) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = preferences.forecastModel.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            // 2. Units
            item(key = "units") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = preferences.reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SectionHeaderRow(
                            icon = Icons.Rounded.Straighten,
                            title = "Unidades",
                            palette = palette
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        UnitLabel("Temperatura", palette)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TemperatureUnit.entries.forEach { unit ->
                                UnitChip(
                                    label = unit.label,
                                    selected = preferences.temperatureUnit == unit,
                                    palette = palette,
                                    testTag = "temp_unit_${unit.name.lowercase()}",
                                    onClick = { onTemperatureUnitChange(unit) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        UnitLabel("Velocidade do vento", palette)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WindUnit.entries.forEach { unit ->
                                UnitChip(
                                    label = unit.label,
                                    selected = preferences.windUnit == unit,
                                    palette = palette,
                                    testTag = "wind_unit_${unit.name.lowercase()}",
                                    onClick = { onWindUnitChange(unit) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        UnitLabel("Pressão do ar", palette)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PressureUnit.entries.forEach { unit ->
                                UnitChip(
                                    label = unit.label,
                                    selected = preferences.pressureUnit == unit,
                                    palette = palette,
                                    testTag = "pressure_unit_${unit.name.lowercase()}",
                                    onClick = { onPressureUnitChange(unit) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        UnitLabel("Visibilidade", palette)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VisibilityUnit.entries.forEach { unit ->
                                UnitChip(
                                    label = unit.label,
                                    selected = preferences.visibilityUnit == unit,
                                    palette = palette,
                                    testTag = "visibility_unit_${unit.name.lowercase()}",
                                    onClick = { onVisibilityUnitChange(unit) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Animations & Battery
            item(key = "motion") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = preferences.reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SectionHeaderRow(
                            icon = Icons.Rounded.Speed,
                            title = "Aparência e bateria",
                            palette = palette
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingSwitchRow(
                            title = "Atualização automática",
                            subtitle = "Atualiza widgets e avisos sozinho mesmo com o app fechado.",
                            checked = preferences.backgroundSyncEnabled,
                            palette = palette,
                            testTag = "background_sync_switch",
                            onCheckedChange = onBackgroundSyncChange
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingSwitchRow(
                            title = "Economia de dados móveis",
                            subtitle = "Evita histórico climático extra e usa comparação leve de modelos.",
                            checked = preferences.dataSaverEnabled,
                            palette = palette,
                            testTag = "data_saver_switch",
                            onCheckedChange = onDataSaverChange
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingSwitchRow(
                            title = "Widgets translúcidos",
                            subtitle = "Fundo mais transparente nos widgets da tela inicial.",
                            checked = preferences.translucentWidgets,
                            palette = palette,
                            testTag = "translucent_widgets_switch",
                            onCheckedChange = onTranslucentWidgetsChange
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingSwitchRow(
                            title = "Tela Hoje mais enxuta",
                            subtitle = "Oculta fase da lua e dicas extras para um visual mais leve.",
                            checked = preferences.compactTodayLayout,
                            palette = palette,
                            testTag = "compact_today_switch",
                            onCheckedChange = onCompactTodayLayoutChange
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingSwitchRow(
                            title = "Reduzir animações",
                            subtitle = if (systemMotionConstrained) {
                                "Economia de bateria ou redução de movimento do celular já está ativa."
                            } else {
                                "Deixa o fundo mais calmo para economizar bateria."
                            },
                            checked = preferences.reducedMotion || systemMotionConstrained,
                            palette = palette,
                            testTag = "reduced_motion_switch",
                            onCheckedChange = onReducedMotionChange
                        )
                    }
                }
            }

            // 4. About & Data (clean, jargon-free)
            item(key = "about") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = preferences.reducedMotion,
                    onClick = onOpenAbout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_about_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sobre o ATMOS",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Termos, privacidade e versão ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 5. Diagnostics & Export (anonymized, no GPS/tokens)
            item(key = "diagnostics_export") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = preferences.reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SectionHeaderRow(
                            icon = Icons.Rounded.FileDownload,
                            title = "Diagnóstico e exportação",
                            palette = palette
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Memória local: ${memoryDiagnostics.observationCount} leituras · " +
                                "${memoryDiagnostics.forecastArchiveCount} previsões · " +
                                "${memoryDiagnostics.verificationCount} verificações",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Exporta métricas anonimizadas sem coordenadas GPS nem tokens.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = onExportJson,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("export_diagnostics_json_button")
                            ) {
                                Text(
                                    text = "Exportar JSON",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            TextButton(
                                onClick = onExportCsv,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("export_diagnostics_csv_button")
                            ) {
                                Text(
                                    text = "Exportar CSV",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 6. Clear saved data (clean single action, zero source/ad meta line)
            item(key = "data_cleanup") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = preferences.reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dados no aparelho",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Apaga previsões guardadas",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted
                            )
                        }
                        TextButton(
                            onClick = onClearCache,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("clear_cache_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Limpar",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    palette: AtmosphericPalette
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted
        )
    }
}

@Composable
private fun UnitLabel(text: String, palette: AtmosphericPalette) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = palette.textPrimary
    )
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
private fun UnitChip(
    label: String,
    selected: Boolean,
    palette: AtmosphericPalette,
    testTag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, maxLines = 1, softWrap = false) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = palette.accent,
            selectedLabelColor = palette.onAccent,
            containerColor = palette.cardBgAlt,
            labelColor = palette.textPrimary
        ),
        modifier = Modifier.testTag(testTag)
    )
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
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.track
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
