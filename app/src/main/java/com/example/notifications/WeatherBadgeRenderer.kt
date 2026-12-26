package com.example.notifications

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherCodeMapper

/**
 * Shared crisp weather badge bitmap renderer used by both notifications and home-screen widgets.
 */
object WeatherBadgeRenderer {

    fun render(
        weatherCode: Int,
        isDay: Boolean,
        sizePx: Int = 144,
        withBackdrop: Boolean = true
    ): Bitmap = renderCategory(
        category = WeatherCodeMapper.toCategory(weatherCode),
        isDay = isDay,
        sizePx = sizePx,
        withBackdrop = withBackdrop
    )

    fun renderCategory(
        category: WeatherCategory,
        isDay: Boolean,
        sizePx: Int = 144,
        withBackdrop: Boolean = true
    ): Bitmap {
        val size = sizePx.coerceAtLeast(32)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (withBackdrop) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    if (isDay) Color.parseColor("#3B82D6") else Color.parseColor("#182848"),
                    if (isDay) Color.parseColor("#7EB8F0") else Color.parseColor("#314B75"),
                    Shader.TileMode.CLAMP
                )
            }
            val radius = size * 0.24f
            canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, bgPaint)
        }

        // Sun or Moon sphere
        val showOrb = category == WeatherCategory.CLEAR ||
            category == WeatherCategory.PARTLY_CLOUDY ||
            category == WeatherCategory.DRIZZLE
        if (showOrb) {
            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDay) Color.parseColor("#FFD25A") else Color.parseColor("#E6EEF8")
            }
            val cx = if (category == WeatherCategory.CLEAR) size * 0.50f else size * 0.63f
            val cy = if (category == WeatherCategory.CLEAR) size * 0.50f else size * 0.37f
            val r = if (category == WeatherCategory.CLEAR) size * 0.25f else size * 0.17f
            canvas.drawCircle(cx, cy, r, orbPaint)
        }

        // Soft cloud foreground
        if (category != WeatherCategory.CLEAR) {
            val cloudColor = when (category) {
                WeatherCategory.THUNDERSTORM, WeatherCategory.HEAVY_RAIN -> Color.parseColor("#C7D4E5")
                WeatherCategory.FOG -> Color.parseColor("#DCE6F2")
                else -> Color.parseColor("#F5F8FC")
            }
            val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cloudColor }
            canvas.drawCircle(size * 0.38f, size * 0.58f, size * 0.145f, cloudPaint)
            canvas.drawCircle(size * 0.56f, size * 0.51f, size * 0.175f, cloudPaint)
            canvas.drawCircle(size * 0.71f, size * 0.60f, size * 0.125f, cloudPaint)
            canvas.drawRoundRect(
                RectF(size * 0.24f, size * 0.56f, size * 0.80f, size * 0.72f),
                size * 0.12f,
                size * 0.12f,
                cloudPaint
            )
        }

        // Rain drops
        if (category in setOf(
                WeatherCategory.DRIZZLE,
                WeatherCategory.RAIN,
                WeatherCategory.HEAVY_RAIN,
                WeatherCategory.THUNDERSTORM
            )
        ) {
            val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8AC9FF")
                strokeWidth = (size * 0.045f).coerceAtLeast(2.5f)
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(size * 0.38f, size * 0.78f, size * 0.35f, size * 0.88f, dropPaint)
            canvas.drawLine(size * 0.54f, size * 0.78f, size * 0.51f, size * 0.88f, dropPaint)
            canvas.drawLine(size * 0.70f, size * 0.78f, size * 0.67f, size * 0.88f, dropPaint)
        }

        // Snow dots
        if (category == WeatherCategory.SNOW) {
            val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EBF4FF") }
            canvas.drawCircle(size * 0.37f, size * 0.82f, size * 0.042f, snowPaint)
            canvas.drawCircle(size * 0.52f, size * 0.86f, size * 0.042f, snowPaint)
            canvas.drawCircle(size * 0.67f, size * 0.82f, size * 0.042f, snowPaint)
        }

        // Subtle lightning bolt for thunderstorms
        if (category == WeatherCategory.THUNDERSTORM) {
            val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFD25A")
                strokeWidth = (size * 0.05f).coerceAtLeast(2.5f)
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(size * 0.54f, size * 0.62f, size * 0.46f, size * 0.75f, boltPaint)
            canvas.drawLine(size * 0.46f, size * 0.75f, size * 0.54f, size * 0.75f, boltPaint)
            canvas.drawLine(size * 0.54f, size * 0.75f, size * 0.47f, size * 0.88f, boltPaint)
        }

        return bitmap
    }
}
