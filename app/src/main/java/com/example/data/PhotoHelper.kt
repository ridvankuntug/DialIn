package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Compresses Photo Picker images into compact JPEG data URIs (< 180 KB base64)
 * so household members see bean labels, stations, and grind dial photos across
 * devices directly via Firestore without requiring broad storage permissions or
 * a separate Cloud Storage bucket.
 */
object PhotoHelper {

    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val MAX_BASE64_LENGTH = 185_000

    suspend fun encodeUriToDataUrl(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 720
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: error("Cannot open image stream")

            val rawMax = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (rawMax / sampleSize > maxDimensionPx * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Failed to decode image")

            val orientation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val rotated = applyExifOrientation(decoded, orientation)
            var working = scaleDownIfNeeded(rotated, maxDimensionPx)
            if (working !== decoded && rotated !== decoded) {
                decoded.recycle()
            }
            if (working !== rotated) {
                rotated.recycle()
            }

            var encoded = compressToBudget(working)
            var attempt = 0
            while (encoded.length > MAX_BASE64_LENGTH && attempt < 3) {
                val nextDim = (max(working.width, working.height) * 0.72f).toInt().coerceAtLeast(320)
                val smaller = scaleDownIfNeeded(working, nextDim)
                if (smaller === working) break
                working.recycle()
                working = smaller
                encoded = compressToBudget(working)
                attempt++
            }
            working.recycle()

            check(encoded.length <= MAX_BASE64_LENGTH) { "Image exceeds Firestore size limit" }
            DATA_URI_PREFIX + encoded
        }
    }

    fun decodeDataUrlToBitmap(dataUrl: String?): Bitmap? {
        if (dataUrl.isNullOrBlank()) return null
        return runCatching {
            val rawBase64 = if (dataUrl.startsWith(DATA_URI_PREFIX)) {
                dataUrl.removePrefix(DATA_URI_PREFIX)
            } else {
                dataUrl.substringAfter("base64,", "")
            }
            if (rawBase64.isBlank()) return null
            val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun compressToBudget(bitmap: Bitmap): String {
        val qualities = listOf(72, 60, 48, 36)
        var best = ""
        val baos = ByteArrayOutputStream()
        for (q in qualities) {
            baos.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            best = b64
            if (b64.length <= MAX_BASE64_LENGTH) {
                return b64
            }
        }
        return best
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val currentMax = max(width, height)
        if (currentMax <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / currentMax.toFloat()
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }
}
