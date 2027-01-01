package com.example.domain.model

import com.squareup.moshi.JsonClass

enum class TemperatureUnit(val symbol: String, val label: String) {
    CELSIUS("°C", "Celsius (°C)"),
    FAHRENHEIT("°F", "Fahrenheit (°F)")
}

enum class WindUnit(val symbol: String, val label: String) {
    KMH("km/h", "km/h"),
    MS("m/s", "m/s")
}

enum class PressureUnit(val symbol: String, val label: String) {
    HPA("hPa", "Hectopascal (hPa)"),
    MMHG("mmHg", "Milímetro de mercúrio (mmHg)")
}

enum class VisibilityUnit(val symbol: String, val label: String) {
    KM("km", "Quilômetros (km)"),
    MI("mi", "Milhas (mi)")
}

enum class ForecastModel(val apiParam: String?, val label: String, val description: String) {
    AUTO(null, "Automático", "Consenso ponderado de 4 modelos globais (Europeu, Alemão, Americano e Canadense) com filtro de divergências."),
    ECMWF("ecmwf_ifs025", "Europeu", "Muito consistente na tendência geral."),
    GFS("gfs_seamless", "Americano", "Bom para acompanhar frentes frias."),
    ICON("icon_seamless", "Alemão", "Bom detalhamento em curto prazo.")
}

enum class ConfidenceLevel(val label: String) {
    HIGH("Alta"),
    MEDIUM("Média"),
    LOW("Incerta")
}

enum class WeatherCategory {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    HEAVY_RAIN,
    THUNDERSTORM,
    SNOW
}

enum class AlertSeverity(val label: String, val priority: Int) {
    LOW("Atenção leve", 1),
    MODERATE("Atenção", 2),
    HIGH("Alerta", 3),
    EXTREME("Severo", 4)
}

enum class PreventiveAlertType(val title: String) {
    INTENSE_RAIN("Chuva intensa prevista"),
    THUNDERSTORM("Risco de tempestade e raios"),
    HEAT_UV("Calor ou UV elevado"),
    STRONG_WIND("Vento forte ou rajadas")
}

enum class OfficialFeedStatus {
    LOADED,
    NONE_ACTIVE,
    UNAVAILABLE_REGION,
    FEED_ERROR
}

@JsonClass(generateAdapter = true)
data class WeatherLocation(
    val id: String,
    val name: String,
    val region: String = "",
    val country: String = "",
    val countryCode: String = "",
    val latitude: Double,
    val longitude: Double,
    val timezone: String = "auto",
    val isFromGps: Boolean = false
) {
    val displayTitle: String
        get() = if (region.isNotBlank()) "$name, $region" else name

    val shortSubtitle: String
        get() = listOf(region, country).filter { it.isNotBlank() }.joinToString(" · ")
}

@JsonClass(generateAdapter = true)
data class CurrentConditions(
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val precipitationMm: Double,
    val weatherCode: Int,
    val cloudCoverPercent: Int,
    val pressureHpa: Double,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val windDirectionDeg: Int,
    val isDay: Boolean,
    val dewPointC: Double = 0.0,
    val uvIndex: Double = 0.0,
    val visibilityKm: Double = 10.0,
    val pressureTrendHpa3h: Double? = null
)

@JsonClass(generateAdapter = true)
data class HourlyForecastPoint(
    val isoTime: String,
    val hourLabel: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val precipitationProbability: Int,
    val precipitationMm: Double,
    val weatherCode: Int,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val uvIndex: Double,
    val isDay: Boolean
)

@JsonClass(generateAdapter = true)
data class DailyForecastPoint(
    val isoDate: String,
    val dayLabel: String,
    val shortDate: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val feelsLikeMaxC: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val sunriseLabel: String,
    val sunsetLabel: String,
    val uvIndexMax: Double,
    val precipitationSumMm: Double,
    val precipitationProbabilityMax: Int,
    val windSpeedMaxKmh: Double,
    val windGustsMaxKmh: Double
)

@JsonClass(generateAdapter = true)
data class AirQualityData(
    val europeanAqi: Int?,
    val usAqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    val ozone: Double?,
    val dust: Double? = null,
    val pollenPeakLevel: String? = null,
    val hourlyAqi: List<Int> = emptyList(),
    val hourlyAqiLabels: List<String> = emptyList()
) {
    val primaryAqi: Int?
        get() = europeanAqi ?: usAqi
}

@JsonClass(generateAdapter = true)
data class MinutelyRainPoint(
    val isoTime: String,
    val timeLabel: String,
    val precipitationMm: Double,
    val precipitationProbability: Int,
    val weatherCode: Int
)

@JsonClass(generateAdapter = true)
data class ModelForecastSummary(
    val id: String,
    val label: String,
    val shortCode: String,
    val weight: Double,
    val tempMaxC: Double,
    val tempMinC: Double? = null,
    val rainProb: Int? = null,
    val rainSumMm: Double? = null,
    val windMaxKmh: Double? = null,
    val windGustMaxKmh: Double? = null,
    val isOutlier: Boolean = false
)

@JsonClass(generateAdapter = true)
data class ConfidenceMetricBreakdown(
    val temperatureScore: Int,
    val rainScore: Int,
    val windScore: Int? = null,
    val hourlyStabilityScore: Int? = null,
    val coveragePercent: Int
)

@JsonClass(generateAdapter = true)
data class DayConfidence(
    val isoDate: String,
    val scorePercent: Int,
    val level: ConfidenceLevel,
    val modelsCount: Int,
    val tempSpreadC: Double,
    val rainProbSpread: Int,
    val rainSumSpreadMm: Double,
    val windSpreadKmh: Double,
    val consensusTempMaxC: Double? = null,
    val consensusTempMinC: Double? = null,
    val consensusRainProb: Int? = null,
    val consensusRainSumMm: Double? = null
)

@JsonClass(generateAdapter = true)
data class ForecastConfidence(
    val level: ConfidenceLevel,
    val summary: String,
    val tempDiffC: Double,
    val rainProbDiff: Int,
    val primaryModelTempMaxC: Double?,
    val secondaryModelTempMaxC: Double?,
    val primaryModelRainProb: Int?,
    val secondaryModelRainProb: Int?,
    val scorePercent: Int = when (level) {
        ConfidenceLevel.HIGH -> 86
        ConfidenceLevel.MEDIUM -> 64
        ConfidenceLevel.LOW -> 38
    },
    val dataCoveragePercent: Int = 100,
    val modelsCount: Int = 2,
    val rainSumDiffMm: Double = 0.0,
    val tempMinDiffC: Double = 0.0,
    val windDiffKmh: Double = 0.0,
    val models: List<ModelForecastSummary> = emptyList(),
    val dailyConfidence: List<DayConfidence> = emptyList(),
    val breakdown: ConfidenceMetricBreakdown? = null,
    val consensusApplied: Boolean = false,
    val outlierModelLabel: String? = null
)

@JsonClass(generateAdapter = true)
data class WeatherSnapshot(
    val locationKey: String,
    val location: WeatherLocation,
    val current: CurrentConditions,
    val hourly: List<HourlyForecastPoint>,
    val daily: List<DailyForecastPoint>,
    val airQuality: AirQualityData?,
    val fetchedAtEpochMs: Long,
    val sourceName: String = "Open-Meteo",
    val isFromCache: Boolean = false,
    val yesterdayTempMaxC: Double? = null,
    val minutelyRain: List<MinutelyRainPoint> = emptyList(),
    val confidence: ForecastConfidence? = null,
    val modelLabel: String? = null,
    val historicalAvgMaxC: Double? = null
)

@JsonClass(generateAdapter = true)
data class OfficialAlert(
    val id: String,
    val title: String,
    val description: String,
    val instruction: String,
    val severity: AlertSeverity,
    val originAgency: String,
    val areaLabel: String,
    val issuedAtLabel: String,
    val expiresAtLabel: String,
    val safeExternalUrl: String?,
    val isExactLocationMatch: Boolean = true
)

data class PreventiveAlert(
    val id: String,
    val type: PreventiveAlertType,
    val severity: AlertSeverity,
    val headline: String,
    val metricDetail: String,
    val windowLabel: String,
    val guidance: String,
    val disclaimer: String
)

data class AlertThresholds(
    val notificationsEnabled: Boolean = false,
    val dailySummaryEnabled: Boolean = true,
    val morningSummaryHour: Int = 7,
    val weeklyForecastEnabled: Boolean = false,
    val ongoingLiveEnabled: Boolean = false,
    val rainSoonEnabled: Boolean = true,
    val rainEnabled: Boolean = true,
    val stormEnabled: Boolean = true,
    val heatUvEnabled: Boolean = true,
    val windEnabled: Boolean = true,
    val rainHourlyMmThreshold: Float = 8f,
    val windGustKmhThreshold: Float = 50f
)

data class UserPreferences(
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    val pressureUnit: PressureUnit = PressureUnit.HPA,
    val visibilityUnit: VisibilityUnit = VisibilityUnit.KM,
    val reducedMotion: Boolean = false,
    val compactTodayLayout: Boolean = false,
    val backgroundSyncEnabled: Boolean = true,
    val translucentWidgets: Boolean = true,
    val forecastModel: ForecastModel = ForecastModel.AUTO,
    val alertThresholds: AlertThresholds = AlertThresholds(),
    val selectedLocationId: String? = null,
    val dataSaverEnabled: Boolean = false
)

data class CitySummary(
    val location: WeatherLocation,
    val temperatureC: Double? = null,
    val weatherCode: Int? = null,
    val isDay: Boolean = true,
    val rainProbabilityNext6h: Int? = null,
    val isPrimary: Boolean = false,
    val tempMinC: Double? = null,
    val tempMaxC: Double? = null
)

sealed class ForecastUiState {
    data object Loading : ForecastUiState()
    data class Success(
        val snapshot: WeatherSnapshot,
        val isRefreshing: Boolean = false,
        val offlineNotice: String? = null
    ) : ForecastUiState()
    data class Error(val userMessage: String) : ForecastUiState()
}

data class RainWindowInfo(
    val hasRainSoon: Boolean,
    val headline: String,
    val peakTimeLabel: String?,
    val peakProbability: Int,
    val totalVolumeMm: Double
)

object DefaultLocations {
    val SaoPaulo = WeatherLocation(
        id = "br_sao_paulo",
        name = "São Paulo",
        region = "SP",
        country = "Brasil",
        countryCode = "BR",
        latitude = -23.5505,
        longitude = -46.6333,
        timezone = "America/Sao_Paulo"
    )

    val SuggestedCities = listOf(
        SaoPaulo,
        WeatherLocation(
            id = "br_rio",
            name = "Rio de Janeiro",
            region = "RJ",
            country = "Brasil",
            countryCode = "BR",
            latitude = -22.9068,
            longitude = -43.1729,
            timezone = "America/Sao_Paulo"
        ),
        WeatherLocation(
            id = "br_curitiba",
            name = "Curitiba",
            region = "PR",
            country = "Brasil",
            countryCode = "BR",
            latitude = -25.4284,
            longitude = -49.2733,
            timezone = "America/Sao_Paulo"
        ),
        WeatherLocation(
            id = "br_bh",
            name = "Belo Horizonte",
            region = "MG",
            country = "Brasil",
            countryCode = "BR",
            latitude = -19.9167,
            longitude = -43.9345,
            timezone = "America/Sao_Paulo"
        ),
        WeatherLocation(
            id = "br_florianopolis",
            name = "Florianópolis",
            region = "SC",
            country = "Brasil",
            countryCode = "BR",
            latitude = -27.5954,
            longitude = -48.5480,
            timezone = "America/Sao_Paulo"
        ),
        WeatherLocation(
            id = "br_salvador",
            name = "Salvador",
            region = "BA",
            country = "Brasil",
            countryCode = "BR",
            latitude = -12.9714,
            longitude = -38.5014,
            timezone = "America/Bahia"
        ),
        WeatherLocation(
            id = "pt_lisboa",
            name = "Lisboa",
            region = "Lisboa",
            country = "Portugal",
            countryCode = "PT",
            latitude = 38.7223,
            longitude = -9.1393,
            timezone = "Europe/Lisbon"
        )
    )
}
