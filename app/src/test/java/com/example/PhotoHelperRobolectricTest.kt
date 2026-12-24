package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.PhotoHelper
import kotlinx.coroutines.runBlocking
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
}
