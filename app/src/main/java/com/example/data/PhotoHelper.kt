package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/**
 * Compresses Photo Picker & Camera images into compact JPEG payloads (< 185 KB base64)
 * for local device storage and short-lived Firestore relay synchronization.
 */
object PhotoHelper {

    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val MAX_BASE64_LENGTH = 185_000

    suspend fun encodeUriToJpegBytes(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 720
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val targetMaxDim = maxDimensionPx.coerceAtLeast(160)
            val decoded = decodeScaledBitmap(context, uri, targetMaxDim)
            var working = scaleDownIfNeeded(decoded, targetMaxDim)
            if (working !== decoded) {
                decoded.recycle()
            }

            var jpegBytes = compressToJpegBudget(working)
            var attempt = 0
            while (base64LengthForBytes(jpegBytes.size) > MAX_BASE64_LENGTH && attempt < 6) {
                val nextDim = (max(working.width, working.height) * 0.70f)
                    .toInt()
                    .coerceAtLeast(160)
                val smaller = scaleDownIfNeeded(working, nextDim)
                if (smaller === working) break
                working.recycle()
                working = smaller
                jpegBytes = compressToJpegBudget(working)
                attempt++
            }
            working.recycle()

            check(jpegBytes.isNotEmpty() && base64LengthForBytes(jpegBytes.size) <= MAX_BASE64_LENGTH) {
                "Image exceeds relay size limit"
            }
            jpegBytes
        }
    }

    private fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedWithImageDecoder = runCatching {
                decodeWithImageDecoder(context, uri, maxDimensionPx)
            }.getOrNull()
            if (decodedWithImageDecoder != null) {
                return decodedWithImageDecoder
            }
        }
        return decodeWithBitmapFactory(context, uri, maxDimensionPx)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap {
        val appContext = context.applicationContext
        val filePath = uri.path
        val source = if (uri.scheme == "file" && !filePath.isNullOrBlank()) {
            ImageDecoder.createSource(File(filePath))
        } else {
            ImageDecoder.createSource(appContext.contentResolver, uri)
        }
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val srcW = info.size.width
            val srcH = info.size.height
            val rawMax = max(srcW, srcH)
            if (rawMax > maxDimensionPx && srcW > 0 && srcH > 0) {
                val ratio = maxDimensionPx.toFloat() / rawMax.toFloat()
                decoder.setTargetSize(
                    (srcW * ratio).toInt().coerceAtLeast(1),
                    (srcH * ratio).toInt().coerceAtLeast(1)
                )
            }
        }
    }

    private fun decodeWithBitmapFactory(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap {
        val resolver = context.applicationContext.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri) ?: error("Cannot open image stream")
        boundsStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        val initialSampleSize = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            val rawMax = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (rawMax / sample > maxDimensionPx * 2) {
                sample *= 2
            }
            sample
        } else {
            4
        }

        var decoded: Bitmap? = null
        var sampleSize = initialSampleSize
        for (retry in 0..2) {
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                if (retry > 0) {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
            }
            try {
                val imageStream = resolver.openInputStream(uri) ?: error("Cannot open image stream")
                decoded = imageStream.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
                if (decoded != null) break
            } catch (_: OutOfMemoryError) {
                sampleSize *= 2
            }
        }

        val baseBitmap = decoded ?: error("Failed to decode image")

        val orientation = runCatching {
            val filePath = uri.path
            if (uri.scheme == "file" && !filePath.isNullOrBlank()) {
                ExifInterface(filePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } else {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotated = applyExifOrientation(baseBitmap, orientation)
        if (rotated !== baseBitmap) {
            baseBitmap.recycle()
        }
        return rotated
    }

    suspend fun encodeUriToDataUrl(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 720
    ): Result<String> = encodeUriToJpegBytes(context, uri, maxDimensionPx).map { bytes ->
        encodeBytesToDataUrl(bytes)
    }

    fun encodeBytesToDataUrl(bytes: ByteArray): String =
        DATA_URI_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun decodeDataUrlToBytes(dataUrl: String?): ByteArray? {
        if (dataUrl.isNullOrBlank()) return null
        return runCatching {
            val rawBase64 = if (dataUrl.startsWith(DATA_URI_PREFIX)) {
                dataUrl.removePrefix(DATA_URI_PREFIX)
            } else {
                dataUrl.substringAfter("base64,", "")
            }
            if (rawBase64.isBlank()) return null
            Base64.decode(rawBase64, Base64.DEFAULT)
        }.getOrNull()
    }

    fun decodeDataUrlToBitmap(dataUrl: String?): Bitmap? {
        val bytes = decodeDataUrlToBytes(dataUrl) ?: return null
        return decodeBytesToBitmap(bytes)
    }

    fun decodeBytesToBitmap(bytes: ByteArray?): Bitmap? {
        if (bytes == null || bytes.isEmpty()) return null
        return runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun base64LengthForBytes(byteCount: Int): Int = ((byteCount + 2) / 3) * 4

    private fun compressToJpegBudget(bitmap: Bitmap): ByteArray {
        val qualities = listOf(76, 62, 48, 36, 26, 18)
        var best = ByteArray(0)
        val baos = ByteArrayOutputStream()
        for (q in qualities) {
            baos.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, baos)
            best = baos.toByteArray()
            if (base64LengthForBytes(best.size) <= MAX_BASE64_LENGTH) {
                return best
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
