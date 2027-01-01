package com.example.data.repository

import com.example.core.time.WeatherTimeNormalizer
import com.example.data.local.AtmosDao
import com.example.data.local.ForecastArchiveEntity
import com.example.data.local.WeatherDiaryEntity
import com.example.data.local.WeatherObservationEntity
import com.example.domain.model.OfficialAlert
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import com.example.domain.verification.ForecastVerificationEngine
import com.example.domain.verification.LocalForecastSkillEngine
import com.example.domain.verification.ModelSkillSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class MemoryDiagnostics(
    val observationCount: Int = 0,
    val forecastArchiveCount: Int = 0,
    val verificationCount: Int = 0
)

/**
 * Coordinates local Weather Memory (observations, forecast archive, verification, diary)
 * in Room with bounded retention to protect device storage.
 */
class WeatherMemoryRepository(
    private val dao: AtmosDao
) {
    private val retentionCutoffMs: Long
        get() = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L

    suspend fun recordSnapshot(snapshot: WeatherSnapshot) = withContext(Dispatchers.IO) {
        val now = snapshot.fetchedAtEpochMs
        val validHourKey = currentHourBucket(snapshot.fetchedAtEpochMs, snapshot.location.timezone)
        val previous = dao.getRecentObservations(snapshot.locationKey, limit = 1).firstOrNull()

        val obs = WeatherObservationEntity(
            locationKey = snapshot.locationKey,
            observedAtEpochMs = now,
            validHourKey = validHourKey,
            temperatureC = snapshot.current.temperatureC,
            windSpeedKmh = snapshot.current.windSpeedKmh,
            precipitationMm = snapshot.current.precipitationMm,
            weatherCode = snapshot.current.weatherCode,
            humidityPercent = snapshot.current.humidityPercent,
            pressureHpa = snapshot.current.pressureHpa,
            sourceName = snapshot.sourceName
        )
        dao.insertObservation(obs)

        // Verify any archived forecasts targeting this exact location & hour bucket
        val pendingForecasts = dao.getUnverifiedForecastsForHour(snapshot.locationKey, validHourKey)
        if (pendingForecasts.isNotEmpty()) {
            val verifiedRows = ForecastVerificationEngine.verify(pendingForecasts, obs, now)
            if (verifiedRows.isNotEmpty()) {
                dao.insertVerifications(verifiedRows)
                dao.markForecastsVerified(pendingForecasts.map { it.id })
            }
        }

        // Archive upcoming hourly points (next 24h) for future verification
        val modelTag = snapshot.modelLabel?.trim().orEmpty().ifBlank { "AUTO" }
        val archiveRows = snapshot.hourly.drop(1).take(24).mapIndexed { index, pt ->
            ForecastArchiveEntity(
                locationKey = snapshot.locationKey,
                modelName = modelTag,
                generatedAtEpochMs = now,
                validHourKey = pt.isoTime.take(13),
                horizonHours = index + 1,
                tempC = pt.temperatureC,
                windSpeedKmh = pt.windSpeedKmh,
                rainProbPercent = pt.precipitationProbability,
                rainMm = pt.precipitationMm
            )
        }
        if (archiveRows.isNotEmpty()) {
            dao.insertForecastArchive(archiveRows)
        }

        // Auto-record meaningful diary events (avoid spam on minor swings)
        recordAutoDiaryEvents(snapshot, previous, now)

        // Keep storage bounded to 30 days
        val cutoff = retentionCutoffMs
        dao.pruneObservationsBefore(cutoff)
        dao.pruneForecastArchiveBefore(cutoff)
        dao.pruneVerificationsBefore(cutoff)
        dao.pruneDiaryBefore(cutoff)
    }

    suspend fun recordOfficialAlertsInDiary(locationKey: String, alerts: List<OfficialAlert>) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            alerts.take(3).forEach { alert ->
                dao.upsertDiaryEntry(
                    WeatherDiaryEntity(
                        id = "alert_${locationKey}_${alert.id.take(40)}",
                        locationKey = locationKey,
                        recordedAtEpochMs = now,
                        category = "ALERTA",
                        title = alert.title.take(64),
                        detail = "${alert.originAgency} · ${alert.areaLabel}".take(120),
                        isOfficial = true
                    )
                )
            }
        }

    fun observeDiary(locationKey: String): Flow<List<WeatherDiaryEntity>> =
        dao.observeDiaryEntries(locationKey, limit = 25)

    suspend fun getSkillSummaries(locationKey: String): List<ModelSkillSummary> =
        withContext(Dispatchers.IO) {
            LocalForecastSkillEngine.summarizeByModel(dao.getVerificationsForLocation(locationKey))
        }

    suspend fun getAdaptiveMultipliers(locationKey: String): Map<String, Double> =
        withContext(Dispatchers.IO) {
            LocalForecastSkillEngine.computeSafeAdaptiveMultipliers(getSkillSummaries(locationKey))
        }

    suspend fun getDiagnostics(): MemoryDiagnostics = withContext(Dispatchers.IO) {
        MemoryDiagnostics(
            observationCount = dao.countObservations(),
            forecastArchiveCount = dao.countForecastArchive(),
            verificationCount = dao.countVerifications()
        )
    }

    private suspend fun recordAutoDiaryEvents(
        snapshot: WeatherSnapshot,
        previous: WeatherObservationEntity?,
        now: Long
    ) {
        val dayKey = WeatherTimeNormalizer.formatIsoDate(now, snapshot.location.timezone)
        val cur = snapshot.current
        val rainingNow = cur.precipitationMm >= 0.3 || WeatherCodeMapper.isRainy(cur.weatherCode)
        val wasRaining = previous != null && (previous.precipitationMm >= 0.3 || WeatherCodeMapper.isRainy(previous.weatherCode))

        if (rainingNow && !wasRaining) {
            dao.upsertDiaryEntry(
                WeatherDiaryEntity(
                    id = "rain_${snapshot.locationKey}_$dayKey",
                    locationKey = snapshot.locationKey,
                    recordedAtEpochMs = now,
                    category = "CHUVA",
                    title = "Início de chuva observado",
                    detail = "${WeatherCodeMapper.toLabel(cur.weatherCode, cur.isDay)} · ${String.format(Locale.forLanguageTag("pt-BR"), "%.1f", cur.precipitationMm)} mm",
                    isOfficial = false
                )
            )
        }

        if (previous != null) {
            val tempDelta = cur.temperatureC - previous.temperatureC
            if (abs(tempDelta) >= 4.0) {
                val verb = if (tempDelta > 0) "subiu" else "caiu"
                dao.upsertDiaryEntry(
                    WeatherDiaryEntity(
                        id = "temp_${snapshot.locationKey}_${dayKey}_${if (tempDelta > 0) "up" else "down"}",
                        locationKey = snapshot.locationKey,
                        recordedAtEpochMs = now,
                        category = "TEMPERATURA",
                        title = "Temperatura $verb ${abs(tempDelta).roundToInt()}°",
                        detail = "De ${previous.temperatureC.roundToInt()}° para ${cur.temperatureC.roundToInt()}°",
                        isOfficial = false
                    )
                )
            }

            val windDelta = cur.windSpeedKmh - previous.windSpeedKmh
            if (windDelta >= 15.0) {
                dao.upsertDiaryEntry(
                    WeatherDiaryEntity(
                        id = "wind_${snapshot.locationKey}_$dayKey",
                        locationKey = snapshot.locationKey,
                        recordedAtEpochMs = now,
                        category = "VENTO",
                        title = "Vento ganhou força",
                        detail = "Aumento para ${cur.windSpeedKmh.roundToInt()} km/h",
                        isOfficial = false
                    )
                )
            }
        }
    }

    private fun currentHourBucket(epochMs: Long, timezone: String): String {
        val date = WeatherTimeNormalizer.formatIsoDate(epochMs, timezone)
        val hour = WeatherTimeNormalizer.formatHourMinute(epochMs, timezone).take(2)
        return "${date}T$hour"
    }
}
