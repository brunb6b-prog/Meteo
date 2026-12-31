package com.example.domain.model

data class RainSoonNotice(
    val hourLabel: String,
    val probability: Int,
    val isStorm: Boolean,
    val title: String,
    val body: String
)

/**
 * Evaluates whether rain or thunderstorm is expected to start within roughly the next
 * 60–90 minutes (while it is not already raining heavily right now).
 */
object RainSoonEvaluator {

    const val COOLDOWN_MS: Long = 3L * 60L * 60L * 1000L // 3 hours

    fun evaluate(snapshot: WeatherSnapshot): RainSoonNotice? {
        // Avoid notifying if it is already actively raining heavily
        if (snapshot.current.precipitationMm >= 0.8) return null
        if (WeatherCodeMapper.isThunderstorm(snapshot.current.weatherCode)) return null

        val city = snapshot.location.name

        // Prefer 15-minute short-term forecast (next ~90 min) for pinpoint timing
        if (snapshot.minutelyRain.size >= 3) {
            val trigger15 = snapshot.minutelyRain.drop(1).take(6).firstOrNull { point ->
                WeatherCodeMapper.isThunderstorm(point.weatherCode) ||
                    point.precipitationMm >= 0.30 ||
                    (point.precipitationProbability >= 65 && point.precipitationMm >= 0.10)
            }
            if (trigger15 != null) {
                val isStorm = WeatherCodeMapper.isThunderstorm(trigger15.weatherCode)
                val time = trigger15.timeLabel.ifBlank { "em breve" }
                val probText = if (trigger15.precipitationProbability > 0) " (${trigger15.precipitationProbability}%)" else ""
                return if (isStorm) {
                    RainSoonNotice(
                        hourLabel = time,
                        probability = trigger15.precipitationProbability.coerceIn(0, 100),
                        isStorm = true,
                        title = "Tempestade próxima · $city",
                        body = "Risco de trovoadas perto das $time$probText. Evite áreas abertas."
                    )
                } else {
                    RainSoonNotice(
                        hourLabel = time,
                        probability = trigger15.precipitationProbability.coerceIn(0, 100),
                        isStorm = false,
                        title = "Chuva chegando · $city",
                        body = "Chuva provável perto das $time$probText. Leve guarda-chuva."
                    )
                }
            }
        }

        val soonPoints = snapshot.hourly.drop(1).take(2)
        if (soonPoints.isEmpty()) return null

        val trigger = soonPoints.firstOrNull { point ->
            WeatherCodeMapper.isThunderstorm(point.weatherCode) ||
                point.precipitationMm >= 0.8 ||
                point.precipitationProbability >= 55
        } ?: return null

        val isStorm = WeatherCodeMapper.isThunderstorm(trigger.weatherCode)
        val hour = trigger.hourLabel.ifBlank { "em breve" }
        val prob = trigger.precipitationProbability.coerceIn(0, 100)

        return if (isStorm) {
            RainSoonNotice(
                hourLabel = hour,
                probability = prob,
                isStorm = true,
                title = "Tempestade próxima · $city",
                body = "Risco de trovoadas perto das $hour ($prob%). Evite áreas abertas."
            )
        } else {
            RainSoonNotice(
                hourLabel = hour,
                probability = prob,
                isStorm = false,
                title = "Chuva chegando · $city",
                body = "Chuva provável perto das $hour ($prob%). Leve guarda-chuva."
            )
        }
    }
}
