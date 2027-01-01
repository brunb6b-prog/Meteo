package com.example.data.repository

import com.example.core.network.NetworkResilience
import com.example.core.network.ServiceCircuitBreaker
import com.example.core.security.WeatherSecurityValidator
import com.example.data.local.AtmosDao
import com.example.data.local.OfficialAlertEntity
import com.example.data.local.SavedLocationEntity
import com.example.data.local.WeatherSnapshotEntity
import com.example.data.remote.InmetAlertsApi
import com.example.data.remote.NetworkModule
import com.example.data.remote.NwsAlertsApi
import com.example.data.remote.OpenMeteoAirQualityApi
import com.example.data.remote.OpenMeteoArchiveApi
import com.example.data.remote.OpenMeteoForecastApi
import com.example.data.remote.OpenMeteoGeocodingApi
import com.example.data.remote.PhotonGeocodingApi
import com.example.data.remote.dto.OpenMeteoForecastResponse
import com.example.domain.model.AirQualityData
import com.example.domain.model.AlertSeverity
import com.example.domain.model.CitySummary
import com.example.domain.model.CurrentConditions
import com.example.domain.model.DailyForecastPoint
import com.example.domain.model.DefaultLocations
import com.example.domain.model.ForecastConfidence
import com.example.domain.model.ForecastConfidenceEvaluator
import com.example.domain.model.ForecastModel
import com.example.domain.model.HourlyForecastPoint
import com.example.domain.model.MinutelyRainPoint
import com.example.domain.forecast.MultiModelForecastBlender
import com.example.domain.model.AlertLifecycleManager
import com.example.domain.model.OfficialAlert
import com.example.domain.model.OfficialFeedStatus
import com.example.domain.model.WeatherEnsembleBlender
import com.example.domain.model.WeatherLocation
import com.example.domain.model.WeatherSnapshot
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class WeatherFetchResult(
    val snapshot: WeatherSnapshot,
    val offlineNotice: String? = null
)

data class OfficialAlertsResult(
    val status: OfficialFeedStatus,
    val alerts: List<OfficialAlert>,
    val sourceLabel: String,
    val fetchedAtEpochMs: Long
)

class WeatherRepository(
    private val dao: AtmosDao,
    private val forecastApi: OpenMeteoForecastApi = NetworkModule.forecastApi,
    private val airQualityApi: OpenMeteoAirQualityApi = NetworkModule.airQualityApi,
    private val geocodingApi: OpenMeteoGeocodingApi = NetworkModule.geocodingApi,
    private val photonGeocodingApi: PhotonGeocodingApi = NetworkModule.photonGeocodingApi,
    private val nwsAlertsApi: NwsAlertsApi = NetworkModule.nwsAlertsApi,
    private val inmetAlertsApi: InmetAlertsApi = NetworkModule.inmetAlertsApi,
    private val circuitBreaker: ServiceCircuitBreaker = NetworkResilience.defaultBreaker,
    private val archiveApi: OpenMeteoArchiveApi = NetworkModule.archiveApi
) {

    val memoryRepository: WeatherMemoryRepository = WeatherMemoryRepository(dao)
    private val historicalAvgCache = ConcurrentHashMap<String, Double>()
    private val snapshotAdapter = NetworkModule.moshi.adapter(WeatherSnapshot::class.java)
    private val alertsListAdapter = NetworkModule.moshi.adapter<List<OfficialAlert>>(
        Types.newParameterizedType(List::class.java, OfficialAlert::class.java)
    )

    val savedCitySummaries: Flow<List<CitySummary>> = combine(
        dao.observeSavedLocations(),
        dao.observeAllSnapshots()
    ) { locations, snapshots ->
        val snapMap = snapshots.associateBy { it.locationKey }
        locations.map { entity ->
            val key = WeatherSecurityValidator.locationKey(entity.latitude, entity.longitude)
            val cached = snapMap[key]
            val range = cached?.payloadJson?.let(::extractTodayMinMax)
            CitySummary(
                location = entity.toDomain(),
                temperatureC = cached?.currentTempC,
                weatherCode = cached?.weatherCode,
                isDay = cached?.isDay ?: true,
                rainProbabilityNext6h = cached?.rainProbNext6h,
                isPrimary = entity.isPrimary,
                tempMinC = range?.first,
                tempMaxC = range?.second
            )
        }
    }

    private fun extractTodayMinMax(payloadJson: String): Pair<Double, Double>? = runCatching {
        val daily = org.json.JSONObject(payloadJson).optJSONArray("daily") ?: return@runCatching null
        val today = daily.optJSONObject(0) ?: return@runCatching null
        val min = today.optDouble("tempMinC", Double.NaN)
        val max = today.optDouble("tempMaxC", Double.NaN)
        if (min.isNaN() || max.isNaN()) null else (min to max)
    }.getOrNull()

    private data class FetchBundle(
        val forecast: OpenMeteoForecastResponse,
        val airQuality: AirQualityData?,
        val comparison: com.example.data.remote.dto.OpenMeteoModelComparisonResponse?,
        val historicalAvgMaxC: Double?
    )

    private suspend fun fetchHistoricalAvgMaxC(
        locationKey: String,
        latitude: Double,
        longitude: Double,
        timezone: String
    ): Double? {
        val tz = com.example.core.time.WeatherTimeNormalizer.resolveTimeZone(timezone)
        val cal = Calendar.getInstance(tz)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val cacheKey = com.example.data.cache.WeatherCacheKeyFactory.historicalDayKey(
            latitude = latitude,
            longitude = longitude,
            month = month,
            dayOfMonth = day
        )
        historicalAvgCache[cacheKey]?.let { return it }

        val endCal = Calendar.getInstance(tz).apply { add(Calendar.YEAR, -1) }
        val startCal = Calendar.getInstance(tz).apply { add(Calendar.YEAR, -5) }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = tz }
        val resp = archiveApi.getDailyHistorical(
            latitude = latitude,
            longitude = longitude,
            startDate = fmt.format(startCal.time),
            endDate = fmt.format(endCal.time),
            timezone = timezone
        )
        val times = resp.daily?.time.orEmpty()
        val highs = resp.daily?.temperature2mMax.orEmpty()
        val targetDoy = cal.get(Calendar.DAY_OF_YEAR)
        val parseCal = Calendar.getInstance(tz)
        val matching = times.zip(highs).mapNotNull { (iso, maxT) ->
            val validTemp = maxT?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) } ?: return@mapNotNull null
            val parsedDate = runCatching { fmt.parse(iso) }.getOrNull() ?: return@mapNotNull null
            parseCal.time = parsedDate
            val yearDays = if (com.example.core.time.WeatherTimeNormalizer.isLeapYear(parseCal.get(Calendar.YEAR))) 366 else 365
            val doy = parseCal.get(Calendar.DAY_OF_YEAR)
            val rawDiff = kotlin.math.abs(doy - targetDoy)
            val wrapDiff = minOf(rawDiff, yearDays - rawDiff)
            if (wrapDiff <= 4) validTemp else null
        }
        if (matching.isEmpty()) return null
        val sorted = matching.sorted()
        val avg = sorted.average()
        historicalAvgCache[cacheKey] = avg
        return avg
    }

    val cachedSnapshotsByLocationId: Flow<Map<String, WeatherSnapshot>> = combine(
        dao.observeSavedLocations(),
        dao.observeAllSnapshots()
    ) { locations, snapshots ->
        val snapMap = snapshots.associateBy { it.locationKey }
        buildMap {
            for (entity in locations) {
                val key = WeatherSecurityValidator.locationKey(entity.latitude, entity.longitude)
                val cached = snapMap[key] ?: continue
                val parsed = runCatching {
                    snapshotAdapter.fromJson(cached.payloadJson)
                }.getOrNull() ?: continue
                put(
                    entity.id,
                    parsed.copy(
                        location = entity.toDomain(),
                        isFromCache = true
                    )
                )
            }
        }
    }

    suspend fun ensureDefaultLocation(): WeatherLocation = withContext(Dispatchers.IO) {
        val saved = dao.getSavedLocations()
        if (saved.isNotEmpty()) {
            val primary = saved.firstOrNull { it.isPrimary } ?: saved.first()
            return@withContext primary.toDomain()
        }
        val initial = DefaultLocations.SaoPaulo
        saveLocation(initial, makePrimary = true)
        initial
    }

    suspend fun saveLocation(location: WeatherLocation, makePrimary: Boolean = true) =
        withContext(Dispatchers.IO) {
            if (!WeatherSecurityValidator.isValidCoordinates(location.latitude, location.longitude)) {
                return@withContext
            }
            val safeName = WeatherSecurityValidator.sanitizeFeedText(location.name, 80)
                .ifBlank { "Localização" }
            val existing = dao.getSavedLocations().firstOrNull { it.id == location.id }
            val entity = SavedLocationEntity(
                id = location.id,
                name = safeName,
                region = WeatherSecurityValidator.sanitizeFeedText(location.region, 60),
                country = WeatherSecurityValidator.sanitizeFeedText(location.country, 60),
                countryCode = location.countryCode.uppercase(Locale.ROOT).take(4),
                latitude = location.latitude,
                longitude = location.longitude,
                timezone = location.timezone.take(64).ifBlank { "auto" },
                isFromGps = location.isFromGps,
                isPrimary = if (makePrimary) true else (existing?.isPrimary ?: false),
                addedAtEpochMs = existing?.addedAtEpochMs ?: System.currentTimeMillis()
            )
            dao.upsertLocation(entity)
            if (makePrimary) {
                dao.setPrimaryLocation(entity.id)
            }
        }

    suspend fun setPrimaryLocation(locationId: String) = withContext(Dispatchers.IO) {
        dao.setPrimaryLocation(locationId)
    }

    suspend fun deleteLocation(locationId: String) = withContext(Dispatchers.IO) {
        val all = dao.getSavedLocations()
        if (all.size <= 1) return@withContext
        val removingPrimary = all.firstOrNull { it.id == locationId }?.isPrimary == true
        dao.deleteLocationById(locationId)
        dao.deleteSnapshotsByLocationId(locationId)
        pruneOrphanCaches()
        if (removingPrimary) {
            val next = dao.getSavedLocations().firstOrNull()
            if (next != null) dao.setPrimaryLocation(next.id)
        }
    }

    suspend fun pruneOrphanCaches() = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteOrphanSnapshots()
            dao.deleteOrphanOfficialAlerts()
        }
    }

    fun resetNetworkBreakers() {
        circuitBreaker.reset()
    }

    suspend fun getCachedSnapshot(location: WeatherLocation): WeatherSnapshot? =
        withContext(Dispatchers.IO) {
            val key = WeatherSecurityValidator.locationKey(location.latitude, location.longitude)
            val entity = dao.getSnapshot(key) ?: return@withContext null
            runCatching {
                snapshotAdapter.fromJson(entity.payloadJson)?.copy(isFromCache = true)
            }.getOrNull()
        }

    suspend fun fetchWeather(
        location: WeatherLocation,
        forecastModel: ForecastModel = ForecastModel.AUTO,
        forceRefresh: Boolean = false,
        dataSaver: Boolean = false
    ): Result<WeatherFetchResult> =
        withContext(Dispatchers.IO) {
            if (!WeatherSecurityValidator.isValidCoordinates(location.latitude, location.longitude)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid coordinates"))
            }

            if (!forceRefresh) {
                val cached = getCachedSnapshot(location)
                if (cached != null && isSnapshotFresh(
                        fetchedAtEpochMs = cached.fetchedAtEpochMs,
                        cachedModelLabel = cached.modelLabel,
                        requestedModel = forecastModel
                    )
                ) {
                    return@withContext Result.success(
                        WeatherFetchResult(
                            snapshot = cached.copy(isFromCache = false),
                            offlineNotice = null
                        )
                    )
                }
            }

            val key = WeatherSecurityValidator.locationKey(location.latitude, location.longitude)
            val tz = location.timezone.ifBlank { "auto" }
            try {
                val bundle = coroutineScope {
                    val forecastDeferred = async {
                        NetworkResilience.execute(
                            serviceKey = SERVICE_FORECAST,
                            maxAttempts = 2,
                            breaker = circuitBreaker
                        ) {
                            forecastApi.getForecast(
                                latitude = location.latitude,
                                longitude = location.longitude,
                                models = forecastModel.apiParam,
                                timezone = tz
                            )
                        }
                    }
                    val aqiDeferred = async {
                        runCatching {
                            val response = NetworkResilience.execute(
                                serviceKey = SERVICE_AIR_QUALITY,
                                maxAttempts = 2,
                                breaker = circuitBreaker
                            ) {
                                airQualityApi.getAirQuality(
                                    latitude = location.latitude,
                                    longitude = location.longitude,
                                    timezone = tz
                                )
                            }
                            response.current?.let { dto ->
                                val hourlyDto = response.hourly
                                val hourlyTimes = hourlyDto?.time.orEmpty().take(24)
                                val hourlyAqiValues = hourlyDto?.europeanAqi.orEmpty().take(24)
                                val pairedAqi = hourlyTimes.zip(hourlyAqiValues).mapNotNull { (iso, value) ->
                                    val safe = value?.takeIf { it in 0..500 } ?: return@mapNotNull null
                                    extractHourMinute(iso) to safe
                                }
                                val maxPollen = listOfNotNull(
                                    hourlyDto?.grassPollen?.filterNotNull()?.maxOrNull(),
                                    hourlyDto?.birchPollen?.filterNotNull()?.maxOrNull(),
                                    hourlyDto?.ragweedPollen?.filterNotNull()?.maxOrNull()
                                ).maxOrNull()
                                val pollenLabel = when {
                                    maxPollen == null || maxPollen < 1.0 -> null
                                    maxPollen >= 50.0 -> "Alto"
                                    maxPollen >= 15.0 -> "Moderado"
                                    else -> "Baixo"
                                }
                                AirQualityData(
                                    europeanAqi = dto.europeanAqi?.takeIf { it in 0..500 },
                                    usAqi = dto.usAqi?.takeIf { it in 0..500 },
                                    pm25 = dto.pm25?.takeIf { it.isFinite() && it in 0.0..1500.0 },
                                    pm10 = dto.pm10?.takeIf { it.isFinite() && it in 0.0..2000.0 },
                                    ozone = dto.ozone?.takeIf { it.isFinite() && it in 0.0..1000.0 },
                                    dust = dto.dust?.takeIf { it.isFinite() && it in 0.0..2000.0 },
                                    pollenPeakLevel = pollenLabel,
                                    hourlyAqi = pairedAqi.map { it.second },
                                    hourlyAqiLabels = pairedAqi.map { it.first }
                                )
                            }
                        }.getOrNull()
                    }
                    val historicalDeferred = async {
                        if (dataSaver) {
                            null
                        } else {
                            runCatching {
                                fetchHistoricalAvgMaxC(key, location.latitude, location.longitude, tz)
                            }.getOrNull()
                        }
                    }
                    val comparisonDeferred = async {
                        if (dataSaver) {
                            runCatching {
                                forecastApi.getModelComparison(
                                    latitude = location.latitude,
                                    longitude = location.longitude,
                                    hourly = "temperature_2m,precipitation_probability,precipitation",
                                    daily = "temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum",
                                    models = "ecmwf_ifs025,gfs_seamless",
                                    timezone = tz,
                                    forecastDays = 3,
                                    forecastHours = 24
                                )
                            }.getOrNull()
                        } else {
                            runCatching {
                                NetworkResilience.execute(
                                    serviceKey = SERVICE_MODEL_COMPARISON,
                                    maxAttempts = 2,
                                    breaker = circuitBreaker
                                ) {
                                    forecastApi.getModelComparison(
                                        latitude = location.latitude,
                                        longitude = location.longitude,
                                        timezone = tz
                                    )
                                }
                            }.getOrElse {
                                // Graceful fallback to core 2-model comparison if an extended model times out
                                runCatching {
                                    forecastApi.getModelComparison(
                                        latitude = location.latitude,
                                        longitude = location.longitude,
                                        hourly = "temperature_2m,precipitation_probability,precipitation",
                                        daily = "temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum",
                                        models = "ecmwf_ifs025,gfs_seamless",
                                        timezone = tz,
                                        forecastDays = 3,
                                        forecastHours = 24
                                    )
                                }.getOrNull()
                            }
                        }
                    }
                    FetchBundle(
                        forecast = forecastDeferred.await(),
                        airQuality = aqiDeferred.await(),
                        comparison = comparisonDeferred.await(),
                        historicalAvgMaxC = historicalDeferred.await()
                    )
                }

                val todayIso = bundle.forecast.current?.time?.take(10)
                val shouldBlendEnsemble = forecastModel == ForecastModel.AUTO
                val evaluatedConfidence = ForecastConfidenceEvaluator.evaluate(
                    response = bundle.comparison,
                    todayIsoDate = todayIso,
                    consensusApplied = false
                )

                val baseSnapshot = mapAndValidateForecast(
                    locationKey = key,
                    location = location,
                    response = bundle.forecast,
                    airQuality = bundle.airQuality,
                    confidence = evaluatedConfidence,
                    modelLabel = forecastModel.label
                ).copy(historicalAvgMaxC = bundle.historicalAvgMaxC)

                val adaptiveMultipliers = if (shouldBlendEnsemble) {
                    runCatching { memoryRepository.getAdaptiveMultipliers(key) }.getOrDefault(emptyMap())
                } else emptyMap()

                val snapshot = if (shouldBlendEnsemble && evaluatedConfidence != null && evaluatedConfidence.modelsCount >= 2) {
                    MultiModelForecastBlender.blendSnapshot(
                        snapshot = baseSnapshot,
                        comparison = bundle.comparison,
                        confidence = evaluatedConfidence,
                        adaptiveMultipliers = adaptiveMultipliers
                    ).copy(historicalAvgMaxC = bundle.historicalAvgMaxC)
                } else {
                    baseSnapshot
                }

                runCatching { memoryRepository.recordSnapshot(snapshot) }

                val json = snapshotAdapter.toJson(snapshot)
                val rainNext6 = snapshot.hourly.take(6).maxOfOrNull { it.precipitationProbability } ?: 0
                dao.upsertSnapshot(
                    WeatherSnapshotEntity(
                        locationKey = key,
                        locationId = location.id,
                        payloadJson = json,
                        fetchedAtEpochMs = snapshot.fetchedAtEpochMs,
                        currentTempC = snapshot.current.temperatureC,
                        weatherCode = snapshot.current.weatherCode,
                        isDay = snapshot.current.isDay,
                        rainProbNext6h = rainNext6
                    )
                )

                Result.success(WeatherFetchResult(snapshot = snapshot, offlineNotice = null))
            } catch (error: Throwable) {
                val cached = getCachedSnapshot(location)
                if (cached != null) {
                    val safeReason = WeatherSecurityValidator.toUserSafeErrorMessage(error)
                    Result.success(
                        WeatherFetchResult(
                            snapshot = cached,
                            offlineNotice = "Modo offline · $safeReason"
                        )
                    )
                } else {
                    Result.failure(error)
                }
            }
        }

    suspend fun searchCities(rawQuery: String): Result<List<WeatherLocation>> =
        withContext(Dispatchers.IO) {
            val clean = WeatherSecurityValidator.sanitizeSearchQuery(rawQuery)
            if (clean.length < 2) return@withContext Result.success(emptyList())

            val parsed = parseSearchQuery(clean)
            val openMeteoAttempt = runCatching {
                val response = NetworkResilience.execute(
                    serviceKey = SERVICE_GEOCODING,
                    maxAttempts = 2,
                    breaker = circuitBreaker
                ) {
                    geocodingApi.searchCities(query = parsed.placeQuery, count = 20)
                }
                response.results.orEmpty().mapNotNull { dto ->
                    val name = WeatherSecurityValidator.sanitizeFeedText(dto.name, 80)
                    val lat = dto.latitude ?: return@mapNotNull null
                    val lon = dto.longitude ?: return@mapNotNull null
                    if (name.isBlank() || !WeatherSecurityValidator.isValidCoordinates(lat, lon)) {
                        return@mapNotNull null
                    }
                    val countryCode = dto.countryCode.orEmpty().uppercase(Locale.ROOT).take(4)
                    WeatherLocation(
                        id = "geo_${dto.id ?: WeatherSecurityValidator.locationKey(lat, lon)}",
                        name = name,
                        region = WeatherSecurityValidator.sanitizeFeedText(dto.admin1, 60),
                        country = WeatherSecurityValidator.sanitizeFeedText(dto.country, 60),
                        countryCode = countryCode,
                        latitude = lat,
                        longitude = lon,
                        timezone = dto.timezone?.take(64).orEmpty().ifBlank { "auto" }
                    )
                }
            }

            val openMeteoResults = openMeteoAttempt.getOrDefault(emptyList())
            val needsBroaderLookup = openMeteoResults.size < 6 ||
                parsed.regionHint != null ||
                clean.contains(' ') ||
                openMeteoAttempt.isFailure

            val photonAttempt = if (needsBroaderLookup) {
                runCatching {
                    val response = NetworkResilience.execute(
                        serviceKey = SERVICE_PHOTON_GEOCODING,
                        maxAttempts = 2,
                        breaker = circuitBreaker
                    ) {
                        photonGeocodingApi.searchPlaces(query = clean, limit = 12)
                    }
                    response.features.orEmpty().mapNotNull { feature ->
                        val props = feature.properties ?: return@mapNotNull null
                        val coords = feature.geometry?.coordinates ?: return@mapNotNull null
                        if (coords.size < 2) return@mapNotNull null
                        val lon = coords[0]
                        val lat = coords[1]
                        if (!WeatherSecurityValidator.isValidCoordinates(lat, lon)) return@mapNotNull null

                        val primaryName = WeatherSecurityValidator.sanitizeFeedText(
                            props.name ?: props.district ?: props.city ?: props.county,
                            80
                        )
                        if (primaryName.isBlank()) return@mapNotNull null

                        val cityPart = WeatherSecurityValidator.sanitizeFeedText(props.city, 50)
                        val statePart = WeatherSecurityValidator.sanitizeFeedText(props.state, 50)
                        val regionLabel = buildList {
                            if (cityPart.isNotBlank() && !cityPart.equals(primaryName, ignoreCase = true)) {
                                add(cityPart)
                            }
                            if (statePart.isNotBlank()) add(statePart)
                        }.joinToString(", ").take(60)

                        val country = WeatherSecurityValidator.sanitizeFeedText(props.country, 60)
                        val countryCode = props.countryCode.orEmpty().uppercase(Locale.ROOT).take(4)
                        WeatherLocation(
                            id = "osm_${props.osmId ?: WeatherSecurityValidator.locationKey(lat, lon)}",
                            name = primaryName,
                            region = regionLabel,
                            country = country,
                            countryCode = countryCode,
                            latitude = lat,
                            longitude = lon,
                            timezone = "auto"
                        )
                    }
                }
            } else {
                Result.success(emptyList())
            }

            val photonResults = photonAttempt.getOrDefault(emptyList())
            val combined = (openMeteoResults + photonResults)
                .distinctBy { it.id }
                .distinctBy {
                    val latBucket = (it.latitude * 100.0).toInt()
                    val lonBucket = (it.longitude * 100.0).toInt()
                    "${it.name.lowercase(Locale.ROOT)}_${latBucket}_${lonBucket}"
                }

            val normalizedQuery = normalizeForMatch(parsed.placeQuery)
            val ranked = combined.sortedWith(
                compareByDescending<WeatherLocation> { loc ->
                    matchesRegionHint(loc, parsed.regionHint)
                }.thenByDescending { loc ->
                    normalizeForMatch(loc.name) == normalizedQuery
                }.thenByDescending { loc ->
                    normalizeForMatch(loc.name).startsWith(normalizedQuery)
                }.thenByDescending { loc ->
                    loc.countryCode.equals("BR", ignoreCase = true)
                }
            ).take(20)

            if (ranked.isEmpty() && openMeteoAttempt.isFailure && photonAttempt.isFailure) {
                Result.failure(openMeteoAttempt.exceptionOrNull() ?: photonAttempt.exceptionOrNull()!!)
            } else {
                Result.success(ranked)
            }
        }

    private data class ParsedPlaceQuery(
        val placeQuery: String,
        val regionHint: String?
    )

    private fun parseSearchQuery(clean: String): ParsedPlaceQuery {
        // Support "Campinas, SP", "Niterói - RJ", "Uberlândia/MG"
        val split = Regex("^(.+?)\\s*[,\\-/]\\s*([\\p{L}\\s]{2,25})$").find(clean)
        if (split != null) {
            val place = split.groupValues[1].trim()
            val region = split.groupValues[2].trim()
            if (place.length >= 2) {
                return ParsedPlaceQuery(placeQuery = place, regionHint = region)
            }
        }
        return ParsedPlaceQuery(placeQuery = clean, regionHint = null)
    }

    private fun matchesRegionHint(location: WeatherLocation, hint: String?): Boolean {
        if (hint.isNullOrBlank()) return false
        val hintUpper = hint.trim().uppercase(Locale.ROOT)
        val hintNorm = normalizeForMatch(hint)
        val expanded = BR_STATE_NAMES[hintUpper]?.let { normalizeForMatch(it) }
        val regionNorm = normalizeForMatch(location.region)
        val countryNorm = normalizeForMatch(location.country)
        return when {
            expanded != null && regionNorm.contains(expanded) -> true
            regionNorm.contains(hintNorm) -> true
            countryNorm.contains(hintNorm) -> true
            location.countryCode.equals(hintUpper, ignoreCase = true) -> true
            else -> false
        }
    }

    suspend fun fetchOfficialAlerts(
        location: WeatherLocation,
        forceRefresh: Boolean = false
    ): OfficialAlertsResult =
        withContext(Dispatchers.IO) {
            val key = WeatherSecurityValidator.locationKey(location.latitude, location.longitude)
            val now = System.currentTimeMillis()
            val isBrazil = location.countryCode.equals("BR", ignoreCase = true) ||
                (location.latitude in -34.0..5.5 && location.longitude in -74.0..-34.0)
            val isUs = location.countryCode.equals("US", ignoreCase = true) ||
                (location.latitude in 18.0..72.0 && location.longitude in -179.0..-65.0)

            if (!forceRefresh && (isBrazil || isUs)) {
                val cached = dao.getOfficialAlerts(key)
                if (cached != null && isAlertsCacheFresh(cached.fetchedAtEpochMs, now)) {
                    val status = runCatching { OfficialFeedStatus.valueOf(cached.status) }.getOrNull()
                    if (status == OfficialFeedStatus.LOADED || status == OfficialFeedStatus.NONE_ACTIVE) {
                        val parsed = runCatching {
                            alertsListAdapter.fromJson(cached.payloadJson).orEmpty()
                        }.getOrDefault(emptyList())
                        val activeAlerts = AlertLifecycleManager.sanitizeActiveAlerts(
                            alerts = parsed,
                            nowEpochMs = now,
                            timezoneId = location.timezone
                        )
                        val resolvedStatus = if (status == OfficialFeedStatus.LOADED && activeAlerts.isEmpty()) {
                            OfficialFeedStatus.NONE_ACTIVE
                        } else status
                        return@withContext OfficialAlertsResult(
                            status = resolvedStatus,
                            alerts = activeAlerts,
                            sourceLabel = "Avisos oficiais",
                            fetchedAtEpochMs = cached.fetchedAtEpochMs
                        )
                    }
                }
            }

            val result = when {
                isBrazil -> fetchInmetAlerts(location, now)
                isUs -> fetchNwsAlerts(location, now)
                else -> OfficialAlertsResult(
                    status = OfficialFeedStatus.UNAVAILABLE_REGION,
                    alerts = emptyList(),
                    sourceLabel = "Sem avisos oficiais cadastrados para esta região",
                    fetchedAtEpochMs = now
                )
            }

            if (result.status == OfficialFeedStatus.LOADED || result.status == OfficialFeedStatus.NONE_ACTIVE) {
                val activeAlerts = AlertLifecycleManager.sanitizeActiveAlerts(
                    alerts = result.alerts,
                    nowEpochMs = now,
                    timezoneId = location.timezone
                )
                val normalizedResult = result.copy(
                    status = if (result.status == OfficialFeedStatus.LOADED && activeAlerts.isEmpty()) {
                        OfficialFeedStatus.NONE_ACTIVE
                    } else result.status,
                    alerts = activeAlerts
                )
                runCatching {
                    dao.upsertOfficialAlerts(
                        OfficialAlertEntity(
                            locationKey = key,
                            status = normalizedResult.status.name,
                            payloadJson = alertsListAdapter.toJson(activeAlerts),
                            fetchedAtEpochMs = now
                        )
                    )
                    if (activeAlerts.isNotEmpty()) {
                        memoryRepository.recordOfficialAlertsInDiary(key, activeAlerts)
                    }
                }
                return@withContext normalizedResult
            }

            // Fallback to cached official alerts if network failed — never show expired warnings as active
            val cached = dao.getOfficialAlerts(key)
            if (cached != null) {
                val parsed = runCatching {
                    alertsListAdapter.fromJson(cached.payloadJson).orEmpty()
                }.getOrDefault(emptyList())
                val activeAlerts = AlertLifecycleManager.sanitizeActiveAlerts(
                    alerts = parsed,
                    nowEpochMs = now,
                    timezoneId = location.timezone
                )
                val rawStatus = runCatching { OfficialFeedStatus.valueOf(cached.status) }
                    .getOrDefault(OfficialFeedStatus.FEED_ERROR)
                val resolvedStatus = if (rawStatus == OfficialFeedStatus.LOADED && activeAlerts.isEmpty()) {
                    OfficialFeedStatus.NONE_ACTIVE
                } else rawStatus
                return@withContext OfficialAlertsResult(
                    status = resolvedStatus,
                    alerts = activeAlerts,
                    sourceLabel = if (isBrazil || isUs) "Salvo no aparelho (última verificação)" else result.sourceLabel,
                    fetchedAtEpochMs = cached.fetchedAtEpochMs
                )
            }
            result
        }

    private suspend fun fetchInmetAlerts(location: WeatherLocation, now: Long): OfficialAlertsResult {
        return try {
            val response = NetworkResilience.execute(
                serviceKey = SERVICE_INMET_ALERTS,
                maxAttempts = 2,
                breaker = circuitBreaker
            ) {
                inmetAlertsApi.getActiveWarnings()
            }
            val allWarnings = response.hoje.orEmpty() + response.futuro.orEmpty()
            val targetNameNorm = normalizeForMatch(location.name)
            val targetRegionNorm = normalizeForMatch(location.region)

            val matched = allWarnings.mapNotNull { warning ->
                val municipiosRaw = warning.municipios.orEmpty()
                val municipiosNorm = normalizeForMatch(municipiosRaw)
                val estadosNorm = normalizeForMatch(warning.estados.orEmpty())

                val exactMunicipalityMatch = targetNameNorm.length >= 3 &&
                    municipiosNorm.isNotBlank() && (
                    municipiosNorm.split(',', ';', '|', '\n')
                        .any { token -> token.trim() == targetNameNorm } ||
                        (targetNameNorm.length >= 4 &&
                            Regex("\\b${Regex.escape(targetNameNorm)}\\b").containsMatchIn(municipiosNorm))
                    )

                val stateMatch = targetRegionNorm.length >= 2 &&
                    estadosNorm.isNotBlank() &&
                    Regex("\\b${Regex.escape(targetRegionNorm)}\\b").containsMatchIn(estadosNorm)

                when {
                    exactMunicipalityMatch -> warning to true
                    stateMatch -> warning to false
                    else -> null
                }
            }

            val alerts = matched.mapNotNull { (w, isExactMatch) ->
                val title = WeatherSecurityValidator.sanitizeFeedText(w.descricao, 120)
                if (title.isBlank()) return@mapNotNull null
                val severityText = w.severidade.orEmpty().lowercase(Locale.forLanguageTag("pt-BR"))
                val severity = when {
                    severityText.contains("grande perigo") -> AlertSeverity.EXTREME
                    severityText.contains("perigo potencial") -> AlertSeverity.MODERATE
                    severityText.contains("perigo") -> AlertSeverity.HIGH
                    else -> AlertSeverity.MODERATE
                }
                val description = w.riscos.orEmpty()
                    .map { WeatherSecurityValidator.sanitizeFeedText(it, 240) }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Consulte os detalhes completos no comunicado oficial." }
                val instruction = w.instrucoes.orEmpty()
                    .map { WeatherSecurityValidator.sanitizeFeedText(it, 240) }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Siga as orientações da Defesa Civil local." }
                val stableId = w.id?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: "${title.hashCode()}_${w.dataInicio.orEmpty().hashCode()}"

                OfficialAlert(
                    id = "inmet_$stableId",
                    title = title,
                    description = description,
                    instruction = instruction,
                    severity = severity,
                    originAgency = "INMET · Instituto Nacional de Meteorologia",
                    areaLabel = WeatherSecurityValidator.sanitizeFeedText(w.estados ?: location.displayTitle, 100),
                    issuedAtLabel = formatFeedTimestamp(w.dataInicio),
                    expiresAtLabel = formatFeedTimestamp(w.dataFim),
                    safeExternalUrl = WeatherSecurityValidator.validateExternalHttpsUrl(
                        w.link ?: "https://alertas2.inmet.gov.br/"
                    ),
                    isExactLocationMatch = isExactMatch
                )
            }
                .distinctBy { it.id }
                .take(6)

            OfficialAlertsResult(
                status = if (alerts.isNotEmpty()) OfficialFeedStatus.LOADED else OfficialFeedStatus.NONE_ACTIVE,
                alerts = alerts,
                sourceLabel = "Avisos oficiais",
                fetchedAtEpochMs = now
            )
        } catch (_: Throwable) {
            OfficialAlertsResult(
                status = OfficialFeedStatus.FEED_ERROR,
                alerts = emptyList(),
                sourceLabel = "Indisponível no momento",
                fetchedAtEpochMs = now
            )
        }
    }

    private suspend fun fetchNwsAlerts(location: WeatherLocation, now: Long): OfficialAlertsResult {
        return try {
            val point = String.format(Locale.ROOT, "%.4f,%.4f", location.latitude, location.longitude)
            val response = NetworkResilience.execute(
                serviceKey = SERVICE_NWS_ALERTS,
                maxAttempts = 2,
                breaker = circuitBreaker
            ) {
                nwsAlertsApi.getActiveAlerts(point)
            }
            val alerts = response.features.orEmpty().mapNotNull { feature ->
                val p = feature.properties ?: return@mapNotNull null
                val title = WeatherSecurityValidator.sanitizeFeedText(p.event ?: p.headline, 120)
                if (title.isBlank()) return@mapNotNull null
                val severity = when (p.severity?.lowercase(Locale.ROOT)) {
                    "extreme" -> AlertSeverity.EXTREME
                    "severe" -> AlertSeverity.HIGH
                    "moderate" -> AlertSeverity.MODERATE
                    else -> AlertSeverity.LOW
                }
                val stableId = feature.id?.hashCode()?.toString()
                    ?: "${title.hashCode()}_${p.effective.orEmpty().hashCode()}"
                OfficialAlert(
                    id = "nws_$stableId",
                    title = title,
                    description = WeatherSecurityValidator.sanitizeFeedText(p.description ?: p.headline, 500),
                    instruction = WeatherSecurityValidator.sanitizeFeedText(p.instruction, 350)
                        .ifBlank { "Acompanhe as orientações das autoridades locais." },
                    severity = severity,
                    originAgency = WeatherSecurityValidator.sanitizeFeedText(p.senderName, 80)
                        .ifBlank { "National Weather Service (NWS)" },
                    areaLabel = WeatherSecurityValidator.sanitizeFeedText(p.areaDesc ?: location.displayTitle, 100),
                    issuedAtLabel = formatFeedTimestamp(p.effective),
                    expiresAtLabel = formatFeedTimestamp(p.expires),
                    safeExternalUrl = WeatherSecurityValidator.validateExternalHttpsUrl(p.web)
                )
            }
                .distinctBy { it.id }
                .take(6)
            OfficialAlertsResult(
                status = if (alerts.isNotEmpty()) OfficialFeedStatus.LOADED else OfficialFeedStatus.NONE_ACTIVE,
                alerts = alerts,
                sourceLabel = "Avisos oficiais",
                fetchedAtEpochMs = now
            )
        } catch (_: Throwable) {
            OfficialAlertsResult(
                status = OfficialFeedStatus.FEED_ERROR,
                alerts = emptyList(),
                sourceLabel = "Indisponível no momento",
                fetchedAtEpochMs = now
            )
        }
    }

    suspend fun clearLocalCache() = withContext(Dispatchers.IO) {
        dao.clearSnapshots()
        dao.clearOfficialAlerts()
    }

    private fun mapAndValidateForecast(
        locationKey: String,
        location: WeatherLocation,
        response: OpenMeteoForecastResponse,
        airQuality: AirQualityData?,
        confidence: ForecastConfidence?,
        modelLabel: String?
    ): WeatherSnapshot {
        val currentDto = response.current
            ?: throw IllegalArgumentException("Missing current weather payload")
        val tempC = currentDto.temperature2m
            ?: throw IllegalArgumentException("Missing current temperature")
        val feelsC = currentDto.apparentTemperature ?: tempC
        val humidity = currentDto.relativeHumidity2m ?: 50
        val wind = currentDto.windSpeed10m ?: 0.0
        val gusts = currentDto.windGusts10m ?: wind
        val precip = currentDto.precipitation ?: 0.0
        val pressure = currentDto.pressureMsl ?: 1013.0

        require(WeatherSecurityValidator.isPlausibleTemperatureC(tempC)) { "Invalid temp" }
        require(WeatherSecurityValidator.isPlausibleTemperatureC(feelsC)) { "Invalid feelsLike" }
        require(WeatherSecurityValidator.isPlausibleHumidity(humidity.toDouble())) { "Invalid humidity" }
        require(WeatherSecurityValidator.isPlausibleWindKmh(wind)) { "Invalid wind" }
        require(WeatherSecurityValidator.isPlausibleWindKmh(gusts)) { "Invalid gusts" }
        require(WeatherSecurityValidator.isPlausiblePrecipitationMm(precip)) { "Invalid precip" }
        require(WeatherSecurityValidator.isPlausiblePressureHpa(pressure)) { "Invalid pressure" }

        val hourlyDto = response.hourly
        val hourlyTimes = hourlyDto?.time.orEmpty()
        val currentHourPrefix = currentDto.time?.take(13)
        val startIndex = if (currentHourPrefix != null) {
            hourlyTimes.indexOfFirst { it.startsWith(currentHourPrefix) }.coerceAtLeast(0)
        } else 0

        val hourly = hourlyTimes.drop(startIndex).take(36).mapIndexedNotNull { offset, iso ->
            val idx = startIndex + offset
            val t = hourlyDto?.temperature2m?.getOrNull(idx) ?: return@mapIndexedNotNull null
            if (!WeatherSecurityValidator.isPlausibleTemperatureC(t)) return@mapIndexedNotNull null
            val f = hourlyDto.apparentTemperature?.getOrNull(idx)?.takeIf {
                WeatherSecurityValidator.isPlausibleTemperatureC(it)
            } ?: t
            val pProb = (hourlyDto.precipitationProbability?.getOrNull(idx) ?: 0).coerceIn(0, 100)
            val pMm = (hourlyDto.precipitation?.getOrNull(idx) ?: 0.0).coerceIn(0.0, 500.0)
            val wSpeed = (hourlyDto.windSpeed10m?.getOrNull(idx) ?: 0.0).coerceIn(0.0, 450.0)
            val wGust = (hourlyDto.windGusts10m?.getOrNull(idx) ?: wSpeed).coerceIn(0.0, 450.0)
            val uv = (hourlyDto.uvIndex?.getOrNull(idx) ?: 0.0).coerceIn(0.0, 20.0)
            val isDayVal = (hourlyDto.isDay?.getOrNull(idx) ?: 1) == 1
            val hourLabel = if (offset == 0) "Agora" else extractHourMinute(iso)
            val isNow = offset == 0

            HourlyForecastPoint(
                isoTime = iso,
                hourLabel = hourLabel,
                temperatureC = if (isNow) tempC else t,
                feelsLikeC = if (isNow) feelsC else f,
                precipitationProbability = pProb,
                precipitationMm = if (isNow) maxOf(pMm, precip) else pMm,
                weatherCode = if (isNow) (currentDto.weatherCode ?: hourlyDto.weatherCode?.getOrNull(idx) ?: 0) else (hourlyDto.weatherCode?.getOrNull(idx) ?: 0),
                windSpeedKmh = if (isNow) wind else wSpeed,
                windGustsKmh = if (isNow) gusts else wGust,
                uvIndex = uv,
                isDay = if (isNow) ((currentDto.isDay ?: if (isDayVal) 1 else 0) == 1) else isDayVal
            )
        }.distinctBy { it.isoTime }

        val currentDewPoint = hourlyDto?.dewPoint2m?.getOrNull(startIndex)
            ?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }
            ?: computeDewPointMagnusC(tempC, humidity)
        val currentUv = hourlyDto?.uvIndex?.getOrNull(startIndex)
            ?.takeIf { WeatherSecurityValidator.isPlausibleUvIndex(it) } ?: 0.0
        val currentVisibilityKm = (hourlyDto?.visibility?.getOrNull(startIndex) ?: 10_000.0)
            .let { (it / 1000.0).coerceIn(0.1, 100.0) }
        val pressureThreeHoursAgo = if (startIndex >= 3) {
            hourlyDto?.pressureMsl?.getOrNull(startIndex - 3)
                ?.takeIf { WeatherSecurityValidator.isPlausiblePressureHpa(it) }
        } else null
        val pressureTrendHpa3h = pressureThreeHoursAgo?.let { prev ->
            (pressure - prev).coerceIn(-30.0, 30.0)
        }

        val dailyDto = response.daily
        val dailyDates = dailyDto?.time.orEmpty()
        val currentDatePrefix = currentDto.time?.take(10)
        val todayIndex = if (currentDatePrefix != null) {
            dailyDates.indexOfFirst { it.startsWith(currentDatePrefix) }.takeIf { it >= 0 } ?: 0
        } else 0
        val yesterdayTempMaxC = if (todayIndex > 0) {
            dailyDto?.temperature2mMax?.getOrNull(todayIndex - 1)
                ?.takeIf { WeatherSecurityValidator.isPlausibleTemperatureC(it) }
        } else null

        val daily = dailyDates.drop(todayIndex).take(7).mapIndexedNotNull { offset, dateIso ->
            val idx = todayIndex + offset
            val maxT = dailyDto?.temperature2mMax?.getOrNull(idx) ?: return@mapIndexedNotNull null
            val minT = dailyDto.temperature2mMin?.getOrNull(idx) ?: return@mapIndexedNotNull null
            if (!WeatherSecurityValidator.isPlausibleTemperatureC(maxT) ||
                !WeatherSecurityValidator.isPlausibleTemperatureC(minT)
            ) return@mapIndexedNotNull null

            val safeMin = minOf(minT, maxT)
            val safeMax = maxOf(minT, maxT)
            val sunriseIso = dailyDto.sunrise?.getOrNull(idx).orEmpty()
            val sunsetIso = dailyDto.sunset?.getOrNull(idx).orEmpty()
            DailyForecastPoint(
                isoDate = dateIso,
                dayLabel = formatDayLabel(dateIso, offset),
                shortDate = formatShortDate(dateIso),
                weatherCode = dailyDto.weatherCode?.getOrNull(idx) ?: 0,
                tempMaxC = safeMax,
                tempMinC = safeMin,
                feelsLikeMaxC = dailyDto.apparentTemperatureMax?.getOrNull(idx)?.takeIf {
                    WeatherSecurityValidator.isPlausibleTemperatureC(it)
                } ?: safeMax,
                sunriseIso = sunriseIso,
                sunsetIso = sunsetIso,
                sunriseLabel = extractHourMinute(sunriseIso),
                sunsetLabel = extractHourMinute(sunsetIso),
                uvIndexMax = (dailyDto.uvIndexMax?.getOrNull(idx) ?: 0.0).coerceIn(0.0, 20.0),
                precipitationSumMm = (dailyDto.precipitationSum?.getOrNull(idx) ?: 0.0).coerceIn(0.0, 1000.0),
                precipitationProbabilityMax = (dailyDto.precipitationProbabilityMax?.getOrNull(idx) ?: 0).coerceIn(0, 100),
                windSpeedMaxKmh = (dailyDto.windSpeed10mMax?.getOrNull(idx) ?: 0.0).coerceIn(0.0, 450.0),
                windGustsMaxKmh = (dailyDto.windGusts10mMax?.getOrNull(idx) ?: 0.0).coerceIn(0.0, 450.0)
            )
        }.distinctBy { it.isoDate }

        val minutelyDto = response.minutely15
        val minutelyTimes = minutelyDto?.time.orEmpty()
        val currentIso = currentDto.time
        val minutelyStartIndex = if (!currentIso.isNullOrBlank()) {
            val exactOrNext = minutelyTimes.indexOfFirst { it >= currentIso }
            if (exactOrNext >= 0) exactOrNext
            else if (currentHourPrefix != null) {
                minutelyTimes.indexOfFirst { it.startsWith(currentHourPrefix) }.coerceAtLeast(0)
            } else 0
        } else 0
        val minutelyRain = minutelyTimes.drop(minutelyStartIndex).take(12).mapIndexedNotNull { offset, iso ->
            if (iso.isBlank()) return@mapIndexedNotNull null
            val idx = minutelyStartIndex + offset
            val mm = minutelyDto?.precipitation?.getOrNull(idx)
                ?.takeIf { it.isFinite() && it in 0.0..500.0 } ?: 0.0
            val prob = (minutelyDto?.precipitationProbability?.getOrNull(idx) ?: 0).coerceIn(0, 100)
            val code = minutelyDto?.weatherCode?.getOrNull(idx) ?: 0
            val label = if (offset == 0) "Agora" else extractHourMinute(iso)
            MinutelyRainPoint(
                isoTime = iso,
                timeLabel = label,
                precipitationMm = mm,
                precipitationProbability = prob,
                weatherCode = code
            )
        }.distinctBy { it.isoTime }

        val resolvedLocation = location.copy(
            timezone = response.timezone?.take(64).orEmpty().ifBlank { location.timezone }
        )

        return WeatherSnapshot(
            locationKey = locationKey,
            location = resolvedLocation,
            current = CurrentConditions(
                temperatureC = tempC,
                feelsLikeC = feelsC,
                humidityPercent = humidity.coerceIn(0, 100),
                precipitationMm = precip.coerceIn(0.0, 500.0),
                weatherCode = currentDto.weatherCode ?: 0,
                cloudCoverPercent = (currentDto.cloudCover ?: 0).coerceIn(0, 100),
                pressureHpa = pressure,
                windSpeedKmh = wind,
                windGustsKmh = gusts,
                windDirectionDeg = ((currentDto.windDirection10m ?: 0) % 360 + 360) % 360,
                isDay = (currentDto.isDay ?: 1) == 1,
                dewPointC = currentDewPoint,
                uvIndex = currentUv,
                visibilityKm = currentVisibilityKm,
                pressureTrendHpa3h = pressureTrendHpa3h
            ),
            hourly = hourly,
            daily = daily,
            airQuality = airQuality,
            fetchedAtEpochMs = System.currentTimeMillis(),
            sourceName = "Open-Meteo",
            isFromCache = false,
            yesterdayTempMaxC = yesterdayTempMaxC,
            minutelyRain = minutelyRain,
            confidence = confidence,
            modelLabel = modelLabel
        )
    }

    private fun extractHourMinute(iso: String): String {
        val tIndex = iso.indexOf('T')
        if (tIndex >= 0 && iso.length >= tIndex + 6) {
            return iso.substring(tIndex + 1, tIndex + 6)
        }
        return "--:--"
    }

    private fun formatDayLabel(isoDate: String, index: Int): String {
        if (index == 0) return "Hoje"
        if (index == 1) return "Amanhã"
        return runCatching {
            val utc = java.util.TimeZone.getTimeZone("UTC")
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = utc }
            val date = parser.parse(isoDate) ?: return isoDate
            val cal = Calendar.getInstance(utc).apply { time = date }
            when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> "Domingo"
                Calendar.MONDAY -> "Segunda"
                Calendar.TUESDAY -> "Terça"
                Calendar.WEDNESDAY -> "Quarta"
                Calendar.THURSDAY -> "Quinta"
                Calendar.FRIDAY -> "Sexta"
                Calendar.SATURDAY -> "Sábado"
                else -> isoDate
            }
        }.getOrDefault(isoDate)
    }

    /** Magnus-Tetens dew point approximation (accurate within ~0.1 °C for typical weather). */
    private fun computeDewPointMagnusC(tempC: Double, humidityPercent: Int): Double {
        val rh = humidityPercent.coerceIn(1, 100) / 100.0
        val a = 17.27
        val b = 237.7
        val alpha = ((a * tempC) / (b + tempC)) + kotlin.math.ln(rh)
        val dew = (b * alpha) / (a - alpha)
        return if (dew.isFinite()) dew.coerceIn(-95.0, tempC) else tempC
    }

    private fun formatShortDate(isoDate: String): String {
        return runCatching {
            val parts = isoDate.split("-")
            if (parts.size == 3) "${parts[2]}/${parts[1]}" else isoDate
        }.getOrDefault(isoDate)
    }

    private fun formatFeedTimestamp(raw: String?): String {
        if (raw.isNullOrBlank()) return "Horário não informado"
        val clean = raw.replace("T", " ").take(16)
        return WeatherSecurityValidator.sanitizeFeedText(clean, 32)
    }

    private fun normalizeForMatch(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .trim()
    }

    private fun SavedLocationEntity.toDomain(): WeatherLocation = WeatherLocation(
        id = id,
        name = name,
        region = region,
        country = country,
        countryCode = countryCode,
        latitude = latitude,
        longitude = longitude,
        timezone = timezone,
        isFromGps = isFromGps
    )

    companion object {
        const val WEATHER_CACHE_TTL_MS: Long = 10L * 60L * 1000L // 10 minutes
        const val ALERTS_CACHE_TTL_MS: Long = 15L * 60L * 1000L // 15 minutes

        private const val SERVICE_FORECAST = "forecast"
        private const val SERVICE_AIR_QUALITY = "air_quality"
        private const val SERVICE_MODEL_COMPARISON = "model_comparison"
        private const val SERVICE_GEOCODING = "geocoding"
        private const val SERVICE_PHOTON_GEOCODING = "photon_geocoding"
        private const val SERVICE_INMET_ALERTS = "inmet_alerts"
        private const val SERVICE_NWS_ALERTS = "nws_alerts"

        private val BR_STATE_NAMES = mapOf(
            "AC" to "Acre",
            "AL" to "Alagoas",
            "AP" to "Amapá",
            "AM" to "Amazonas",
            "BA" to "Bahia",
            "CE" to "Ceará",
            "DF" to "Distrito Federal",
            "ES" to "Espírito Santo",
            "GO" to "Goiás",
            "MA" to "Maranhão",
            "MT" to "Mato Grosso",
            "MS" to "Mato Grosso do Sul",
            "MG" to "Minas Gerais",
            "PA" to "Pará",
            "PB" to "Paraíba",
            "PR" to "Paraná",
            "PE" to "Pernambuco",
            "PI" to "Piauí",
            "RJ" to "Rio de Janeiro",
            "RN" to "Rio Grande do Norte",
            "RS" to "Rio Grande do Sul",
            "RO" to "Rondônia",
            "RR" to "Roraima",
            "SC" to "Santa Catarina",
            "SP" to "São Paulo",
            "SE" to "Sergipe",
            "TO" to "Tocantins"
        )

        fun isSnapshotFresh(
            fetchedAtEpochMs: Long,
            cachedModelLabel: String?,
            requestedModel: ForecastModel,
            nowMs: Long = System.currentTimeMillis()
        ): Boolean {
            if (fetchedAtEpochMs <= 0L) return false
            val ageMs = nowMs - fetchedAtEpochMs
            if (ageMs < 0L || ageMs >= WEATHER_CACHE_TTL_MS) return false
            return cachedModelLabel == requestedModel.label
        }

        fun isAlertsCacheFresh(
            fetchedAtEpochMs: Long,
            nowMs: Long = System.currentTimeMillis()
        ): Boolean {
            if (fetchedAtEpochMs <= 0L || nowMs < fetchedAtEpochMs) return false
            return !com.example.data.cache.WeatherCachePolicy.shouldRevalidate(
                source = com.example.data.cache.WeatherCacheSource.OFFICIAL_ALERTS,
                fetchedAtEpochMs = fetchedAtEpochMs,
                nowEpochMs = nowMs
            )
        }
    }
}
