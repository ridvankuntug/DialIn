package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.NormalizedCropRect
import com.example.data.PhotoHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoHelperRobolectricTest {

    @Test
    fun `encodeUriToJpegBytes succeeds on large camera file URI`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "test_12mp_like.jpg")
        try {
            val bmp = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.rgb(120, 72, 48))
            tempFile.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            bmp.recycle()

            val result = PhotoHelper.encodeUriToJpegBytes(
                context = context,
                uri = Uri.fromFile(tempFile),
                maxDimensionPx = 720
            )
            assertTrue("Expected encode success, got: ${result.exceptionOrNull()}", result.isSuccess)
            val bytes = result.getOrThrow()
            assertTrue("Expected non-empty JPEG bytes", bytes.isNotEmpty())
            val dataUrl = PhotoHelper.encodeBytesToDataUrl(bytes)
            assertTrue("Expected compact base64 payload", dataUrl.length <= 200_000)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `prepareCropTempFile and encodeCroppedFileToJpegBytes crop and rotate cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = File(context.cacheDir, "test_crop_source.jpg")
        var cropTemp: File? = null
        try {
            val bmp = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.rgb(90, 55, 35))
            sourceFile.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            bmp.recycle()

            val prep = PhotoHelper.prepareCropTempFile(
                context = context,
                uri = Uri.fromFile(sourceFile),
                deleteSourceFile = sourceFile
            )
            assertTrue("Expected prepareCropTempFile success: ${prep.exceptionOrNull()}", prep.isSuccess)
            cropTemp = prep.getOrThrow()
            assertTrue("Expected temp crop file to exist", cropTemp.exists())
            assertTrue("Expected source file deleted", !sourceFile.exists())

            val square = NormalizedCropRect.centeredAspect(1200, 800, 1f)
            val encoded = PhotoHelper.encodeCroppedFileToJpegBytes(
                file = cropTemp,
                cropRect = square,
                rotationDegrees = 90,
                maxDimensionPx = 720
            )
            assertTrue("Expected cropped encode success: ${encoded.exceptionOrNull()}", encoded.isSuccess)
            val outBytes = encoded.getOrThrow()
            val outBmp = BitmapFactory.decodeByteArray(outBytes, 0, outBytes.size)
            assertTrue("Expected valid decoded cropped bitmap", outBmp != null)
            assertTrue("Expected compact base64 payload", PhotoHelper.encodeBytesToDataUrl(outBytes).length <= 200_000)
            // After 90° rotation of 1200x800 -> 800x1200, applying centeredAspect(1200,800,1f)
            // produces a cropped bitmap smaller than the original max side.
            assertTrue("Expected cropped width > 0", outBmp!!.width > 0)
            assertTrue("Expected cropped height > 0", outBmp.height > 0)
            outBmp.recycle()

            val centered = NormalizedCropRect.centeredAspect(1000, 500, 1f)
            assertEquals(0.25f, centered.left, 0.01f)
            assertEquals(0.75f, centered.right, 0.01f)
            assertEquals(0f, centered.top, 0.01f)
            assertEquals(1f, centered.bottom, 0.01f)
        } finally {
            sourceFile.delete()
            cropTemp?.delete()
        }
    }
}
