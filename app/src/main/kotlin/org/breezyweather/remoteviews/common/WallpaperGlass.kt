/*
 * This file is part of Breathe Weather.
 *
 * Breathe Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 */

package org.breezyweather.remoteviews.common

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Frosted-glass background for app widgets.
 *
 * AppWidgets cannot blur the content behind them, so the next best thing is to take the
 * current wallpaper, blur it ourselves and use it as the widget background — exactly the
 * effect iOS widgets emulate. The bitmap is generated small (≤112 px) and stretched by the
 * ImageView, which keeps the binder transaction tiny and makes the blur even smoother.
 *
 * Wallpaper access is wrapped in try/catch: on some Android 13+ builds reading the wallpaper
 * is restricted, in which case callers fall back to the translucent glass drawable.
 */
object WallpaperGlass {

    private const val MAX_SIZE = 112
    private const val TINT = 0x330F172A.toInt()
    private const val CACHE_LIMIT = 8

    private val cache = LinkedHashMap<String, Bitmap>()

    fun getBlurredWallpaper(
        context: Context,
        widthDp: Float,
        heightDp: Float,
        cornerRadiusDp: Float,
        blurStrength: Int,
        tintColor: Int = TINT,
    ): Bitmap? {
        val key = "$widthDp:$heightDp:$cornerRadiusDp:$blurStrength:$tintColor"
        synchronized(cache) {
            cache[key]?.let { if (!it.isRecycled) return it }
        }
        val bitmap = buildBlurredWallpaper(context, widthDp, heightDp, cornerRadiusDp, blurStrength, tintColor)
        if (bitmap != null) {
            synchronized(cache) {
                if (cache.size >= CACHE_LIMIT) {
                    val oldest = cache.keys.firstOrNull()
                    if (oldest != null) cache.remove(oldest)
                }
                cache[key] = bitmap
            }
        }
        return bitmap
    }

    private fun buildBlurredWallpaper(
        context: Context,
        widthDp: Float,
        heightDp: Float,
        cornerRadiusDp: Float,
        blurStrength: Int,
        tintColor: Int,
    ): Bitmap? {
        val source = loadWallpaper(context) ?: return null
        val aspect = if (widthDp > 0f && heightDp > 0f) widthDp / heightDp else 1f
        val outWidth = MAX_SIZE
        val outHeight = max(24, min(MAX_SIZE * 3, (MAX_SIZE / aspect).roundToInt()))

        // Downscale first: tiny bitmaps are cheap to blur and look smooth when stretched
        val smallWidth = max(8, (outWidth * 0.5f).toInt())
        val smallHeight = max(8, (outHeight * 0.5f).toInt())
        val small = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val blurred = boxBlur(boxBlur(small, radius(blurStrength)), radius(blurStrength) / 2)

        val output = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val radiusPx = if (widthDp > 0f) cornerRadiusDp * (outWidth / widthDp) else 0f
        if (radiusPx > 0f) {
            val path = Path().apply {
                addRoundRect(
                    RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat()),
                    radiusPx,
                    radiusPx,
                    Path.Direction.CW
                )
            }
            canvas.clipPath(path)
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { isAntiAlias = true }
        canvas.drawBitmap(blurred, null, Rect(0, 0, outWidth, outHeight), paint)
        canvas.drawColor(tintColor)

        if (small !== source) small.recycle()
        if (blurred !== small) blurred.recycle()
        return output
    }

    private fun radius(strength: Int): Int = (1 + strength.coerceIn(0, 100) / 8f).toInt()

    private fun loadWallpaper(context: Context): Bitmap? {
        return try {
            val drawable = WallpaperManager.getInstance(context).drawable ?: return null
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                drawable.bitmap
            } else {
                val width = drawable.intrinsicWidth.coerceAtLeast(1)
                val height = drawable.intrinsicHeight.coerceAtLeast(1)
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                    val canvas = Canvas(bitmap)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                }
            }
        } catch (e: Exception) {
            // Wallpaper is not readable on this device/Android version
            null
        }
    }

    private fun boxBlur(source: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return source
        val width = source.width
        val height = source.height
        if (width < 2 || height < 2) return source

        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val horizontal = IntArray(width * height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dx in -radius..radius) {
                    val px = (x + dx).coerceIn(0, width - 1)
                    val color = pixels[y * width + px]
                    a += (color ushr 24) and 0xFF
                    r += (color ushr 16) and 0xFF
                    g += (color ushr 8) and 0xFF
                    b += color and 0xFF
                    count++
                }
                horizontal[y * width + x] = ((a / count) shl 24) or
                    ((r / count) shl 16) or
                    ((g / count) shl 8) or
                    (b / count)
            }
        }

        val output = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dy in -radius..radius) {
                    val py = (y + dy).coerceIn(0, height - 1)
                    val color = horizontal[py * width + x]
                    a += (color ushr 24) and 0xFF
                    r += (color ushr 16) and 0xFF
                    g += (color ushr 8) and 0xFF
                    b += color and 0xFF
                    count++
                }
                output[y * width + x] = ((a / count) shl 24) or
                    ((r / count) shl 16) or
                    ((g / count) shl 8) or
                    (b / count)
            }
        }

        return Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888)
    }
}
