package dev.igorlima.figurinhas.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import java.io.Closeable

/** De onde saem os quadros: vídeo ou GIF. [uri] existe quando dá para tocar no tocador do Android. */
interface VideoSource : Closeable {
    val uri: Uri?
    val largura: Int
    val altura: Int
    val duracaoMs: Long

    /** Quadro em [ms] cabendo em [w]×[h]; `null` se o celular não conseguir ler. */
    fun quadro(ms: Long, w: Int, h: Int): Bitmap?

    /** Se tem som pra levar pra figurinha. GIF nunca tem. */
    val temSom: Boolean get() = false

    /** O som do trecho já no formato do WhatsApp; `null` se não tiver. Pode demorar: chamar fora da tela. */
    fun som(inicioMs: Long, fimMs: Long): Som? = null
}

class ArquivoDeVideo(context: Context, override val uri: Uri) : VideoSource {
    private val contexto = context.applicationContext
    override val temSom = temAudio(contexto, uri)
    override fun som(inicioMs: Long, fimMs: Long) = if (temSom) extrairSom(contexto, uri, inicioMs, fimMs) else null
    private val leitor = MediaMetadataRetriever()
    private var fechado = false
    override val largura: Int
    override val altura: Int
    override val duracaoMs: Long

    init {
        try {
            leitor.setDataSource(context, uri)
            fun n(chave: Int) = leitor.extractMetadata(chave)?.toLongOrNull() ?: 0L
            val w = n(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val h = n(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            val deitado = n(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0L
            largura = if (deitado) h else w
            altura = if (deitado) w else h
            duracaoMs = n(MediaMetadataRetriever.METADATA_KEY_DURATION)
            require(w > 0 && h > 0 && duracaoMs > 0) { "Vídeo sem imagem" }
        } catch (e: Exception) {
            leitor.release()
            throw e
        }
    }

    @Synchronized
    override fun quadro(ms: Long, w: Int, h: Int): Bitmap? {
        if (fechado) return null
        // CLOSEST_SYNC seria mais rápido, mas repete a mesma imagem em vídeo com poucos quadros-chave.
        val modo = MediaMetadataRetriever.OPTION_CLOSEST
        if (Build.VERSION.SDK_INT >= 27) return leitor.getScaledFrameAtTime(ms * 1000, modo, w, h)
        val cheio = leitor.getFrameAtTime(ms * 1000, modo) ?: return null
        return Bitmap.createScaledBitmap(cheio, w, h, true)
    }

    @Synchronized
    override fun close() {
        if (!fechado) leitor.release()
        fechado = true
    }
}

/** GIF animado. `Movie` é antigo, mas desenha o GIF em qualquer momento sem biblioteca nova. */
@Suppress("DEPRECATION")
class ArquivoGif(private val filme: android.graphics.Movie) : VideoSource {
    override val uri: Uri? = null
    override val largura = filme.width()
    override val altura = filme.height()
    override val duracaoMs = filme.duration().toLong()

    @Synchronized
    override fun quadro(ms: Long, w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        filme.setTime(ms.toInt().coerceIn(0, (duracaoMs - 1).toInt()))
        val c = Canvas(b)
        c.scale(w.toFloat() / largura, h.toFloat() / altura)
        filme.draw(c, 0f, 0f)
        return b
    }

    override fun close() = Unit
}

/** Vídeo ou GIF animado em [uri]; `null` se for foto (inclusive GIF de um quadro só). */
@Suppress("DEPRECATION")
fun abrirVideo(context: Context, uri: Uri): VideoSource? {
    val tipo = context.contentResolver.getType(uri).orEmpty()
    return when {
        tipo.startsWith("video/") -> ArquivoDeVideo(context, uri)
        tipo == "image/gif" -> {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            android.graphics.Movie.decodeByteArray(bytes, 0, bytes.size)
                ?.takeIf { it.duration() > 0 && it.width() > 0 && it.height() > 0 }?.let { ArquivoGif(it) }
        }
        else -> null
    }
}
