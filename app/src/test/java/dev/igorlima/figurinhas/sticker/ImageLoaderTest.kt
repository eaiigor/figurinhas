package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageLoaderTest {
    @Test fun huge_photo_is_sampled() = assertEquals(2, sampleSizeFor(8000, 6000))
    @Test fun giant_photo_is_sampled() = assertEquals(8, sampleSizeFor(20000, 15000))
    @Test fun small_photo_untouched() = assertEquals(1, sampleSizeFor(1200, 900))
    @Test fun exif_90() = assertEquals(90, exifRotationDegrees(ExifInterface.ORIENTATION_ROTATE_90))
    @Test fun exif_270() = assertEquals(270, exifRotationDegrees(ExifInterface.ORIENTATION_ROTATE_270))
    @Test fun exif_normal() = assertEquals(0, exifRotationDegrees(ExifInterface.ORIENTATION_NORMAL))

    @Test fun loadBitmap_limits_side() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = File(context.cacheDir, "grande.png")
        val big = Bitmap.createBitmap(4000, 1000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        file.outputStream().use { big.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val loaded = loadBitmap(context, Uri.fromFile(file))

        assertEquals(2048, loaded.width)
        assertEquals(512, loaded.height)
        assertEquals(Bitmap.Config.ARGB_8888, loaded.config)
    }
}
