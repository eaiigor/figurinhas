package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.ImageDecoder
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.igorlima.figurinhas.video.Enquadre
import dev.igorlima.figurinhas.video.Trecho
import dev.igorlima.figurinhas.video.VideoSource
import dev.igorlima.figurinhas.video.enquadrar
import dev.igorlima.figurinhas.video.tamanhoDoQuadro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/** Repete o trecho (com som se [comSom]). Com [parado], mostra só aquele momento (o dedo está numa ponta). */
@Composable
fun TocadorDeTrecho(fonte: VideoSource, trecho: Trecho, enquadre: Enquadre, parado: Long?, onPosicao: (Long) -> Unit, modifier: Modifier = Modifier, comSom: Boolean = false) {
    val uri = fonte.uri
    Box(modifier) {
        if (uri != null) TocadorDeVideo(uri, fonte, trecho, enquadre, parado, onPosicao, comSom && fonte.temSom)
        else TocadorDeGif(fonte, trecho, enquadre, parado, onPosicao)
    }
}

@Composable
private fun TocadorDeVideo(uri: Uri, fonte: VideoSource, trecho: Trecho, enquadre: Enquadre, parado: Long?, onPosicao: (Long) -> Unit, comSom: Boolean) {
    val contexto = LocalContext.current
    val tocador = remember(uri) { MediaPlayer() }
    var pronto by remember(uri) { mutableStateOf(false) }
    val vida by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val avisar by rememberUpdatedState(onPosicao)
    DisposableEffect(uri) {
        runCatching {
            tocador.setOnPreparedListener { it.setVolume(0f, 0f); pronto = true }
            tocador.setOnErrorListener { _, _, _ -> pronto = false; true }
            tocador.setDataSource(contexto, uri)
            tocador.prepareAsync()
        }
        onDispose { pronto = false; tocador.release() }
    }
    LaunchedEffect(pronto, comSom) { if (pronto) runCatching { val v = if (comSom) 1f else 0f; tocador.setVolume(v, v) } }
    LaunchedEffect(pronto, parado, trecho.inicio, trecho.fim, vida.isAtLeast(Lifecycle.State.STARTED)) {
        if (!pronto) return@LaunchedEffect
        runCatching {
            if (!vida.isAtLeast(Lifecycle.State.STARTED)) { tocador.pause(); return@LaunchedEffect }
            if (parado != null) {
                if (tocador.isPlaying) tocador.pause()
                tocador.irPara(parado)
                return@LaunchedEffect
            }
        }
        while (true) {
            runCatching { tocador.irPara(trecho.inicio); tocador.start() }
            delay(120)
            while (runCatching { tocador.isPlaying && tocador.currentPosition < trecho.fim }.getOrDefault(false)) {
                avisar(tocador.currentPosition.toLong())
                delay(30)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val lado = constraints.maxWidth.toFloat()
        AndroidView(
            factory = { c ->
                TextureView(c).apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(s: SurfaceTexture, w: Int, h: Int) { runCatching { tocador.setSurface(Surface(s)) } }
                        override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) = Unit
                        override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean { runCatching { tocador.setSurface(null) }; return true }
                        override fun onSurfaceTextureUpdated(s: SurfaceTexture) = Unit
                    }
                }
            },
            update = { it.setTransform(matrizDoEnquadre(fonte.largura, fonte.altura, enquadre, lado)) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun MediaPlayer.irPara(ms: Long) {
    if (Build.VERSION.SDK_INT >= 26) seekTo(ms, MediaPlayer.SEEK_CLOSEST) else seekTo(ms.toInt())
}

/** O TextureView estica o vídeo no quadrado todo; isto devolve a proporção e põe no lugar do [e]. */
internal fun matrizDoEnquadre(largura: Int, altura: Int, e: Enquadre, lado: Float): Matrix {
    val k = lado / if (e.inteiro) maxOf(largura, altura) else minOf(largura, altura)
    val w = largura * k
    val h = altura * k
    return Matrix().apply {
        setScale(w / lado, h / lado)
        postTranslate((lado - w) * if (e.inteiro) 0.5f else e.px, (lado - h) * if (e.inteiro) 0.5f else e.py)
    }
}

@Composable
private fun TocadorDeGif(fonte: VideoSource, trecho: Trecho, enquadre: Enquadre, parado: Long?, onPosicao: (Long) -> Unit) {
    var quadro by remember(fonte) { mutableStateOf<Bitmap?>(null) }
    val avisar by rememberUpdatedState(onPosicao)
    LaunchedEffect(fonte, trecho.inicio, trecho.fim, enquadre, parado) {
        val (w, h) = tamanhoDoQuadro(fonte.largura, fonte.altura, enquadre)
        var ms = parado ?: trecho.inicio
        while (true) {
            quadro = withContext(Dispatchers.Default) { fonte.quadro(ms, w, h)?.let { enquadrar(it, enquadre) } } ?: quadro
            if (parado != null) break
            avisar(ms)
            delay(50)
            ms += 50
            if (ms >= trecho.fim) ms = trecho.inicio
        }
    }
    quadro?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize()) }
}

/** Figurinha salva. As animadas se mexem do Android 9 para cima; antes disso fica o primeiro quadro. */
@Composable
fun FigurinhaSalva(arquivo: File, animada: Boolean, modifier: Modifier = Modifier, descricao: String? = null) {
    if (animada && Build.VERSION.SDK_INT >= 28) FigurinhaMexendo(arquivo, modifier, descricao)
    else FigurinhaArquivo(arquivo, modifier, descricao)
}

@RequiresApi(28)
/** Toca o som da figurinha uma vez cada vez que [vez] muda (como o WhatsApp faz ao tocar nela). */
@Composable
fun TocarSom(arquivo: File?, vez: Int) {
    val contexto = LocalContext.current
    DisposableEffect(arquivo?.path, vez) {
        val p = arquivo?.takeIf { it.exists() }?.let { f ->
            runCatching { MediaPlayer().apply { setDataSource(f.path); setOnPreparedListener { it.start() }; prepareAsync() } }.getOrNull()
        }
        onDispose { runCatching { p?.release() } }
    }
}

@Composable
private fun FigurinhaMexendo(arquivo: File, modifier: Modifier, descricao: String?) {
    val desenho by produceState<android.graphics.drawable.Drawable?>(null, arquivo.path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                // Na grade aparece pequena: metade do tamanho gasta um quarto da memória.
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(arquivo)) { d, _, _ -> d.setTargetSize(256, 256) }
            }.getOrNull()
        }
    }
    DisposableEffect(desenho) {
        (desenho as? AnimatedImageDrawable)?.start()
        onDispose { (desenho as? AnimatedImageDrawable)?.stop() }
    }
    AndroidView(
        factory = { ImageView(it) },
        update = { it.setImageDrawable(desenho); it.contentDescription = descricao },
        modifier = modifier,
    )
}
