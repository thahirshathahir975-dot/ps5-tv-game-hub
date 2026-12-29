package com.ps5tv.gamehub.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

object DrawableUtils {

    fun toBitmap(drawable: Drawable, maxWidth: Int, maxHeight: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val bmp = drawable.bitmap
            if (bmp.width <= maxWidth && bmp.height <= maxHeight) {
                return bmp
            }
            return Bitmap.createScaledBitmap(bmp, maxWidth, maxHeight, true)
        }

        val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxWidth
        val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxHeight
        val scale = minOf(maxWidth.toFloat() / intrinsicW, maxHeight.toFloat() / intrinsicH, 1f)
        val width = (intrinsicW * scale).toInt().coerceAtLeast(1)
        val height = (intrinsicH * scale).toInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(canvas)
        return bitmap
    }

    /**
     * Samples a downscaled copy of the game icon/banner to compute rich PS5-style ambient
     * accent colors for the dynamic backdrop without external Palette dependencies.
     */
    fun extractAmbientPalette(source: Bitmap?, seed: Int): Pair<Color, Color> {
        if (source == null || source.isRecycled) {
            return fallbackPalette(seed)
        }

        val sample = runCatching {
            Bitmap.createScaledBitmap(source, 16, 16, true)
        }.getOrNull() ?: return fallbackPalette(seed)

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L

        var vibrantColor = 0
        var maxScore = -1f

        val hsv = FloatArray(3)
        for (y in 0 until sample.height) {
            for (x in 0 until sample.width) {
                val px = sample.getPixel(x, y)
                val alpha = android.graphics.Color.alpha(px)
                if (alpha < 140) continue

                android.graphics.Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val value = hsv[2]
                if (value < 0.14f) continue

                rSum += android.graphics.Color.red(px)
                gSum += android.graphics.Color.green(px)
                bSum += android.graphics.Color.blue(px)
                count++

                val score = sat * 0.72f + value * 0.28f
                if (score > maxScore && sat > 0.22f) {
                    maxScore = score
                    vibrantColor = px
                }
            }
        }

        if (sample !== source) {
            sample.recycle()
        }

        if (count == 0L) {
            return fallbackPalette(seed)
        }

        val avgColor = android.graphics.Color.rgb(
            (rSum / count).toInt().coerceIn(20, 210),
            (gSum / count).toInt().coerceIn(24, 210),
            (bSum / count).toInt().coerceIn(38, 230)
        )

        val primaryInt = if (vibrantColor != 0) vibrantColor else avgColor
        val primaryHsv = FloatArray(3).also { android.graphics.Color.colorToHSV(primaryInt, it) }
        primaryHsv[1] = primaryHsv[1].coerceIn(0.45f, 0.85f)
        primaryHsv[2] = primaryHsv[2].coerceIn(0.42f, 0.82f)

        val secondaryHsv = primaryHsv.copyOf()
        secondaryHsv[0] = (secondaryHsv[0] + 34f) % 360f
        secondaryHsv[1] = (secondaryHsv[1] * 0.78f).coerceIn(0.32f, 0.72f)
        secondaryHsv[2] = (secondaryHsv[2] * 0.56f).coerceIn(0.22f, 0.50f)

        return Color(android.graphics.Color.HSVToColor(primaryHsv)) to
            Color(android.graphics.Color.HSVToColor(secondaryHsv))
    }

    private fun fallbackPalette(seed: Int): Pair<Color, Color> {
        val presets = listOf(
            Color(0xFF0070D1) to Color(0xFF0B2560),
            Color(0xFF2E6CF6) to Color(0xFF14244F),
            Color(0xFF0099CC) to Color(0xFF09314A),
            Color(0xFF5D5FEF) to Color(0xFF1E1F54),
            Color(0xFF1B8A7F) to Color(0xFF0B3538)
        )
        return presets[abs(seed) % presets.size]
    }
}
