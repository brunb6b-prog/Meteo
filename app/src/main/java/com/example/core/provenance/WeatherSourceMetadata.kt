package com.example.core.provenance

/**
 * Classifies the epistemic nature of a weather value so the UI never presents
 * forecasts, model estimates, or historical reanalyses as local ground observations.
 */
enum class DataNature(val labelPt: String) {
    OBSERVED("Observado"),
    FORECAST("Previsto"),
    ESTIMATED("Estimado"),
    REANALYSIS("Reanálise histórica"),
    RADAR_OBSERVED("Radar observado"),
    RADAR_EXTRAPOLATED("Radar extrapolado")
}

enum class DataFreshness(val labelPt: String) {
    FRESH("Atualizado"),
    STALE("Desatualizado"),
    EXPIRED("Expirado"),
    UNKNOWN("Sem registro")
}

/**
 * Standardized provenance descriptor attached to weather feeds, caches, and diagnostics.
 */
data class WeatherSourceMetadata(
    val sourceName: String,
    val modelName: String? = null,
    val nature: DataNature,
    val fetchedAtEpochMs: Long,
    val validAtEpochMs: Long? = null,
    val expiresAtEpochMs: Long? = null,
    val timezoneId: String = "UTC",
    val unitLabel: String = "",
    val isValidated: Boolean = true,
    val note: String? = null
) {
    fun freshnessAt(nowEpochMs: Long, staleAfterMs: Long, expireAfterMs: Long): DataFreshness {
        if (fetchedAtEpochMs <= 0L) return DataFreshness.UNKNOWN
        val age = (nowEpochMs - fetchedAtEpochMs).coerceAtLeast(0L)
        if (expiresAtEpochMs != null && nowEpochMs > expiresAtEpochMs) return DataFreshness.EXPIRED
        return when {
            age >= expireAfterMs -> DataFreshness.EXPIRED
            age >= staleAfterMs -> DataFreshness.STALE
            else -> DataFreshness.FRESH
        }
    }
}
