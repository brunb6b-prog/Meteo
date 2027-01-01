package com.example.core.time

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * API 24-safe timezone, ISO date/time, leap-year, and staleness helper.
 * Always resolves timestamps against an explicit location timezone instead of
 * assuming the device's default timezone matches the queried city.
 */
object WeatherTimeNormalizer {

    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")
    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

    fun resolveTimeZone(timezoneId: String?): TimeZone {
        val clean = timezoneId?.trim().orEmpty()
        if (clean.isEmpty() || clean.equals("auto", ignoreCase = true)) return UTC
        val tz = TimeZone.getTimeZone(clean)
        // Android returns GMT silently for unrecognized IDs; guard against accidental mistypes.
        return if (tz.id == "GMT" && !clean.equals("GMT", ignoreCase = true) && !clean.equals("UTC", ignoreCase = true)) {
            UTC
        } else {
            tz
        }
    }

    /** Parses an ISO-8601 date or datetime string into epoch millis using [timezoneId]. */
    fun parseIsoToEpochMs(rawIso: String?, timezoneId: String? = null): Long? {
        val clean = rawIso?.trim().orEmpty()
        if (clean.isEmpty()) return null
        val normalized = clean.replace("Z", "+0000")
            .let { value ->
                // Convert "+HH:MM" / "-HH:MM" offset into RFC-822 "+HHMM" for SimpleDateFormat API 24 compatibility.
                Regex("([+-]\\d{2}):(\\d{2})$").replace(value) { m ->
                    "${m.groupValues[1]}${m.groupValues[2]}"
                }
            }

        val patternsWithTz = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mmZ"
        )
        for (pattern in patternsWithTz) {
            runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.ROOT).apply {
                    isLenient = false
                    timeZone = UTC
                }
                return fmt.parse(normalized)?.time
            }
        }

        val fallbackTz = resolveTimeZone(timezoneId)
        val patternsLocal = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd"
        )
        for (pattern in patternsLocal) {
            runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.ROOT).apply {
                    isLenient = false
                    timeZone = fallbackTz
                }
                return fmt.parse(clean)?.time
            }
        }
        return null
    }

    fun formatHourMinute(epochMs: Long, timezoneId: String? = null): String {
        val fmt = SimpleDateFormat("HH:mm", PT_BR).apply {
            timeZone = resolveTimeZone(timezoneId)
        }
        return fmt.format(Date(epochMs))
    }

    fun formatIsoDate(epochMs: Long, timezoneId: String? = null): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = resolveTimeZone(timezoneId)
        }
        return fmt.format(Date(epochMs))
    }

    fun isLeapYear(year: Int): Boolean {
        return (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    /** Clamps Feb 29 safely to Feb 28 when shifting into a non-leap year. */
    fun safeMonthDayForYear(targetYear: Int, month1Based: Int, dayOfMonth: Int): Pair<Int, Int> {
        val safeMonth = month1Based.coerceIn(1, 12)
        val maxDay = when (safeMonth) {
            2 -> if (isLeapYear(targetYear)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        return safeMonth to dayOfMonth.coerceIn(1, maxDay)
    }

    fun currentYearMonthDay(epochMs: Long, timezoneId: String? = null): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance(resolveTimeZone(timezoneId)).apply {
            timeInMillis = epochMs
        }
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatAgeLabel(fetchedAtEpochMs: Long, nowEpochMs: Long): String {
        if (fetchedAtEpochMs <= 0L) return "Sem atualização"
        val deltaMinutes = ((nowEpochMs - fetchedAtEpochMs).coerceAtLeast(0L) / 60_000L).toInt()
        return when {
            deltaMinutes < 1 -> "Agora"
            deltaMinutes < 60 -> "Há ${deltaMinutes} min"
            deltaMinutes < 24 * 60 -> {
                val hours = deltaMinutes / 60
                if (hours == 1) "Há 1 hora" else "Há $hours horas"
            }
            else -> {
                val days = deltaMinutes / (24 * 60)
                if (days == 1) "Há 1 dia" else "Há $days dias"
            }
        }
    }
}
