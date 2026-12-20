package dev.igorlima.figurinhas.sticker

import android.graphics.Bitmap
import android.os.Build
import java.io.ByteArrayOutputStream

/** Limites do WhatsApp. */
const val MAX_STICKER_BYTES = 100_000
const val MAX_TRAY_BYTES = 50_000
const val TRAY_SIZE = 96

/** WebP com a melhor qualidade que ainda cabe em [MAX_STICKER_BYTES]. */
fun encodeStickerWebp(bitmap: Bitmap): ByteArray {
    for (quality in 90 downTo 10 step 10) {
        val bytes = compressWebp(bitmap, quality)
        if (bytes.size <= MAX_STICKER_BYTES) return bytes
    }
    throw IllegalStateException("A figurinha ficou grande demais para o WhatsApp.")
}

internal fun compressWebp(bitmap: Bitmap, quality: Int): ByteArray {
    @Suppress("DEPRECATION")
    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
    return ByteArrayOutputStream().use { out ->
        bitmap.compress(format, quality, out)
        out.toByteArray()
    }
}

/** Ícone da bandeja do pacote: PNG 96×96. */
fun encodeTrayPng(sticker: Bitmap): ByteArray {
    val small = Bitmap.createScaledBitmap(sticker, TRAY_SIZE, TRAY_SIZE, true)
    return ByteArrayOutputStream().use { out ->
        small.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    }
}
