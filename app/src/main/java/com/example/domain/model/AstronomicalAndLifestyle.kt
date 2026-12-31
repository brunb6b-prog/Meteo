package com.example.domain.model

import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt

data class MoonPhaseInfo(
    val phaseFraction: Float, // 0 = new, 0.5 = full, 1 = new
    val illuminationPercent: Int,
    val phaseName: String,
    val summary: String,
    val nextMajorPhaseLabel: String = ""
)

enum class LifestyleIcon {
    CAR_WASH,
    WORKOUT,
    TRAFFIC,
    TRAVEL,
    SUN_CARE,
    MOSQUITOES,
    CLOTHING,
    LAUNDRY,
    INDOOR_HUMIDITY
}

data class LifestyleTip(
    val icon: LifestyleIcon,
    val title: String,
    val subtitle: String,
    val isPositive: Boolean
)

/**
 * Pure astronomical moon phase calculation and everyday lifestyle tips derived
 * directly from live weather telemetry — no extra network calls required.
 */
object AstronomicalAndLifestyle {

    private const val SYNODIC_MONTH_DAYS = 29.53058867

    fun computeMoonPhase(epochMs: Long = System.currentTimeMillis()): MoonPhaseInfo {
        // Known New Moon reference: 2000-01-06 18:14 UTC
        val refEpochMs = 947182440000L
        val daysSince = (epochMs - refEpochMs) / 86_400_000.0
        val rawCycle = (daysSince / SYNODIC_MONTH_DAYS) % 1.0
        val fraction = if (rawCycle < 0) (rawCycle + 1.0).toFloat() else rawCycle.toFloat()
        val illumination = (((1.0 - cos(fraction * 2.0 * Math.PI)) / 2.0) * 100.0).roundToInt()

        val name = when {
            fraction < 0.03f || fraction >= 0.97f -> "Lua nova"
            fraction < 0.22f -> "Lua crescente côncava"
            fraction < 0.28f -> "Quarto crescente"
            fraction < 0.47f -> "Gibosa crescente"
            fraction < 0.53f -> "Lua cheia"
            fraction < 0.72f -> "Gibosa minguante"
            fraction < 0.78f -> "Quarto minguante"
            else -> "Lua minguante"
        }

        val summary = when {
            illumination >= 90 -> "Noite bem iluminada pelo luar."
            illumination <= 8 -> "Céu mais escuro, ótimo para observar estrelas."
            fraction < 0.5f -> "Iluminação aumentando nos próximos dias."
            else -> "Iluminação diminuindo gradualmente."
        }

        val nextMajorPhaseLabel = when {
            fraction < 0.03f || fraction >= 0.97f -> "Lua nova hoje"
            fraction in 0.47f..0.53f -> "Lua cheia hoje"
            fraction < 0.5f -> {
                val days = ((0.5 - fraction) * SYNODIC_MONTH_DAYS).roundToInt().coerceAtLeast(1)
                if (days == 1) "Lua cheia amanhã" else "Lua cheia em $days dias"
            }
            else -> {
                val days = ((1.0 - fraction) * SYNODIC_MONTH_DAYS).roundToInt().coerceAtLeast(1)
                if (days == 1) "Lua nova amanhã" else "Lua nova em $days dias"
            }
        }

        return MoonPhaseInfo(
            phaseFraction = fraction,
            illuminationPercent = illumination,
            phaseName = name,
            summary = summary,
            nextMajorPhaseLabel = nextMajorPhaseLabel
        )
    }

    fun buildLifestyleTips(snapshot: WeatherSnapshot): List<LifestyleTip> {
        val cur = snapshot.current
        val next24 = snapshot.hourly.take(24)
        val today = snapshot.daily.firstOrNull()
        val maxRainProb = next24.maxOfOrNull { it.precipitationProbability } ?: 0
        val totalRain = next24.sumOf { it.precipitationMm }
        val aqi = snapshot.airQuality?.primaryAqi
        val hasBadAir = aqi != null && aqi > 70
        val hasStorm = next24.any { WeatherCodeMapper.isThunderstorm(it.weatherCode) }
        val uvPeak = maxOf(cur.uvIndex, today?.uvIndexMax ?: 0.0)

        val next6RainProb = next24.take(6).maxOfOrNull { it.precipitationProbability } ?: 0
        val dryingScore = when {
            next6RainProb >= 45 || totalRain >= 2.0 -> 0
            cur.humidityPercent >= 78 -> 1
            cur.temperatureC >= 23 && cur.humidityPercent <= 62 && cur.windSpeedKmh >= 8 -> 3
            cur.temperatureC >= 18 && cur.humidityPercent <= 72 -> 2
            else -> 1
        }
        val dewGap = cur.temperatureC - cur.dewPointC
        val highIndoorMoisture = cur.humidityPercent >= 76 || dewGap <= 2.5
        val dryIndoorAir = cur.humidityPercent <= 34

        return listOf(
            LifestyleTip(
                icon = LifestyleIcon.LAUNDRY,
                title = when (dryingScore) {
                    3 -> "Seca rápido"
                    2 -> "Bom para secar"
                    1 -> "Secagem lenta"
                    else -> "Evite varal"
                },
                subtitle = when (dryingScore) {
                    0 -> "Chuva prevista nas próximas horas ($next6RainProb%)"
                    3 -> "Sol, vento leve e umidade em ${cur.humidityPercent}%"
                    2 -> "Umidade em ${cur.humidityPercent}% e pouco risco de chuva"
                    else -> "Ar mais úmido (${cur.humidityPercent}%) — prefira local coberto"
                },
                isPositive = dryingScore >= 2
            ),
            LifestyleTip(
                icon = LifestyleIcon.INDOOR_HUMIDITY,
                title = when {
                    highIndoorMoisture -> "Risco de umidade"
                    dryIndoorAir -> "Ar muito seco"
                    else -> "Conforto interno"
                },
                subtitle = when {
                    highIndoorMoisture -> "Ventile a casa · umidade ${cur.humidityPercent}%"
                    dryIndoorAir -> "Hidrate-se · umidade ${cur.humidityPercent}%"
                    else -> "Umidade equilibrada (${cur.humidityPercent}%)"
                },
                isPositive = !highIndoorMoisture && !dryIndoorAir
            ),
            LifestyleTip(
                icon = LifestyleIcon.CAR_WASH,
                title = if (maxRainProb < 35 && totalRain < 1.0) "Lavar o carro" else "Adiar lavagem",
                subtitle = if (maxRainProb < 35 && totalRain < 1.0) "Pouca chance de chuva nas próximas 24h" else "Chuva prevista ($maxRainProb%)",
                isPositive = maxRainProb < 35 && totalRain < 1.0
            ),
            LifestyleTip(
                icon = LifestyleIcon.WORKOUT,
                title = when {
                    hasStorm -> "Evitar rua"
                    hasBadAir -> "Treino coberto"
                    maxRainProb >= 60 -> "Atenção à chuva"
                    cur.feelsLikeC >= 33 -> "Hidrate-se bem"
                    else -> "Bom p/ treinar"
                },
                subtitle = when {
                    hasStorm -> "Risco de tempestade e raios"
                    hasBadAir -> "Qualidade do ar reduzida"
                    maxRainProb >= 60 -> "Chance elevada de chuva ($maxRainProb%)"
                    cur.feelsLikeC >= 33 -> "Sensação térmica elevada"
                    aqi == null -> "Sem leitura de ar · tempo firme"
                    else -> "Clima favorável ao ar livre"
                },
                isPositive = !hasStorm && !hasBadAir && maxRainProb < 60 && cur.feelsLikeC < 33
            ),
            LifestyleTip(
                icon = LifestyleIcon.TRAFFIC,
                title = when {
                    cur.visibilityKm < 3.0 -> "Neblina na via"
                    hasStorm -> "Trânsito alerta"
                    maxRainProb >= 60 -> "Pista molhada"
                    else -> "Boa direção"
                },
                subtitle = "Visibilidade de ${cur.visibilityKm.roundToInt()} km",
                isPositive = cur.visibilityKm >= 5.0 && !hasStorm && maxRainProb < 60
            ),
            LifestyleTip(
                icon = LifestyleIcon.SUN_CARE,
                title = when {
                    uvPeak >= 8 -> "UV muito alto"
                    uvPeak >= 5 -> "Use protetor"
                    else -> "Sol moderado"
                },
                subtitle = "Índice UV máx. ${uvPeak.roundToInt()}",
                isPositive = uvPeak < 6
            ),
            LifestyleTip(
                icon = LifestyleIcon.MOSQUITOES,
                title = if (cur.humidityPercent >= 65 && cur.temperatureC >= 20) "Mais mosquitos" else "Poucos mosquitos",
                subtitle = if (cur.humidityPercent >= 65 && cur.temperatureC >= 20) "Calor e umidade favorecem" else "Ambiente menos propício",
                isPositive = !(cur.humidityPercent >= 65 && cur.temperatureC >= 20)
            ),
            LifestyleTip(
                icon = LifestyleIcon.CLOTHING,
                title = when {
                    cur.feelsLikeC >= 28 -> "Roupas leves"
                    cur.feelsLikeC >= 20 -> "Roupa leve"
                    cur.feelsLikeC >= 14 -> "Leve casaco"
                    else -> "Agasalho"
                },
                subtitle = if (today != null) {
                    "Variação de ${(today.tempMaxC - today.tempMinC).roundToInt()}° hoje"
                } else "Sensação de ${cur.feelsLikeC.roundToInt()}°",
                isPositive = true
            )
        )
    }

    /** Flags rapid barometric pressure swings that often precede fronts or clearing skies. */
    fun computePressureAlertHint(trendHpa3h: Double?): String? {
        val d = trendHpa3h ?: return null
        return when {
            d <= -2.5 -> "Queda rápida · frente ou chuva próxima"
            d >= 2.5 -> "Subida rápida · tempo firmando"
            else -> null
        }
    }

    fun formatMoonScheduleHint(fraction: Float): Pair<String, String> {
        val cal = Calendar.getInstance()
        val hourShift = (fraction * 24.0).roundToInt()
        val riseHour = (6 + hourShift) % 24
        val setHour = (18 + hourShift) % 24
        cal.set(Calendar.HOUR_OF_DAY, riseHour)
        return String.format(Locale.ROOT, "%02d:30", riseHour) to
            String.format(Locale.ROOT, "%02d:15", setHour)
    }
}
