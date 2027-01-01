package com.example.data.cache

import com.example.core.provenance.DataFreshness
import com.example.core.security.WeatherSecurityValidator
import com.example.domain.model.ForecastModel

enum class WeatherCacheSource(
    val freshTtlMs: Long,
    val staleTtlMs: Long
) {
    FORECAST(freshTtlMs = 20L * 60_000L, staleTtlMs = 6L * 60L * 60_000L),
    AIR_QUALITY(freshTtlMs = 45L * 60_000L, staleTtlMs = 6L * 60L * 60_000L),
    OFFICIAL_ALERTS(freshTtlMs = 10L * 60_000L, staleTtlMs = 3L * 60L * 60_000L),
    RADAR_TIMELINE(freshTtlMs = 5L * 60_000L, staleTtlMs = 30L * 60_000L),
    HISTORICAL_ARCHIVE(freshTtlMs = 24L * 60L * 60_000L, staleTtlMs = 7L * 24L * 60L * 60_000L)
}

/**
 * Centralized stale-while-revalidate cache policy per data source.
 */
object WeatherCachePolicy {

    const val NORMALIZATION_SCHEMA_VERSION = 2

    fun evaluateFreshness(
        source: WeatherCacheSource,
        fetchedAtEpochMs: Long,
        nowEpochMs: Long
    ): DataFreshness {
        if (fetchedAtEpochMs <= 0L) return DataFreshness.UNKNOWN
        val ageMs = (nowEpochMs - fetchedAtEpochMs).coerceAtLeast(0L)
        return when {
            ageMs <= source.freshTtlMs -> DataFreshness.FRESH
            ageMs <= source.staleTtlMs -> DataFreshness.STALE
            else -> DataFreshness.EXPIRED
        }
    }

    fun shouldRevalidate(
        source: WeatherCacheSource,
        fetchedAtEpochMs: Long,
        nowEpochMs: Long,
        forceRefresh: Boolean = false
    ): Boolean {
        if (forceRefresh) return true
        return evaluateFreshness(source, fetchedAtEpochMs, nowEpochMs) != DataFreshness.FRESH
    }
}

/**
 * Deterministic cache key factory incorporating coordinates, model, timezone,
 * and normalization schema version — never relies solely on city names.
 */
object WeatherCacheKeyFactory {

    fun forecastKey(
        latitude: Double,
        longitude: Double,
        model: ForecastModel,
        timezoneId: String = "auto",
        elevationMeters: Int? = null,
        schemaVersion: Int = WeatherCachePolicy.NORMALIZATION_SCHEMA_VERSION
    ): String {
        val coordKey = WeatherSecurityValidator.locationKey(latitude, longitude)
        val tzKey = timezoneId.trim().lowercase().replace(Regex("[^a-z0-9/_+-]"), "_").ifBlank { "auto" }
        val elevPart = elevationMeters?.let { "_e$it" }.orEmpty()
        return "${coordKey}_${model.name.lowercase()}_${tzKey}${elevPart}_v$schemaVersion"
    }

    fun historicalDayKey(
        latitude: Double,
        longitude: Double,
        month: Int,
        dayOfMonth: Int
    ): String {
        val coordKey = WeatherSecurityValidator.locationKey(latitude, longitude)
        return "${coordKey}_m${month.toString().padStart(2, '0')}_d${dayOfMonth.toString().padStart(2, '0')}"
    }
}
