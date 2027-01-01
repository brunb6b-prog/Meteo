package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Generates concise, everyday Portuguese guidance so anyone understands the weather
 * in under two seconds without meteorological jargon.
 */
object HumanSummaryGenerator {

    fun formatTemperature(tempC: Double, unit: TemperatureUnit, includeUnit: Boolean = false): String {
        val value = convertTemperature(tempC, unit).roundToInt()
        return if (includeUnit) "$value${unit.symbol}" else "$value°"
    }

    fun convertTemperature(tempC: Double, unit: TemperatureUnit): Double = when (unit) {
        TemperatureUnit.CELSIUS -> tempC
        TemperatureUnit.FAHRENHEIT -> (tempC * 9.0 / 5.0) + 32.0
    }

    fun formatWind(windKmh: Double, unit: WindUnit): String = when (unit) {
        WindUnit.KMH -> "${windKmh.roundToInt()} km/h"
        WindUnit.MS -> String.format(Locale.forLanguageTag("pt-BR"), "%.1f m/s", windKmh / 3.6)
    }

    fun formatPressure(pressureHpa: Double, unit: PressureUnit): String = when (unit) {
        PressureUnit.HPA -> "${pressureHpa.roundToInt()} hPa"
        PressureUnit.MMHG -> "${(pressureHpa * 0.750062).roundToInt()} mmHg"
    }

    /** Interprets 3-hour mean sea-level pressure change (meteorological tendency). */
    fun pressureTendencyLabel(deltaHpa3h: Double?): String? {
        val delta = deltaHpa3h ?: return null
        return when {
            delta <= -3.0 -> "Queda rápida"
            delta <= -1.2 -> "Em queda"
            delta >= 3.0 -> "Subida rápida"
            delta >= 1.2 -> "Em elevação"
            else -> "Estável"
        }
    }

    fun formatVisibility(visibilityKm: Double, unit: VisibilityUnit): String = when (unit) {
        VisibilityUnit.KM -> "${visibilityKm.roundToInt()} km"
        VisibilityUnit.MI -> String.format(Locale.forLanguageTag("pt-BR"), "%.1f mi", visibilityKm * 0.621371)
    }

    fun formatPrecipitation(mm: Double): String =
        if (mm < 0.1) "0 mm"
        else if (mm < 10.0) String.format(Locale.forLanguageTag("pt-BR"), "%.1f mm", mm)
        else "${mm.roundToInt()} mm"

    fun windDirectionLabel(degrees: Int): String {
        val normalized = ((degrees % 360) + 360) % 360
        return when {
            normalized < 23 || normalized >= 338 -> "Norte"
            normalized < 68 -> "Nordeste"
            normalized < 113 -> "Leste"
            normalized < 158 -> "Sudeste"
            normalized < 203 -> "Sul"
            normalized < 248 -> "Sudoeste"
            normalized < 293 -> "Oeste"
            else -> "Noroeste"
        }
    }

    fun uvGuidance(uvIndex: Double): Pair<String, String> = when {
        uvIndex < 3.0 -> "Baixo" to "Exposição segura; proteção básica se ficar muito tempo ao sol."
        uvIndex < 6.0 -> "Moderado" to "Use filtro solar FPS 30+ e óculos escuros entre 10h e 16h."
        uvIndex < 8.0 -> "Alto" to "Reduza sol direto no meio do dia. Use FPS 30+ e chapéu."
        uvIndex < 11.0 -> "Muito alto" to "Evite sol entre 10h e 16h. Reaplique FPS 50+ a cada 2h."
        else -> "Extremo" to "Procure sombra sempre que possível e proteja pele e olhos."
    }

    fun airQualityGuidance(airQuality: AirQualityData?): Pair<String, String> {
        val aq = airQuality ?: return "Indisponível" to "Sem leitura recente para esta região."
        val aqi = aq.europeanAqi ?: aq.usAqi
            ?: return "Indisponível" to "Sem leitura recente para esta região."
        val isEuropean = aq.europeanAqi != null
        return if (isEuropean) {
            when {
                aqi <= 20 -> "Boa" to "Ar limpo e confortável para atividades ao ar livre."
                aqi <= 40 -> "Satisfatória" to "Qualidade adequada para a maioria das pessoas."
                aqi <= 60 -> "Moderada" to "Pessoas muito sensíveis podem sentir leve desconforto."
                aqi <= 80 -> "Ruim" to "Considere reduzir esforços intensos ao ar livre."
                else -> "Muito ruim" to "Evite exercícios externos e mantenha ambientes ventilados."
            }
        } else {
            when {
                aqi <= 50 -> "Boa" to "Ar limpo e confortável para atividades ao ar livre."
                aqi <= 100 -> "Moderada" to "Qualidade aceitável para o dia a dia."
                aqi <= 150 -> "Sensível" to "Grupos sensíveis devem evitar esforço prolongado na rua."
                else -> "Ruim" to "Prefira atividades em locais fechados."
            }
        }
    }

    fun humidityComfort(humidityPercent: Int): String = when {
        humidityPercent < 30 -> "Ar seco — hidrate-se bem."
        humidityPercent <= 60 -> "Confortável para a maior parte das pessoas."
        humidityPercent <= 78 -> "Umidade moderada, sensação mais abafada."
        else -> "Ar bastante úmido."
    }

    fun computeRainWindow(hourly: List<HourlyForecastPoint>): RainWindowInfo {
        val window = hourly.take(12)
        if (window.isEmpty()) {
            return RainWindowInfo(false, "Sem previsão de chuva nas próximas horas.", null, 0, 0.0)
        }
        val firstRainy = window.firstOrNull { it.precipitationProbability >= 45 || it.precipitationMm >= 0.4 }
        val peak = window.maxByOrNull { it.precipitationProbability * 10 + it.precipitationMm * 20 }
        val total = window.sumOf { it.precipitationMm }

        if (firstRainy == null || (peak != null && peak.precipitationProbability < 40 && total < 0.5)) {
            return RainWindowInfo(
                hasRainSoon = false,
                headline = "Sem janela relevante de chuva nas próximas 12h.",
                peakTimeLabel = null,
                peakProbability = peak?.precipitationProbability ?: 0,
                totalVolumeMm = total
            )
        }

        val intensity = when {
            peak != null && peak.precipitationMm >= 7.0 -> "Chuva forte"
            peak != null && peak.precipitationMm >= 2.0 -> "Chuva moderada"
            else -> "Chuva leve"
        }

        val startLabel = firstRainy.hourLabel
        val isNow = window.indexOf(firstRainy) == 0
        val headline = if (isNow) {
            "$intensity agora · pico por volta de ${peak?.hourLabel ?: startLabel}."
        } else {
            "$intensity esperada a partir de $startLabel."
        }

        return RainWindowInfo(
            hasRainSoon = true,
            headline = headline,
            peakTimeLabel = peak?.hourLabel,
            peakProbability = peak?.precipitationProbability ?: firstRainy.precipitationProbability,
            totalVolumeMm = total
        )
    }

    fun buildHeroSummary(
        current: CurrentConditions,
        hourly: List<HourlyForecastPoint>,
        today: DailyForecastPoint?,
        unit: TemperatureUnit
    ): String {
        val next12 = hourly.take(12)
        val stormHour = next12.firstOrNull { WeatherCodeMapper.isThunderstorm(it.weatherCode) }
        if (stormHour != null) {
            return if (next12.indexOf(stormHour) == 0) {
                "Tempestade na região agora; evite áreas abertas e acompanhe os avisos."
            } else {
                "Tempestade prevista por volta das ${stormHour.hourLabel}; planeje seus deslocamentos."
            }
        }

        val heavyRainHour = next12.firstOrNull { it.precipitationMm >= 6.0 || WeatherCodeMapper.toCategory(it.weatherCode) == WeatherCategory.HEAVY_RAIN }
        if (heavyRainHour != null) {
            return if (next12.indexOf(heavyRainHour) == 0) {
                "Chuva forte agora; redobre a atenção em áreas com acúmulo de água."
            } else {
                "Chuva forte às ${heavyRainHour.hourLabel}; leve guarda-chuva e saia com margem."
            }
        }

        val rainHour = next12.firstOrNull { it.precipitationProbability >= 55 || it.precipitationMm >= 0.8 }
        if (rainHour != null) {
            return if (next12.indexOf(rainHour) == 0) {
                "Chuva passageira agora; leve guarda-chuva se for sair."
            } else {
                "Chuva provável às ${rainHour.hourLabel}; leve guarda-chuva por precaução."
            }
        }

        if (current.windGustsKmh >= 48.0) {
            return "Rajadas fortes de vento agora; cuidado com objetos soltos em áreas externas."
        }

        if (current.isDay && current.uvIndex >= 8.0) {
            return "Sol forte e índice UV muito alto agora; proteja-se com filtro solar e sombra."
        }

        val feelsDiff = current.feelsLikeC - current.temperatureC
        if (current.feelsLikeC >= 33.0) {
            val formatted = formatTemperature(current.feelsLikeC, unit)
            return "Calor intenso com sensação de $formatted; hidrate-se e evite sol direto."
        }

        if (current.temperatureC <= 11.0) {
            val formatted = formatTemperature(current.feelsLikeC, unit)
            return "Tempo frio com sensação de $formatted; vale reforçar o casaco."
        }

        if (today != null && feelsDiff <= -3.0) {
            return "Mais fresco do que marca o termômetro devido ao vento; leve um agasalho leve."
        }

        return when (WeatherCodeMapper.toCategory(current.weatherCode)) {
            WeatherCategory.CLEAR -> if (current.isDay) {
                "Tempo aberto e estável nas próximas horas, ótimo para sair."
            } else {
                "Noite firme e sem chuva prevista para as próximas horas."
            }
            WeatherCategory.PARTLY_CLOUDY -> "Tempo tranquilo com poucas nuvens e sem chuva relevante à vista."
            WeatherCategory.CLOUDY -> "Céu encoberto nas próximas horas, mas sem indicação de chuva forte."
            WeatherCategory.FOG -> "Visibilidade reduzida por neblina; redobre a atenção no trânsito."
            WeatherCategory.DRIZZLE -> "Garoa leve na área; um casaco impermeável ou guarda-chuva resolve."
            WeatherCategory.SNOW -> "Neve prevista; atenção ao frio e superfícies escorregadias."
            else -> "Tempo estável nas próximas horas."
        }
    }

    fun buildDailySummary(day: DailyForecastPoint): String {
        return when {
            WeatherCodeMapper.isThunderstorm(day.weatherCode) ->
                "Risco de tempestade e rajadas ao longo do dia."
            day.precipitationSumMm >= 20.0 ->
                "Volume alto de chuva previsto (${formatPrecipitation(day.precipitationSumMm)})."
            day.precipitationProbabilityMax >= 60 ->
                if (day.precipitationSumMm >= 0.5) {
                    "Alta chance de chuva (${day.precipitationProbabilityMax}%) com acumulado de ${formatPrecipitation(day.precipitationSumMm)}."
                } else {
                    "Alta chance de garoa ou chuva passageira (${day.precipitationProbabilityMax}%)."
                }
            day.precipitationProbabilityMax >= 35 ->
                "Possibilidade de pancadas isoladas em parte do dia."
            day.uvIndexMax >= 8.0 ->
                "Dia aberto e sol intenso; índice UV exige proteção reforçada."
            day.windGustsMaxKmh >= 45.0 ->
                "Dia seco com períodos de vento mais forte."
            else -> "Tempo estável e agradável durante a maior parte do dia."
        }
    }

    fun formatRelativeAge(fetchedAtEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): String {
        val diffMinutes = ((nowEpochMs - fetchedAtEpochMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMinutes < 1 -> "agora"
            diffMinutes == 1L -> "há 1 min"
            diffMinutes < 60 -> "há $diffMinutes min"
            diffMinutes < 1440 -> "há ${diffMinutes / 60} h"
            else -> "há ${diffMinutes / 1440} d"
        }
    }

    fun resolveTimeZone(timezone: String): TimeZone? {
        val clean = timezone.trim()
        if (clean.isEmpty() || clean.equals("auto", ignoreCase = true)) return null
        val tz = TimeZone.getTimeZone(clean)
        val isExplicitGmt = clean.equals("GMT", ignoreCase = true) ||
            clean.equals("UTC", ignoreCase = true) ||
            clean.startsWith("Etc/GMT", ignoreCase = true) ||
            clean.startsWith("GMT+", ignoreCase = true) ||
            clean.startsWith("GMT-", ignoreCase = true)
        if (tz.id == "GMT" && !isExplicitGmt) return null
        return tz
    }

    fun formatLocalTimeForZone(
        timezone: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): String? {
        val tz = resolveTimeZone(timezone) ?: return null
        val formatter = SimpleDateFormat("HH:mm", Locale.ROOT)
        formatter.timeZone = tz
        return formatter.format(Date(nowEpochMs))
    }

    fun isDifferentFromDeviceZone(
        timezone: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        val cityTz = resolveTimeZone(timezone) ?: return false
        return cityTz.getOffset(nowEpochMs) != TimeZone.getDefault().getOffset(nowEpochMs)
    }
}
