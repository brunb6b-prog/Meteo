package com.example.domain.model

import kotlin.math.roundToInt

/**
 * Computes objective, local preventive weather alerts from validated forecast data.
 * Every alert explicitly carries the disclaimer stating it does not replace official
 * government or emergency agency warnings.
 */
object PreventiveAlertEvaluator {

    const val DEFAULT_DISCLAIMER =
        "Alerta preventivo local — não substitui comunicados oficiais de emergência (Defesa Civil / INMET)."

    fun evaluate(
        snapshot: WeatherSnapshot,
        thresholds: AlertThresholds,
        disclaimer: String = DEFAULT_DISCLAIMER
    ): List<PreventiveAlert> {
        val alerts = mutableListOf<PreventiveAlert>()
        val next24 = snapshot.hourly.take(24)
        if (next24.isEmpty()) return emptyList()

        // 1. Thunderstorm / Lightning
        if (thresholds.stormEnabled) {
            val stormHours = next24.filter { WeatherCodeMapper.isThunderstorm(it.weatherCode) }
            if (stormHours.isNotEmpty()) {
                val first = stormHours.first()
                val severe = stormHours.any { it.weatherCode in setOf(96, 99) }
                alerts.add(
                    PreventiveAlert(
                        id = "prev_storm_${snapshot.locationKey}",
                        type = PreventiveAlertType.THUNDERSTORM,
                        severity = if (severe) AlertSeverity.EXTREME else AlertSeverity.HIGH,
                        headline = if (severe) "Risco de tempestade severa" else "Possibilidade de tempestade e raios",
                        metricDetail = "${stormHours.size}h com instabilidade · a partir das ${first.hourLabel}",
                        windowLabel = "Próximas 24h",
                        guidance = "Evite árvores isoladas, piscinas e áreas abertas. Desconecte aparelhos sensíveis da tomada se notar trovões próximos.",
                        disclaimer = disclaimer
                    )
                )
            }
        }

        // 2. Intense Rain
        if (thresholds.rainEnabled) {
            val hourlyThreshold = thresholds.rainHourlyMmThreshold.toDouble().coerceIn(4.0, 40.0)
            val peakRainHour = next24.maxByOrNull { it.precipitationMm }
            val total24 = next24.sumOf { it.precipitationMm }
            val triggersHourly = peakRainHour != null && peakRainHour.precipitationMm >= hourlyThreshold
            val triggersDaily = total24 >= 35.0
            if (triggersHourly || triggersDaily) {
                val severity = when {
                    (peakRainHour?.precipitationMm ?: 0.0) >= 20.0 || total24 >= 60.0 -> AlertSeverity.HIGH
                    else -> AlertSeverity.MODERATE
                }
                val detail = if (triggersHourly && peakRainHour != null) {
                    "Pico de ${HumanSummaryGenerator.formatPrecipitation(peakRainHour.precipitationMm)}/h às ${peakRainHour.hourLabel} (total ${HumanSummaryGenerator.formatPrecipitation(total24)})"
                } else {
                    "Acumulado previsto de ${HumanSummaryGenerator.formatPrecipitation(total24)} em 24h"
                }
                alerts.add(
                    PreventiveAlert(
                        id = "prev_rain_${snapshot.locationKey}",
                        type = PreventiveAlertType.INTENSE_RAIN,
                        severity = severity,
                        headline = if (severity == AlertSeverity.HIGH) "Volume elevado de chuva" else "Chuva intensa prevista",
                        metricDetail = detail,
                        windowLabel = "Próximas 24h",
                        guidance = "Planeje rotas evitando pontos sujeitos a alagamento e redobre a atenção ao dirigir com visibilidade reduzida.",
                        disclaimer = disclaimer
                    )
                )
            }
        }

        // 3. Strong Wind / Gusts
        if (thresholds.windEnabled) {
            val gustThreshold = thresholds.windGustKmhThreshold.toDouble().coerceIn(30.0, 120.0)
            val peakWindHour = next24.maxByOrNull { maxOf(it.windGustsKmh, it.windSpeedKmh) }
            val peakGust = peakWindHour?.let { maxOf(it.windGustsKmh, it.windSpeedKmh) } ?: 0.0
            if (peakGust >= gustThreshold) {
                val severity = when {
                    peakGust >= 75.0 -> AlertSeverity.HIGH
                    else -> AlertSeverity.MODERATE
                }
                alerts.add(
                    PreventiveAlert(
                        id = "prev_wind_${snapshot.locationKey}",
                        type = PreventiveAlertType.STRONG_WIND,
                        severity = severity,
                        headline = if (severity == AlertSeverity.HIGH) "Rajadas muito fortes de vento" else "Vento forte nas próximas horas",
                        metricDetail = "Rajadas de até ${peakGust.roundToInt()} km/h por volta das ${peakWindHour?.hourLabel ?: "--:--"}",
                        windowLabel = "Próximas 24h",
                        guidance = "Recolha objetos soltos em varandas e janelas e evite estacionar sob árvores ou estruturas metálicas leves.",
                        disclaimer = disclaimer
                    )
                )
            }
        }

        // 4. Extreme Heat / High UV
        if (thresholds.heatUvEnabled) {
            val peakFeels = next24.maxByOrNull { it.feelsLikeC }
            val peakUv = next24.maxByOrNull { it.uvIndex }
            val isHot = (peakFeels?.feelsLikeC ?: 0.0) >= 36.0
            val isExtremeUv = (peakUv?.uvIndex ?: 0.0) >= 8.0

            if (isHot || isExtremeUv) {
                val severity = if ((peakFeels?.feelsLikeC ?: 0.0) >= 40.0 || (peakUv?.uvIndex ?: 0.0) >= 11.0) {
                    AlertSeverity.HIGH
                } else {
                    AlertSeverity.MODERATE
                }
                val parts = mutableListOf<String>()
                if (isHot && peakFeels != null) {
                    parts.add("Sensação de ${peakFeels.feelsLikeC.roundToInt()} °C às ${peakFeels.hourLabel}")
                }
                if (isExtremeUv && peakUv != null) {
                    parts.add("UV ${peakUv.uvIndex.roundToInt()} às ${peakUv.hourLabel}")
                }
                alerts.add(
                    PreventiveAlert(
                        id = "prev_heat_uv_${snapshot.locationKey}",
                        type = PreventiveAlertType.HEAT_UV,
                        severity = severity,
                        headline = when {
                            isHot && isExtremeUv -> "Calor intenso e UV elevado"
                            isHot -> "Sensação térmica elevada"
                            else -> "Índice UV muito alto"
                        },
                        metricDetail = parts.joinToString(" · "),
                        windowLabel = "Próximas 24h",
                        guidance = "Beba água com frequência, evite exposição solar entre 10h e 16h e use protetor solar FPS 50+ se precisar sair.",
                        disclaimer = disclaimer
                    )
                )
            }
        }

        return alerts.sortedByDescending { it.severity.priority }
    }
}
