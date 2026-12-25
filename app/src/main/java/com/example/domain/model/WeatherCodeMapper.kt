package com.example.domain.model

/**
 * Translates standard WMO meteorological weather codes into clear, jargon-free
 * Portuguese labels and visual categories for rendering.
 */
object WeatherCodeMapper {

    fun toCategory(code: Int): WeatherCategory = when (code) {
        0 -> WeatherCategory.CLEAR
        1, 2 -> WeatherCategory.PARTLY_CLOUDY
        3 -> WeatherCategory.CLOUDY
        45, 48 -> WeatherCategory.FOG
        51, 53, 55, 56, 57 -> WeatherCategory.DRIZZLE
        61, 63, 80, 81 -> WeatherCategory.RAIN
        65, 66, 67, 82 -> WeatherCategory.HEAVY_RAIN
        71, 73, 75, 77, 85, 86 -> WeatherCategory.SNOW
        95, 96, 99 -> WeatherCategory.THUNDERSTORM
        else -> WeatherCategory.PARTLY_CLOUDY
    }

    fun toLabel(code: Int, isDay: Boolean = true): String = when (code) {
        0 -> if (isDay) "Céu limpo" else "Noite limpa"
        1 -> if (isDay) "Predomínio de sol" else "Poucas nuvens"
        2 -> "Parcialmente nublado"
        3 -> "Nublado"
        45 -> "Neblina"
        48 -> "Neblina intensa"
        51 -> "Garoa leve"
        53 -> "Garoa"
        55 -> "Garoa persistente"
        56, 57 -> "Garoa congelante"
        61 -> "Chuva leve"
        63 -> "Chuva moderada"
        65 -> "Chuva forte"
        66, 67 -> "Chuva gelada"
        71 -> "Neve leve"
        73 -> "Neve moderada"
        75 -> "Neve forte"
        77 -> "Grãos de neve"
        80 -> "Pancada leve"
        81 -> "Pancadas de chuva"
        82 -> "Chuva intensa"
        85, 86 -> "Pancadas de neve"
        95 -> "Tempestade"
        96 -> "Tempestade com granizo"
        99 -> "Tempestade severa"
        else -> "Tempo variável"
    }

    fun isThunderstorm(code: Int): Boolean = code in setOf(95, 96, 99)

    fun isRainy(code: Int): Boolean =
        toCategory(code) in setOf(
            WeatherCategory.DRIZZLE,
            WeatherCategory.RAIN,
            WeatherCategory.HEAVY_RAIN,
            WeatherCategory.THUNDERSTORM
        )
}
