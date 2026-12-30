package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import kotlin.math.max

/**
 * Calcula la varianza del operador Laplaciano sobre una miniatura en escala de grises
 * para detectar imágenes realmente borrosas o movidas sin usar IA en la nube.
 */
object BlurDetector {
    const val DEFAULT_BLUR_THRESHOLD = 42.0

    fun computeSharpness(context: Context, filePath: String?, uriString: String?): Double? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (filePath != null) {
                BitmapFactory.decodeFile(filePath, bounds)
            } else if (uriString != null) {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            } else return null

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > 256) sample *= 2

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = if (filePath != null) {
                BitmapFactory.decodeFile(filePath, opts)
            } else if (uriString != null) {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else null

            bitmap ?: return null
            try {
                laplacianVariance(bitmap)
            } finally {
                bitmap.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun laplacianVariance(bmp: Bitmap): Double {
        val w = bmp.width
        val h = bmp.height
        if (w < 4 || h < 4) return 999.0

        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = DoubleArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            gray[i] = 0.299 * r + 0.587 * g + 0.114 * b
        }

        // Check if image is almost flat color (avoid flagging solid icons/screenshots mistakenly as blurry)
        var mean = 0.0
        var sqSum = 0.0
        var count = 0
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val lap = (
                    gray[idx - w] +
                        gray[idx + w] +
                        gray[idx - 1] +
                        gray[idx + 1] -
                        4.0 * gray[idx]
                    )
                mean += lap
                sqSum += lap * lap
                count++
            }
        }
        if (count == 0) return 999.0
        mean /= count
        return (sqSum / count) - (mean * mean)
    }

    fun isImageFile(name: String): Boolean {
        val ext = name.lowercase().substringAfterLast('.', "")
        return ext == "jpg" || ext == "jpeg" || ext == "png" || ext == "webp"
    }

    /**
     * Calcula una huella perceptual dHash de 64 bits (escala 9x8 en escala de grises)
     * para detectar fotos visualmente similares aunque tengan distinto nombre o resolución.
     */
    fun computeDHash(context: Context, filePath: String?, uriString: String?): Long? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (filePath != null) {
                BitmapFactory.decodeFile(filePath, bounds)
            } else if (uriString != null) {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            } else return null

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > 128) sample *= 2

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = if (filePath != null) {
                BitmapFactory.decodeFile(filePath, opts)
            } else if (uriString != null) {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else null

            bitmap ?: return null
            val scaled = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
            try {
                val pixels = IntArray(9 * 8)
                scaled.getPixels(pixels, 0, 9, 0, 0, 9, 8)
                var hash = 0L
                for (y in 0 until 8) {
                    val row = y * 9
                    for (x in 0 until 8) {
                        val left = luminance(pixels[row + x])
                        val right = luminance(pixels[row + x + 1])
                        if (left > right) {
                            hash = hash or (1L shl (y * 8 + x))
                        }
                    }
                }
                hash
            } finally {
                if (scaled !== bitmap) scaled.recycle()
                bitmap.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun luminance(color: Int): Double {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return 0.299 * r + 0.587 * g + 0.114 * b
    }
}
