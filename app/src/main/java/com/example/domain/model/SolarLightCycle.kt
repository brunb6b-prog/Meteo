package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Natural light cycle phase computed from real astronomical sunrise/sunset
 * and the city's local timezone — replacing binary day/night switches.
 */
enum class LightPhase(val labelPt: String) {
    NIGHT("Noite serena"),
    DAWN("Alvorada"),
    DAY("Luz do dia"),
    GOLDEN_HOUR("Hora dourada"),
    DUSK("Crepúsculo")
}

data class SolarMoment(
    val phase: LightPhase,
    val progress: Float,
    val isDaytime: Boolean,
    val eyebrowLabel: String,
    val sunriseLabel: String?,
    val sunsetLabel: String?
)

object SolarLightCycle {

    private const val MINUTES_PER_DAY = 24 * 60
    private const val DAWN_HALF_WINDOW_MIN = 45
    private const val GOLDEN_BEFORE_SUNSET_MIN = 75
    private const val GOLDEN_AFTER_SUNSET_MIN = 10
    private const val DUSK_END_AFTER_SUNSET_MIN = 55

    /**
     * Computes the living solar moment for a city given today's forecast sunrise/sunset
     * strings (`"2026-12-30T05:32"` or `"05:32"`), timezone id, and fallback `isDay`.
     */
    fun compute(
        sunriseIso: String?,
        sunsetIso: String?,
        sunriseLabel: String?,
        sunsetLabel: String?,
        timezone: String,
        isDayFallback: Boolean,
        category: WeatherCategory = WeatherCategory.CLEAR,
        nowEpochMs: Long = System.currentTimeMillis()
    ): SolarMoment {
        val tz = HumanSummaryGenerator.resolveTimeZone(timezone) ?: TimeZone.getDefault()
        val nowCal = Calendar.getInstance(tz).apply { timeInMillis = nowEpochMs }
        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)

        val sunriseMin = parseMinutesOfDay(sunriseIso, tz)
            ?: parseClockMinutes(sunriseLabel)
        val sunsetMin = parseMinutesOfDay(sunsetIso, tz)
            ?: parseClockMinutes(sunsetLabel)

        val effectiveSunriseLabel = sunriseLabel?.takeIf { it.isNotBlank() && it != "--:--" }
            ?: sunriseMin?.let(::formatMinutes)
        val effectiveSunsetLabel = sunsetLabel?.takeIf { it.isNotBlank() && it != "--:--" }
            ?: sunsetMin?.let(::formatMinutes)

        if (sunriseMin == null || sunsetMin == null || sunsetMin <= sunriseMin) {
            val phase = if (isDayFallback) LightPhase.DAY else LightPhase.NIGHT
            val progress = if (isDayFallback) 0.5f else 0.5f
            return SolarMoment(
                phase = phase,
                progress = progress,
                isDaytime = isDayFallback,
                eyebrowLabel = buildEyebrowLabel(phase, category, nowMinutes),
                sunriseLabel = effectiveSunriseLabel,
                sunsetLabel = effectiveSunsetLabel
            )
        }

        val dawnStart = (sunriseMin - DAWN_HALF_WINDOW_MIN).coerceAtLeast(0)
        val dawnEnd = (sunriseMin + DAWN_HALF_WINDOW_MIN).coerceAtMost(sunsetMin)
        val goldenStart = (sunsetMin - GOLDEN_BEFORE_SUNSET_MIN).coerceAtLeast(dawnEnd)
        val goldenEnd = (sunsetMin + GOLDEN_AFTER_SUNSET_MIN).coerceAtMost(MINUTES_PER_DAY - 1)
        val duskEnd = (sunsetMin + DUSK_END_AFTER_SUNSET_MIN).coerceAtMost(MINUTES_PER_DAY - 1)

        val phase = when {
            nowMinutes in dawnStart..dawnEnd -> LightPhase.DAWN
            nowMinutes in (dawnEnd + 1) until goldenStart -> LightPhase.DAY
            nowMinutes in goldenStart..goldenEnd -> LightPhase.GOLDEN_HOUR
            nowMinutes in (goldenEnd + 1)..duskEnd -> LightPhase.DUSK
            else -> LightPhase.NIGHT
        }

        val isDaytime = nowMinutes in sunriseMin..sunsetMin
        val progress = if (isDaytime) {
            ((nowMinutes - sunriseMin).toFloat() / (sunsetMin - sunriseMin).toFloat()).coerceIn(0f, 1f)
        } else {
            val nightSpan = (MINUTES_PER_DAY - sunsetMin + sunriseMin).coerceAtLeast(1)
            val elapsedNight = if (nowMinutes > sunsetMin) {
                nowMinutes - sunsetMin
            } else {
                (MINUTES_PER_DAY - sunsetMin) + nowMinutes
            }
            (elapsedNight.toFloat() / nightSpan.toFloat()).coerceIn(0f, 1f)
        }

        return SolarMoment(
            phase = phase,
            progress = progress,
            isDaytime = isDaytime,
            eyebrowLabel = buildEyebrowLabel(phase, category, nowMinutes),
            sunriseLabel = effectiveSunriseLabel,
            sunsetLabel = effectiveSunsetLabel
        )
    }

    private fun buildEyebrowLabel(
        phase: LightPhase,
        category: WeatherCategory,
        nowMinutes: Int
    ): String {
        val isStorm = category == WeatherCategory.THUNDERSTORM
        val isRain = category == WeatherCategory.RAIN ||
            category == WeatherCategory.HEAVY_RAIN ||
            category == WeatherCategory.DRIZZLE
        val isFog = category == WeatherCategory.FOG

        return when (phase) {
            LightPhase.DAWN -> when {
                isStorm -> "Alvorada carregada"
                isRain -> "Manhã úmida"
                isFog -> "Névoa ao amanhecer"
                else -> "Alvorada"
            }
            LightPhase.GOLDEN_HOUR -> when {
                isStorm -> "Fim de tarde instável"
                isRain -> "Chuva ao entardecer"
                else -> "Hora dourada"
            }
            LightPhase.DUSK -> when {
                isStorm -> "Noite chegando com chuva"
                isRain -> "Crepúsculo chuvoso"
                else -> "Crepúsculo"
            }
            LightPhase.NIGHT -> when {
                isStorm -> "Noite de temporal"
                isRain -> "Noite chuvosa"
                isFog -> "Noite enevoada"
                nowMinutes < 300 -> "Madrugada serena"
                else -> "Noite serena"
            }
            LightPhase.DAY -> when {
                isStorm -> "Dia instável"
                isRain -> "Dia de chuva"
                isFog -> "Dia sob neblina"
                nowMinutes < 720 -> "Manhã calma"
                nowMinutes < 960 -> "Tarde aberta"
                else -> "Fim de tarde"
            }
        }
    }

    private fun parseMinutesOfDay(iso: String?, tz: TimeZone): Int? {
        if (iso.isNullOrBlank()) return null
        val clean = iso.trim()
        // Fast path for Open-Meteo local ISO format "YYYY-MM-DDTHH:mm"
        val tIndex = clean.indexOf('T')
        if (tIndex >= 8 && clean.length >= tIndex + 6 &&
            !clean.endsWith("Z", ignoreCase = true) &&
            clean.substring(tIndex + 1).none { it == '+' || it == '-' }
        ) {
            return parseClockMinutes(clean.substring(tIndex + 1, tIndex + 6))
        }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mmXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm'Z'"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.ROOT).apply { timeZone = tz }.parse(clean)
            }.getOrNull()
            if (parsed != null) {
                val cal = Calendar.getInstance(tz).apply { time = parsed }
                return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            }
        }
        return if (tIndex >= 0 && clean.length >= tIndex + 6) {
            parseClockMinutes(clean.substring(tIndex + 1, tIndex + 6))
        } else {
            null
        }
    }

    private fun parseClockMinutes(label: String?): Int? {
        if (label.isNullOrBlank()) return null
        val clean = label.trim()
        val parts = clean.split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].take(2).toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun formatMinutes(total: Int): String {
        val h = (total / 60).coerceIn(0, 23)
        val m = (total % 60).coerceIn(0, 59)
        return String.format(Locale.ROOT, "%02d:%02d", h, m)
    }
}
