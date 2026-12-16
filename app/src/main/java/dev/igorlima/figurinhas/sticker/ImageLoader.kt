package dev.igorlima.figurinhas.sticker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlin.math.max

/**
 * Maior potência de 2 que ainda deixa o lado maior com pelo menos [maxSide] px.
 * Assim a foto de 50 MP da câmera não é decodificada inteira na memória.
 */
fun sampleSizeFor(srcW: Int, srcH: Int, maxSide: Int = 2048): Int {
    val longest = max(srcW, srcH)
    var sample = 1
    while (longest / (sample * 2) >= maxSide) sample *= 2
    return sample
}

fun exifRotationDegrees(orientation: Int): Int = when (orientation) {
    ExifInterface.ORIENTATION_ROTATE_90 -> 90
    ExifInterface.ORIENTATION_ROTATE_180 -> 180
    ExifInterface.ORIENTATION_ROTATE_270 -> 270
    else -> 0
}

/** Abre a imagem já reduzida (lado maior ≤ [maxSide]) e na orientação certa. */
fun loadBitmap(context: Context, uri: Uri, maxSide: Int = 2048): Bitmap {
    val resolver = context.contentResolver

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Não consegui abrir essa imagem." }

    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxSide)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
        ?: error("Não consegui abrir essa imagem.")

    val orientation = runCatching {
        resolver.openInputStream(uri).use { stream ->
            ExifInterface(stream!!).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val matrix = Matrix()
    val degrees = exifRotationDegrees(orientation)
    if (degrees != 0) matrix.postRotate(degrees.toFloat())
    val longest = max(decoded.width, decoded.height)
    if (longest > maxSide) {
        val scale = maxSide.toFloat() / longest
        matrix.postScale(scale, scale)
    }
    if (matrix.isIdentity && decoded.config == Bitmap.Config.ARGB_8888) return decoded

    val out = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    val result = if (out.config == Bitmap.Config.ARGB_8888) out else out.copy(Bitmap.Config.ARGB_8888, false)
    if (result !== decoded) decoded.recycle()
    return result
}
