package dev.igorlima.figurinhas.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.TextSpec
import dev.igorlima.figurinhas.video.Enquadre
import dev.igorlima.figurinhas.video.JANELA_MS
import dev.igorlima.figurinhas.video.Trecho
import dev.igorlima.figurinhas.video.VideoSource
import dev.igorlima.figurinhas.video.VideoState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ABAS_VIDEO = listOf("Trecho", "Frase", "Borda")

/** Escolhe o trecho de um vídeo ou GIF, põe frase e borda e salva como figurinha animada. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoScreen(
    estado: VideoState,
    titulo: String,
    naLista: Boolean,
    nomePasta: String,
    corPasta: Color,
    salvando: Boolean,
    progresso: Float,
    onVoltar: () -> Unit,
    onTrecho: (Trecho) -> Unit,
    onEnquadre: (Enquadre) -> Unit,
    onBorda: (Border) -> Unit,
    onFrase: (TextSpec) -> Unit,
    onComSom: (Boolean) -> Unit,
    onEscolherPasta: () -> Unit,
    onSalvar: () -> Unit,
) {
    var aba by remember(estado.source) { mutableStateOf(0) }
    // Acompanham o dedo aqui; o ViewModel só recebe quando solta (a prévia não roda a cada quadro).
    var trecho by remember(estado.source) { mutableStateOf(estado.trecho) }
    var enquadre by remember(estado.source) { mutableStateOf(estado.enquadre) }
    var janela by remember(estado.source) { mutableLongStateOf(0L) }
    /** Com o dedo numa ponta, o momento que ela mostra; `null` = tocando. */
    var parado by remember(estado.source) { mutableStateOf<Long?>(null) }
    var agulha by remember(estado.source) { mutableLongStateOf(0L) }
    val campoFrase = remember { AreaDoCampo() }
    val baixa = LocalConfiguration.current.screenHeightDp < 480

    Column(
        Modifier.fillMaxSize().background(Cores.Branco).fecharTecladoAoTocarFora(campoFrase, LocalFocusManager.current).imePadding()
            .then(if (baixa) Modifier.verticalScroll(rememberScrollState()) else Modifier),
    ) {
        CabecalhoSimples(titulo, onVoltar)

        Box(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().then(if (baixa) Modifier.height(280.dp) else Modifier.weight(0.59f)),
            contentAlignment = Alignment.Center,
        ) {
            val forma = RoundedCornerShape(20.dp)
            Box(Modifier.aspectRatio(1f).clip(forma).papel().border(2.dp, Cores.Tinta, forma), contentAlignment = Alignment.Center) {
                when {
                    // Salvando, o tocador sai: ele disputaria o vídeo com a conversão.
                    aba == 0 && !salvando -> TocadorDeTrecho(
                        estado.source, trecho, enquadre, parado, onPosicao = { agulha = it }, comSom = estado.comSom,
                        modifier = Modifier.fillMaxSize().then(
                            if (enquadre.inteiro) Modifier
                            else Modifier.arrastarEnquadre(estado.source, { enquadre }, { enquadre = it }, { onEnquadre(enquadre) }),
                        ),
                    )
                    estado.preview != null -> PreviaComFrase(
                        estado.preview, estado.text, Modifier.padding(8.dp).fillMaxSize(),
                        onFrase = if (aba == 1 && !salvando && !estado.text.isBlank) onFrase else null,
                    )
                    else -> CircularProgressIndicator(color = Cores.Cobalto, strokeWidth = 3.dp)
                }
                // Só aparece quando o vídeo tem som (GIF nunca tem).
                if (estado.source.temSom) BotaoSom(estado.comSom, ativo = !salvando, onComSom, Modifier.align(Alignment.TopEnd).padding(10.dp))
            }
        }

        Abas(ABAS_VIDEO, aba) { if (!salvando) aba = it }

        key(aba) {
            Column(
                Modifier.fillMaxWidth().then(if (baixa) Modifier else Modifier.weight(0.41f).verticalScroll(rememberScrollState()))
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (aba == 0) 8.dp else 12.dp),
            ) {
                when (aba) {
                    0 -> ControlesTrecho(
                        estado.source, trecho, janela, agulha.takeIf { parado == null }, enquadre, ativo = !salvando,
                        onMudar = { novo, mostrar -> trecho = novo; parado = mostrar },
                        onSoltar = { parado = null; onTrecho(trecho) },
                        onJanela = { janela = it; trecho = trecho.movidoPara(it); parado = it },
                        onEnquadre = { enquadre = it; onEnquadre(it) },
                    )
                    1 -> ControlesFrase(estado.text, onFrase, campo = Modifier.marcarCampo(campoFrase))
                    else -> ControlesBorda(estado.border, onBorda)
                }
            }
        }

        if (!WindowInsets.isImeVisible) Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!naLista) SalvarEm(nomePasta, corPasta) { if (!salvando) onEscolherPasta() }
            BotaoPrincipal(
                when { naLista -> "Pronto"; salvando -> "Criando… ${(progresso * 100).roundToInt()}%"; else -> "Salvar figurinha" },
                onSalvar, Modifier.fillMaxWidth().then(if (naLista) Modifier.padding(top = 12.dp) else Modifier), habilitado = !salvando,
            )
        }
    }
}

/** "Com som" / "Sem som" no canto do vídeo: liga e desliga o som da figurinha (e da prévia). */
@Composable
private fun BotaoSom(comSom: Boolean, ativo: Boolean, onComSom: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val forma = androidx.compose.foundation.shape.RoundedCornerShape(50)
    androidx.compose.foundation.layout.Row(
        modifier.height(40.dp).clip(forma).background(if (comSom) Cores.Branco else Cores.Tinta.copy(alpha = 0.75f))
            .border(2.dp, Cores.Tinta, forma)
            .alternarSom(comSom, ativo, onComSom)
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val cor = if (comSom) Cores.Tinta else Cores.Branco
        androidx.compose.material3.Icon(if (comSom) Icones.Som else Icones.SemSom, contentDescription = null, tint = cor, modifier = Modifier.size(22.dp))
        Text(if (comSom) "Com som" else "Sem som", style = Texto.BotaoSec.copy(fontSize = 14.sp, color = cor), modifier = Modifier.padding(start = 6.dp))
    }
}

private fun Modifier.alternarSom(on: Boolean, ativo: Boolean, onChange: (Boolean) -> Unit) =
    toggleable(value = on, enabled = ativo, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onChange)
        .semantics { contentDescription = "Som da figurinha" }

private fun segundos(ms: Long) = String.format(Locale("pt", "BR"), "%.1f", ms / 1000f)
private fun relogio(ms: Long) = "${ms / 60_000}:${String.format(Locale("pt", "BR"), "%04.1f", (ms % 60_000) / 1000f)}"

@Composable
private fun ControlesTrecho(
    fonte: VideoSource,
    trecho: Trecho,
    janela: Long,
    agulha: Long?,
    enquadre: Enquadre,
    ativo: Boolean,
    onMudar: (Trecho, mostrar: Long) -> Unit,
    onSoltar: () -> Unit,
    onJanela: (Long) -> Unit,
    onEnquadre: (Enquadre) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("${segundos(trecho.duracao)} segundos", style = Texto.Rotulo)
        Text("${relogio(trecho.inicio)} até ${relogio(trecho.fim)}", style = Texto.Corpo.copy(fontSize = 14.sp))
    }
    LinhaDoTempo(fonte, trecho, janela, agulha, ativo, onMudar, onSoltar)
    if (trecho.total > JANELA_MS) {
        Column {
            Text("Vídeo longo: ande até a parte que você quer", style = Texto.Corpo.copy(fontSize = 14.sp))
            Slider(
                value = janela.toFloat(), onValueChange = { onJanela(it.toLong()) }, onValueChangeFinished = onSoltar, enabled = ativo,
                valueRange = 0f..(trecho.total - JANELA_MS).toFloat(),
                colors = SliderDefaults.colors(thumbColor = Cores.Cobalto, activeTrackColor = Cores.Cobalto, inactiveTrackColor = Cores.Grade),
                modifier = Modifier.height(34.dp).semantics { contentDescription = "Parte do vídeo" },
            )
        }
    }
    if (fonte.largura != fonte.altura) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((rotulo, inteiro) in listOf("Preencher" to false, "Vídeo inteiro" to true)) {
                val ativa = enquadre.inteiro == inteiro
                Box(Modifier.weight(1f).height(42.dp).opcao(ativa) { if (ativo) onEnquadre(enquadre.copy(inteiro = inteiro)) }, contentAlignment = Alignment.Center) {
                    Text(rotulo, style = Texto.BotaoSec.copy(fontSize = 15.sp, color = if (ativa) Cores.Branco else Cores.Tinta))
                }
            }
        }
        if (!enquadre.inteiro) Text("Arraste a imagem para escolher o que aparece.", style = Texto.Corpo.copy(fontSize = 13.sp))
    }
}

private enum class Pega { INICIO, FIM, MEIO }

/** Miniaturas do vídeo com o trecho marcado: as pontas azuis cortam, o meio arrasta tudo. */
@Composable
private fun LinhaDoTempo(
    fonte: VideoSource,
    trecho: Trecho,
    janela: Long,
    agulha: Long?,
    ativo: Boolean,
    onMudar: (Trecho, mostrar: Long) -> Unit,
    onSoltar: () -> Unit,
) {
    val visivel = minOf(JANELA_MS, trecho.total)
    val minis = remember(fonte) { mutableStateMapOf<Int, Bitmap>() }
    LaunchedEffect(fonte, janela) {
        delay(150) // andando rápido pela barra, só carrega onde parou
        val lado = 160f / minOf(fonte.largura, fonte.altura)
        for (i in 0 until MINIS) {
            val ms = janela + visivel * (2 * i + 1) / (2 * MINIS)
            val b = withContext(Dispatchers.IO) {
                runCatching { fonte.quadro(ms, (fonte.largura * lado).roundToInt(), (fonte.altura * lado).roundToInt()) }.getOrNull()
            }
            if (b != null) minis[i] = b
        }
    }
    val atual by rememberUpdatedState(trecho)
    val janelaAtual by rememberUpdatedState(janela)
    val mudar by rememberUpdatedState(onMudar)
    val soltar by rememberUpdatedState(onSoltar)
    Canvas(
        Modifier.fillMaxWidth().height(58.dp)
            .semantics { contentDescription = "Trecho do vídeo: arraste as pontas para cortar ou o meio para mover" }
            .pointerInput(fonte, ativo) {
                if (!ativo) return@pointerInput
                awaitEachGesture {
                    val toque = awaitFirstDown()
                    val ponta = PONTA.toPx()
                    val util = size.width - 2 * ponta
                    val base = atual
                    val j = janelaAtual
                    fun x(ms: Long) = ponta + (ms - j) * util / visivel
                    val doInicio = abs(toque.position.x - (x(base.inicio) - ponta / 2))
                    val doFim = abs(toque.position.x - (x(base.fim) + ponta / 2))
                    // Para fora do trecho a ponta pega de longe; para dentro, pouco, senão rouba o toque do meio.
                    val dentro = toque.position.x in x(base.inicio)..x(base.fim)
                    val alcance = (if (dentro) 18.dp else 28.dp).toPx()
                    val pega = when {
                        doInicio <= alcance && doInicio <= doFim -> Pega.INICIO
                        doFim <= alcance -> Pega.FIM
                        dentro -> Pega.MEIO
                        else -> return@awaitEachGesture
                    }
                    toque.consume()
                    var mexeu = false
                    while (true) {
                        val dedo = awaitPointerEvent().changes.firstOrNull { it.id == toque.id } ?: break
                        val ms = ((dedo.position.x - toque.position.x) * visivel / util).toLong()
                        dedo.consume()
                        if (ms != 0L || mexeu) {
                            mexeu = true
                            // Nunca sai do pedaço que está à vista.
                            val novo = when (pega) {
                                Pega.INICIO -> base.comInicio(maxOf(j, base.inicio + ms))
                                Pega.FIM -> base.comFim(minOf(j + visivel, base.fim + ms))
                                Pega.MEIO -> base.movidoPara((base.inicio + ms).coerceIn(j, maxOf(j, j + visivel - base.duracao)))
                            }
                            mudar(novo, if (pega == Pega.FIM) novo.fim else novo.inicio)
                        }
                        if (!dedo.pressed) break
                    }
                    if (mexeu) soltar()
                }
            },
    ) {
        val ponta = PONTA.toPx()
        val util = size.width - 2 * ponta
        val topo = 4.dp.toPx()
        val alto = size.height - 2 * topo
        fun x(ms: Long) = ponta + (ms - janela) * util / visivel
        drawRect(Cores.Grade, Offset(ponta, topo), Size(util, alto))
        val larg = util / MINIS
        minis.forEach { (i, b) ->
            val k = maxOf(larg / b.width, alto / b.height)
            val w = (larg / k).roundToInt().coerceIn(1, b.width)
            val h = (alto / k).roundToInt().coerceIn(1, b.height)
            drawImage(
                b.asImageBitmap(), IntOffset((b.width - w) / 2, (b.height - h) / 2), IntSize(w, h),
                IntOffset((ponta + i * larg).roundToInt(), topo.roundToInt()), IntSize(larg.roundToInt() + 1, alto.roundToInt()),
            )
        }
        val a = x(trecho.inicio)
        val b = x(trecho.fim)
        val veu = Cores.Branco.copy(alpha = 0.72f)
        drawRect(veu, Offset(ponta, topo), Size((a - ponta).coerceAtLeast(0f), alto))
        drawRect(veu, Offset(b, topo), Size((ponta + util - b + 1).coerceAtLeast(0f), alto))
        drawRect(Cores.Cobalto, Offset(a, 0f), Size(b - a, topo))
        drawRect(Cores.Cobalto, Offset(a, size.height - topo), Size(b - a, topo))
        for (esq in listOf(a - ponta, b)) {
            drawRoundRect(Cores.Cobalto, Offset(esq, 0f), Size(ponta, size.height), CornerRadius(5.dp.toPx()))
            val risco = 3.dp.toPx()
            drawRoundRect(Cores.Branco, Offset(esq + (ponta - risco) / 2, size.height * 0.33f), Size(risco, size.height * 0.34f), CornerRadius(risco / 2))
        }
        if (agulha != null && agulha in trecho.inicio..trecho.fim) drawRect(Cores.Tinta, Offset(x(agulha) - 1.dp.toPx(), topo), Size(2.5.dp.toPx(), alto))
    }
}

private const val MINIS = 8
private val PONTA = 18.dp

/** Um dedo arrasta a imagem dentro do quadrado. */
private fun Modifier.arrastarEnquadre(fonte: VideoSource, atual: () -> Enquadre, onMudar: (Enquadre) -> Unit, onSoltar: () -> Unit) =
    pointerInput(fonte) {
        detectDragGestures(onDragEnd = onSoltar, onDragCancel = onSoltar) { mudanca, d ->
            mudanca.consume()
            val k = size.width.toFloat() / minOf(fonte.largura, fonte.altura)
            val sobraX = fonte.largura * k - size.width
            val sobraY = fonte.altura * k - size.height
            val e = atual()
            onMudar(
                e.copy(
                    px = if (sobraX > 1f) (e.px - d.x / sobraX).coerceIn(0f, 1f) else e.px,
                    py = if (sobraY > 1f) (e.py - d.y / sobraY).coerceIn(0f, 1f) else e.py,
                ),
            )
        }
    }
