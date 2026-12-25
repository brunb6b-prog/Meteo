package com.example

import com.example.core.security.WeatherSecurityValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class WeatherSecurityValidatorTest {

    @Test
    fun `allows only https urls from official allowlisted hosts`() {
        assertNotNull(WeatherSecurityValidator.validateExternalHttpsUrl("https://alertas2.inmet.gov.br/"))
        assertNotNull(WeatherSecurityValidator.validateExternalHttpsUrl("https://api.weather.gov/alerts"))
        assertNotNull(WeatherSecurityValidator.validateExternalHttpsUrl("https://www.windy.com/?-23.5,-46.6,8", radarOnly = true))

        assertNull(WeatherSecurityValidator.validateExternalHttpsUrl("http://alertas2.inmet.gov.br/"))
        assertNull(WeatherSecurityValidator.validateExternalHttpsUrl("javascript:alert(1)"))
        assertNull(WeatherSecurityValidator.validateExternalHttpsUrl("data:text/html,<script>alert(1)</script>"))
        assertNull(WeatherSecurityValidator.validateExternalHttpsUrl("https://evil.example.com/phish"))
        assertNull(WeatherSecurityValidator.validateExternalHttpsUrl("https://user:pass@alertas2.inmet.gov.br/"))
        assertNull(WeatherSecurityValidator.validateExternalHttpsUrl("https://inmet.gov.br.evil.com/"))
    }

    @Test
    fun `validates coordinates and telemetry plausibility bounds`() {
        assertTrue(WeatherSecurityValidator.isValidCoordinates(-23.55, -46.63))
        assertFalse(WeatherSecurityValidator.isValidCoordinates(95.0, -46.63))
        assertFalse(WeatherSecurityValidator.isValidCoordinates(Double.NaN, 0.0))

        assertTrue(WeatherSecurityValidator.isPlausibleTemperatureC(24.5))
        assertFalse(WeatherSecurityValidator.isPlausibleTemperatureC(140.0))
        assertTrue(WeatherSecurityValidator.isPlausibleHumidity(72.0))
        assertFalse(WeatherSecurityValidator.isPlausibleHumidity(150.0))
        assertTrue(WeatherSecurityValidator.isPlausibleWindKmh(65.0))
        assertFalse(WeatherSecurityValidator.isPlausibleWindKmh(-5.0))
        assertTrue(WeatherSecurityValidator.isPlausiblePressureHpa(1013.0))
        assertFalse(WeatherSecurityValidator.isPlausiblePressureHpa(500.0))
    }

    @Test
    fun `sanitizes untrusted feed text and search queries`() {
        val cleaned = WeatherSecurityValidator.sanitizeFeedText("<b>Alerta</b>\u0000 de chuva\nforte")
        assertEquals("Alerta de chuva forte", cleaned)

        val query = WeatherSecurityValidator.sanitizeSearchQuery("  São\u0007   Paulo  ")
        assertEquals("São Paulo", query)
    }

    @Test
    fun `sanitizes errors without exposing stack traces or internals`() {
        val offlineMsg = WeatherSecurityValidator.toUserSafeErrorMessage(UnknownHostException("secret.host"))
        assertFalse(offlineMsg.contains("secret.host"))
        assertFalse(offlineMsg.contains("Exception"))

        val timeoutMsg = WeatherSecurityValidator.toUserSafeErrorMessage(SocketTimeoutException("internal timeout"))
        assertFalse(timeoutMsg.contains("internal timeout"))
    }
}
