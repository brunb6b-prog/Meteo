package com.example.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.SolarLightCycle
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import com.example.domain.model.WindUnit
import com.example.notifications.WeatherBadgeRenderer
import com.example.ui.components.AtmosphericPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Generates an editorial, story-ready vertical weather card PNG using the active
 * atmospheric palette and user units, launching Android's native Share Sheet via FileProvider.
 */
object WeatherShareCardGenerator {

    suspend fun shareWeatherCard(
        context: Context,
        snapshot: WeatherSnapshot,
        tempUnit: TemperatureUnit,
        palette: AtmosphericPalette,
        windUnit: WindUnit = WindUnit.KMH
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderCardBitmap(context, snapshot, tempUnit, windUnit, palette)
            val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val imageFile = File(shareDir, "atmos_clima.png")
            try {
                FileOutputStream(imageFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
            } finally {
                bitmap.recycle()
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )

            val temp = HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, tempUnit)
            val condition = WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)
            val caption = "${snapshot.location.name}: $temp · $condition"

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Compartilhar previsão").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun renderCardBitmap(
        context: Context,
        snapshot: WeatherSnapshot,
        tempUnit: TemperatureUnit,
        windUnit: WindUnit,
        palette: AtmosphericPalette
    ): Bitmap {
        val width = 1080
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val editorialTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.fraunces)
        }.getOrNull() ?: Typeface.SERIF

        val ivory = Color.rgb(250, 247, 242)
        val ivorySoft = Color.argb(214, 235, 229, 219)
        val ivoryMuted = Color.argb(176, 235, 229, 219)

        val topColor = palette.skyTop.toArgb()
        val midColor = palette.skyMiddle.toArgb()
        val bottomColor = palette.skyBottom.toArgb()
        val glowColor = palette.horizonGlow.toArgb()
        val accentColor = palette.accent.toArgb()

        // Base vertical atmospheric gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(topColor, midColor, bottomColor),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Luminous horizon radial glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f, height * 0.30f, width * 0.68f,
                intArrayOf(
                    Color.argb(115, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)

        // Subtle starry sky dust at night
        if (!snapshot.current.isDay) {
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rng = Random(snapshot.location.name.hashCode())
            repeat(48) {
                val sx = rng.nextFloat() * width
                val sy = rng.nextFloat() * height * 0.55f
                val r = 1.2f + rng.nextFloat() * 2.2f
                starPaint.color = Color.argb(40 + rng.nextInt(105), 250, 247, 242)
                canvas.drawCircle(sx, sy, r, starPaint)
            }
        }

        // Tactile warm film-grain dust
        val grainPaint = Paint()
        val grainRng = Random(1907)
        repeat(900) {
            val gx = grainRng.nextFloat() * width
            val gy = grainRng.nextFloat() * height
            val bright = grainRng.nextBoolean()
            grainPaint.color = if (bright) {
                Color.argb(7 + grainRng.nextInt(9), 250, 247, 242)
            } else {
                Color.argb(7 + grainRng.nextInt(9), 18, 22, 28)
            }
            canvas.drawRect(gx, gy, gx + 2.5f, gy + 2.5f, grainPaint)
        }

        // Soft inner editorial frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = Color.argb(46, 250, 247, 242)
        }
        canvas.drawRoundRect(RectF(56f, 56f, width - 56f, height - 56f), 68f, 68f, framePaint)

        // Top date + city real local time + light phase eyebrow
        val today = snapshot.daily.firstOrNull()
        val solarMoment = SolarLightCycle.compute(
            sunriseIso = today?.sunriseIso,
            sunsetIso = today?.sunsetIso,
            sunriseLabel = today?.sunriseLabel,
            sunsetLabel = today?.sunsetLabel,
            timezone = snapshot.location.timezone,
            isDayFallback = snapshot.current.isDay,
            category = WeatherCodeMapper.toCategory(snapshot.current.weatherCode)
        )
        val cityTz = HumanSummaryGenerator.resolveTimeZone(snapshot.location.timezone)
        val dateFormat = SimpleDateFormat("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-BR")).apply {
            if (cityTz != null) timeZone = cityTz
        }
        val dateLabel = dateFormat.format(Date(snapshot.fetchedAtEpochMs))
            .replaceFirstChar { it.uppercaseChar() }
        val localTime = HumanSummaryGenerator.formatLocalTimeForZone(snapshot.location.timezone)
        val headerMeta = buildString {
            append(dateLabel)
            if (localTime != null) append("  ·  $localTime")
            append("  ·  ${solarMoment.eyebrowLabel}")
        }

        val mutedText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivorySoft
            textSize = 27f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(headerMeta, width / 2f, 152f, mutedText)

        // Location name in signature editorial serif
        val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivory
            textSize = 72f
            textAlign = Paint.Align.CENTER
            typeface = editorialTypeface
        }
        canvas.drawText(snapshot.location.name.take(24), width / 2f, 246f, cityPaint)

        if (snapshot.location.region.isNotBlank()) {
            val regionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ivoryMuted
                textSize = 28f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(snapshot.location.region, width / 2f, 294f, regionPaint)
        }

        // Delicate organic horizon daylight arc framing the hero
        val arcRect = RectF(220f, 342f, width - 220f, 650f)
        val arcTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(66, 250, 247, 242)
        }
        canvas.drawArc(arcRect, 200f, 140f, false, arcTrackPaint)
        val arcProg = solarMoment.progress.coerceIn(0.05f, 0.95f)
        val arcFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(195, 250, 247, 242)
        }
        canvas.drawArc(arcRect, 200f, 140f * arcProg, false, arcFillPaint)
        val angleRad = Math.toRadians((200f + 140f * arcProg).toDouble())
        val cxArc = arcRect.centerX() + (arcRect.width() / 2f) * Math.cos(angleRad).toFloat()
        val cyArc = arcRect.centerY() + (arcRect.height() / 2f) * Math.sin(angleRad).toFloat()
        val orbGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        val orbCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ivory }
        canvas.drawCircle(cxArc, cyArc, 22f, orbGlow)
        canvas.drawCircle(cxArc, cyArc, 9f, orbCore)

        // Hero weather badge icon
        val heroIcon = WeatherBadgeRenderer.render(
            weatherCode = snapshot.current.weatherCode,
            isDay = snapshot.current.isDay,
            sizePx = 116,
            withBackdrop = false
        )
        canvas.drawBitmap(heroIcon, (width - heroIcon.width) / 2f, 368f, null)
        heroIcon.recycle()

        // Giant hero temperature
        val tempText = HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, tempUnit)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivory
            textSize = 240f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        }
        canvas.drawText(tempText, width / 2f, 678f, heroPaint)

        // Condition label
        val condition = WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)
        val condPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 38f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(condition, width / 2f, 738f, condPaint)

        // Human editorial one-liner
        val humanLine = HumanSummaryGenerator.buildHeroSummary(
            current = snapshot.current,
            hourly = snapshot.hourly,
            today = today,
            unit = tempUnit
        ).replace('\n', ' ').take(64)
        val editorialSummaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivorySoft
            textSize = 30f
            textAlign = Paint.Align.CENTER
            typeface = editorialTypeface
        }
        canvas.drawText(humanLine, width / 2f, 796f, editorialSummaryPaint)

        // Feels like + min/max
        val feels = HumanSummaryGenerator.formatTemperature(snapshot.current.feelsLikeC, tempUnit)
        val max = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMaxC, tempUnit) } ?: "--"
        val min = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMinC, tempUnit) } ?: "--"
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivoryMuted
            textSize = 29f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Sensação $feels  ·  Máx. $max  ·  Mín. $min", width / 2f, 848f, subPaint)

        // Primary 4-metric glass bar
        val glassBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            color = Color.argb(46, 250, 247, 242)
        }
        val stripRect = RectF(96f, 898f, width - 96f, 1054f)
        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(32, 250, 247, 242)
        }
        canvas.drawRoundRect(stripRect, 38f, 38f, stripPaint)
        canvas.drawRoundRect(stripRect, 38f, 38f, glassBorderPaint)

        val rainChance = snapshot.hourly.take(6).maxOfOrNull { it.precipitationProbability } ?: 0
        val humidity = snapshot.current.humidityPercent
        val wind = HumanSummaryGenerator.formatWind(snapshot.current.windSpeedKmh, windUnit)
        val uv = "${snapshot.current.uvIndex.roundToInt()}"

        val metrics = listOf(
            "Chuva" to "$rainChance%",
            "Umidade" to "$humidity%",
            "Vento" to wind,
            "UV" to uv
        )
        val colWidth = stripRect.width() / metrics.size
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivoryMuted
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivory
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        metrics.forEachIndexed { index, (label, value) ->
            val cx = stripRect.left + colWidth * (index + 0.5f)
            canvas.drawText(label, cx, 956f, labelPaint)
            canvas.drawText(value, cx, 1012f, valuePaint)
        }

        // Next 5 hours preview tray
        val nextHours = snapshot.hourly.take(5)
        if (nextHours.isNotEmpty()) {
            val hourlyRect = RectF(96f, 1084f, width - 96f, 1268f)
            canvas.drawRoundRect(hourlyRect, 38f, 38f, stripPaint)
            canvas.drawRoundRect(hourlyRect, 38f, 38f, glassBorderPaint)

            val slotW = hourlyRect.width() / nextHours.size
            val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ivorySoft
                textSize = 24f
                textAlign = Paint.Align.CENTER
            }
            val slotTempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ivory
                textSize = 32f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            nextHours.forEachIndexed { idx, point ->
                val cx = hourlyRect.left + slotW * (idx + 0.5f)
                val hLabel = if (idx == 0) "Agora" else point.hourLabel
                canvas.drawText(hLabel, cx, 1134f, hourPaint)

                val slotIcon = WeatherBadgeRenderer.render(
                    weatherCode = point.weatherCode,
                    isDay = point.isDay,
                    sizePx = 56,
                    withBackdrop = false
                )
                canvas.drawBitmap(slotIcon, cx - slotIcon.width / 2f, 1152f, null)
                slotIcon.recycle()

                canvas.drawText(
                    HumanSummaryGenerator.formatTemperature(point.temperatureC, tempUnit),
                    cx,
                    1242f,
                    slotTempPaint
                )
            }
        }

        // Subtle footer wordmark in signature editorial serif + sunrise/sunset info
        val sunFooter = today?.let { "Nascer ${it.sunriseLabel}   ·   Pôr do sol ${it.sunsetLabel}" }
        if (!sunFooter.isNullOrBlank()) {
            val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ivoryMuted
                textSize = 24f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(sunFooter, width / 2f, 1322f, sunPaint)
        }

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivorySoft
            textSize = 34f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.28f
            typeface = editorialTypeface
        }
        canvas.drawText("ATMOS", width / 2f, 1376f, brandPaint)

        return bitmap
    }
}
