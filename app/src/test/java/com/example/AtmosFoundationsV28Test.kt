package com.example

import com.example.core.provenance.DataFreshness
import com.example.core.provenance.DataNature
import com.example.core.provenance.WeatherSourceMetadata
import com.example.core.time.WeatherTimeNormalizer
import com.example.data.cache.WeatherCacheKeyFactory
import com.example.data.cache.WeatherCachePolicy
import com.example.data.cache.WeatherCacheSource
import com.example.domain.forecast.ForecastVariable
import com.example.domain.forecast.MultiModelForecastBlender
import com.example.domain.forecast.PrecipitationIntensity
import com.example.domain.forecast.PrecipitationNormalizer
import com.example.domain.model.AlertLifecycleManager
import com.example.domain.model.AlertSeverity
import com.example.domain.model.ForecastModel
import com.example.domain.model.OfficialAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AtmosFoundationsV28Test {

    @Test
    fun `precipitation normalizer scales 15-minute volume to mm per hour explicitly`() {
        val result = PrecipitationNormalizer.normalizeInterval(
            probabilityPercent = 75,
            volumeMm = 1.5,
            intervalMinutes = 15
        )
        assertEquals(75, result.probabilityPercent)
        assertEquals(1.5, result.intervalVolumeMm ?: -1.0, 0.001)
        assertEquals(6.0, result.equivalentRateMmPerHour ?: -1.0, 0.001)
        assertEquals(PrecipitationIntensity.MODERATE, result.intensity)
        assertTrue(result.formatVolumeWithUnit().contains("15min"))
        assertTrue(result.formatRateMmPerHour().contains("mm/h"))
    }

    @Test
    fun `precipitation normalizer rejects implausible or missing values without turning null into zero`() {
        val missing = PrecipitationNormalizer.normalizeInterval(null, null, 60)
        assertNull(missing.probabilityPercent)
        assertNull(missing.intervalVolumeMm)
        assertNull(missing.equivalentRateMmPerHour)
        assertEquals("—", missing.formatVolumeWithUnit())

        val invalid = PrecipitationNormalizer.normalizeInterval(140, -5.0, 60)
        assertEquals(100, invalid.probabilityPercent)
        assertNull(invalid.intervalVolumeMm)

        assertNull(PrecipitationNormalizer.sumValidVolumes(listOf(null, Double.NaN, -1.0)))
        assertEquals(4.5, PrecipitationNormalizer.sumValidVolumes(listOf(1.5, null, 3.0)) ?: -1.0, 0.001)
    }

    @Test
    fun `multi-model blender uses variable-specific bounded weights and normalizes cleanly`() {
        val shortTempIcon = MultiModelForecastBlender.baseWeightFor("icon", ForecastVariable.TEMPERATURE, isShortRange = true)
        val shortRainIcon = MultiModelForecastBlender.baseWeightFor("icon", ForecastVariable.PRECIPITATION_PROBABILITY, isShortRange = true)
        assertTrue(shortRainIcon > shortTempIcon)

        val longTempEcmwf = MultiModelForecastBlender.baseWeightFor("ecmwf", ForecastVariable.TEMPERATURE, isShortRange = false)
        assertTrue(longTempEcmwf in 0.05..0.60)

        val normalized = MultiModelForecastBlender.normalizeWeights(listOf("ecmwf" to 0.9, "gfs" to 0.01))
        val sum = normalized.sumOf { it.second }
        assertTrue(abs(sum - 1.0) < 0.0001)
    }

    @Test
    fun `time normalizer handles leap years offsets and invalid timezones safely`() {
        assertTrue(WeatherTimeNormalizer.isLeapYear(2024))
        assertFalse(WeatherTimeNormalizer.isLeapYear(2026))
        assertEquals(2 to 28, WeatherTimeNormalizer.safeMonthDayForYear(2025, 2, 29))
        assertEquals(2 to 29, WeatherTimeNormalizer.safeMonthDayForYear(2024, 2, 29))

        val utc = WeatherTimeNormalizer.resolveTimeZone("Invalid/Zone_XYZ")
        assertEquals("UTC", utc.id)

        val parsed = WeatherTimeNormalizer.parseIsoToEpochMs("2026-12-31T15:00:00-03:00")
        assertTrue(parsed != null)
        assertEquals("18:00", WeatherTimeNormalizer.formatHourMinute(parsed!!, "UTC"))
        assertEquals("15:00", WeatherTimeNormalizer.formatHourMinute(parsed, "America/Sao_Paulo"))

        val now = 1_700_000_000_000L
        assertEquals("Agora", WeatherTimeNormalizer.formatAgeLabel(now - 20_000L, now))
        assertEquals("Há 5 min", WeatherTimeNormalizer.formatAgeLabel(now - 5 * 60_000L, now))
        assertEquals("Há 2 horas", WeatherTimeNormalizer.formatAgeLabel(now - 2 * 60 * 60_000L, now))
    }

    @Test
    fun `cache policy evaluates fresh stale expired states and builds deterministic keys`() {
        val now = 1_700_000_000_000L
        assertEquals(DataFreshness.FRESH, WeatherCachePolicy.evaluateFreshness(WeatherCacheSource.FORECAST, now - 5 * 60_000L, now))
        assertEquals(DataFreshness.STALE, WeatherCachePolicy.evaluateFreshness(WeatherCacheSource.FORECAST, now - 60 * 60_000L, now))
        assertEquals(DataFreshness.EXPIRED, WeatherCachePolicy.evaluateFreshness(WeatherCacheSource.FORECAST, now - 10 * 60 * 60_000L, now))
        assertTrue(WeatherCachePolicy.shouldRevalidate(WeatherCacheSource.FORECAST, now - 60 * 60_000L, now))
        assertFalse(WeatherCachePolicy.shouldRevalidate(WeatherCacheSource.FORECAST, now - 60_000L, now))

        val k1 = WeatherCacheKeyFactory.forecastKey(-23.5505, -46.6333, ForecastModel.AUTO, "America/Sao_Paulo")
        val k2 = WeatherCacheKeyFactory.forecastKey(-23.5505, -46.6333, ForecastModel.ECMWF, "America/Sao_Paulo")
        assertNotEquals(k1, k2)
        assertTrue(k1.contains("_v${WeatherCachePolicy.NORMALIZATION_SCHEMA_VERSION}"))
    }

    @Test
    fun `source metadata evaluates freshness based on expiry timestamp and age`() {
        val now = 1_700_000_000_000L
        val meta = WeatherSourceMetadata(
            sourceName = "Open-Meteo",
            nature = DataNature.FORECAST,
            fetchedAtEpochMs = now - 2 * 60_000L,
            expiresAtEpochMs = now - 1_000L
        )
        assertEquals(DataFreshness.EXPIRED, meta.freshnessAt(now, 10 * 60_000L, 60 * 60_000L))
    }

    @Test
    fun `alert lifecycle manager deduplicates by fingerprint and drops expired alerts`() {
        val now = WeatherTimeNormalizer.parseIsoToEpochMs("2026-12-31T15:00:00Z")!!
        val active1 = OfficialAlert(
            id = "a1",
            title = "Tempestade Severa",
            description = "Desc",
            instruction = "Inst",
            severity = AlertSeverity.HIGH,
            originAgency = "INMET",
            areaLabel = "São Paulo",
            issuedAtLabel = "2026-12-31T12:00:00Z",
            expiresAtLabel = "2026-12-31T20:00:00Z",
            safeExternalUrl = null
        )
        val duplicateWithDifferentId = active1.copy(id = "a2")
        val expired = active1.copy(
            id = "a3",
            title = "Vento Forte",
            expiresAtLabel = "2026-12-31T14:00:00Z"
        )
        val extreme = active1.copy(
            id = "a4",
            title = "Risco Extremo",
            severity = AlertSeverity.EXTREME,
            expiresAtLabel = "2026-12-31T22:00:00Z"
        )

        val result = AlertLifecycleManager.sanitizeActiveAlerts(
            alerts = listOf(active1, duplicateWithDifferentId, expired, extreme),
            nowEpochMs = now
        )
        assertEquals(2, result.size)
        assertEquals("a4", result.first().id)
        assertEquals("a1", result.last().id)
    }
}
