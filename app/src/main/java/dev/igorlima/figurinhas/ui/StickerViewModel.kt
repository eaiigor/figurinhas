package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.igorlima.figurinhas.packs.Ordem
import dev.igorlima.figurinhas.packs.Pack
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.packs.pastaPara
import dev.igorlima.figurinhas.segment.ModelNotReadyException
import dev.igorlima.figurinhas.segment.SubjectCutter
import dev.igorlima.figurinhas.sticker.ADJUST_GROW_FRACTION
import dev.igorlima.figurinhas.sticker.ADJUST_MIN_KEEP
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.CropSpec
import dev.igorlima.figurinhas.sticker.cropBitmap
import dev.igorlima.figurinhas.sticker.FontKind
import dev.igorlima.figurinhas.sticker.TextSpec
import dev.igorlima.figurinhas.sticker.drawStickerText
import dev.igorlima.figurinhas.sticker.PontoN
import dev.igorlima.figurinhas.sticker.ShapeKind
import dev.igorlima.figurinhas.sticker.ShapeSpec
import dev.igorlima.figurinhas.sticker.applyMask
import dev.igorlima.figurinhas.sticker.intersectMasks
import dev.igorlima.figurinhas.sticker.lassoMask
import dev.igorlima.figurinhas.sticker.opaqueFraction
import dev.igorlima.figurinhas.sticker.shapeMask
import dev.igorlima.figurinhas.sticker.smoothTrace
import dev.igorlima.figurinhas.sticker.traceIsBigEnough
import dev.igorlima.figurinhas.sticker.encodeStickerWebp
import dev.igorlima.figurinhas.sticker.encodeTrayPng
import dev.igorlima.figurinhas.sticker.renderSticker
import dev.igorlima.figurinhas.video.Enquadre
import dev.igorlima.figurinhas.video.Trecho
import dev.igorlima.figurinhas.video.VideoSource
import dev.igorlima.figurinhas.video.VideoState
import dev.igorlima.figurinhas.video.criarAnimada
import dev.igorlima.figurinhas.video.montarQuadro
import dev.igorlima.figurinhas.video.quadroEm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Mode { CUTOUT, MANUAL, SHAPE, FULL }

const val MAX_BATCH = 30

/** Pastas criadas sozinhas quando nenhuma serve para o tipo da figurinha. */
const val PASTA_ANIMADAS = "Animadas"
const val PASTA_PARADAS = "Figurinhas"

/** Cada foto da lista guarda o mesmo estado do editor (modo, borda, recorte, prévia). */
typealias BatchItem = EditorState

const val MSG_NOTHING_TO_CUT = "Não achei nada pra recortar — usando a imagem completa."
const val MSG_CUT_FAILED = "Não consegui recortar essa — usando a imagem completa."
const val MSG_MODEL_NOT_READY = "Preparando o recorte automático… tente de novo em instantes."
const val MSG_TRACE_FIRST = "Contorne com o dedo o que vai virar figurinha."
const val MSG_TRACE_TOO_SMALL = "Contorne um pedaço maior da foto."
const val MSG_ADJUST_NOTHING = "Não achei a pessoa aí dentro — só suavizei o traço."
const val MSG_APPLIED_NOT_CROP = "Opções aplicadas em todas — o corte fica só nesta foto."
const val MSG_APPLIED_BORDER_ONLY = "Borda aplicada em todas — recorte manual e forma ficam só nesta foto."

data class EditorState(
    val source: Bitmap,
    val mode: Mode = Mode.CUTOUT,
    val border: Border = Border(),
    val preview: Bitmap? = null,
    val message: String? = null,
    val busy: Boolean = true,
    /** Resultado do recorte, guardado para não rodar o ML Kit de novo a cada ajuste. */
    val cutout: Bitmap? = null,
    val cutTried: Boolean = false,
    /** Sobe a cada mudança feita pela pessoa; um preview atrasado de versão antiga é descartado. */
    val rev: Int = 0,
    /** Recorte manual: o contorno feito com o dedo (coordenadas da foto, 0..1). */
    val trace: List<PontoN> = emptyList(),
    /** Resultado do "Ajustar ao contorno" (máscara); o traço original continua em [trace]. */
    val adjusted: Bitmap? = null,
    /** Qual dos dois usar: o ajustado ou o traço da pessoa. */
    val useAdjusted: Boolean = false,
    val shape: ShapeSpec = ShapeSpec(),
    /** Frase por cima da figurinha (só desta foto; "usar em todas" não copia). */
    val text: TextSpec = TextSpec(),
    /** Corte da imagem completa (só desta foto). */
    val crop: CropSpec = CropSpec(),
    /** Pediu "Ajustar ao contorno" e ainda não ficou pronto; quem refizer a prévia termina o ajuste. */
    val adjusting: Boolean = false,
) {
    /** Manual sem traço ainda: não há o que mostrar nem salvar. */
    val needsTrace: Boolean get() = mode == Mode.MANUAL && trace.isEmpty()

    /** Quadrado: a borda acompanha com quina reta. */
    val sharpCorners: Boolean get() = mode == Mode.SHAPE && shape.kind == ShapeKind.SQUARE
}

class StickerViewModel(
    private val store: PackStore,
    private val cutter: SubjectCutter,
    private val work: CoroutineDispatcher = Dispatchers.Default,
    initialTarget: String? = null,
    private val rememberTarget: (String) -> Unit = {},
    initialTargetAnimada: String? = null,
    private val rememberTargetAnimada: (String) -> Unit = {},
    initialOrdem: Ordem = Ordem.MEU_JEITO,
    private val rememberOrdem: (Ordem) -> Unit = {},
    /** Fonte de verdade de cada [FontKind] (vem do app; nos testes, a padrão). */
    private val fonte: (FontKind) -> Typeface = { Typeface.DEFAULT_BOLD },
) : ViewModel() {

    private val _packs = MutableStateFlow(store.packs())
    val packs: StateFlow<List<Pack>> = _packs.asStateFlow()

    private val _ordem = MutableStateFlow(initialOrdem)
    val ordem: StateFlow<Ordem> = _ordem.asStateFlow()

    /** Grupo aberto na tela; uma pasta aberta de dentro dele volta pra ele. */
    private val _openGroup = MutableStateFlow<String?>(null)
    val openGroup: StateFlow<String?> = _openGroup.asStateFlow()

    private val _openFolderId = MutableStateFlow<String?>(null)
    val openFolderId: StateFlow<String?> = _openFolderId.asStateFlow()

    private val _targetFolderId = MutableStateFlow(
        initialTarget?.takeIf { id -> _packs.value.any { it.id == id } } ?: _packs.value.first().id
    )
    val targetFolderId: StateFlow<String> = _targetFolderId.asStateFlow()

    /** Onde vão as animadas. Fica separado porque o WhatsApp não mistura animada com parada. */
    private val _targetAnimadaId = MutableStateFlow(initialTargetAnimada?.takeIf { id -> _packs.value.any { it.id == id } })
    val targetAnimadaId: StateFlow<String?> = _targetAnimadaId.asStateFlow()

    private val _editor = MutableStateFlow<EditorState?>(null)
    val editor: StateFlow<EditorState?> = _editor.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    /** Figurinhas recém-salvas, para a animação de "colar". */
    private val _justAdded = MutableStateFlow<Set<String>>(emptySet())
    val justAdded: StateFlow<Set<String>> = _justAdded.asStateFlow()

    private var renderJob: Job? = null

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** Carrega as fotos aqui (e não na Activity), para girar a tela no meio não perder nada. */
    fun openUris(uris: List<Uri>, loadVideo: (Uri) -> VideoSource? = { null }, load: suspend (Uri) -> Bitmap?) {
        if (uris.isEmpty()) return
        _loading.value = true
        viewModelScope.launch {
            try {
                val pedidas = uris.take(MAX_BATCH)
                val fotos = mutableListOf<Bitmap>()
                val animadas = mutableListOf<VideoSource>()
                var videoFalhou = false
                withContext(work) {
                    for (uri in pedidas) {
                        // Vídeo e GIF animado viram figurinha animada; o resto é foto (GIF de um quadro também).
                        val video = try { loadVideo(uri) } catch (e: CancellationException) { throw e } catch (_: Exception) { videoFalhou = true; continue }
                        if (video != null) { animadas += video; continue }
                        val foto = try { load(uri) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                        if (foto != null) fotos += foto
                    }
                }
                val abertas = fotos.size + animadas.size
                when {
                    abertas == 0 -> _toast.value = if (videoFalhou && pedidas.size == 1) "Não consegui abrir esse vídeo." else "Não consegui abrir essa imagem."
                    animadas.isEmpty() -> openMany(fotos, pedidas = uris.size)
                    abertas == 1 -> openVideo(animadas.single())
                    else -> abrirLista(fotos, animadas, pedidas = uris.size)
                }
                val falharam = pedidas.size - abertas
                if (abertas > 0 && falharam > 0) _toast.value = "Não consegui abrir $falharam ${if (animadas.isEmpty()) "das fotos" else "das escolhidas"}."
            } finally {
                _loading.value = false
            }
        }
    }

    // ---------- Editor ----------

    fun open(source: Bitmap) {
        _editor.value = EditorState(source = source)
        render()
    }

    fun setMode(mode: Mode) {
        val ed = _editor.value ?: return
        if (mode == Mode.MANUAL && ed.trace.isEmpty()) {
            renderJob?.cancel()
            _editor.value = ed.copy(mode = mode, message = null, preview = null, busy = false)
            return
        }
        if (mode == Mode.CUTOUT && ed.cutTried && ed.cutout == null) {
            _editor.value = ed.copy(mode = Mode.FULL, message = ed.message ?: MSG_NOTHING_TO_CUT)
            return
        }
        _editor.value = ed.copy(mode = mode, message = null, busy = true)
        render()
    }

    fun setBorder(border: Border) {
        val ed = _editor.value ?: return
        _editor.value = ed.copy(border = border, busy = true)
        render()
    }

    fun cancel() {
        renderJob?.cancel()
        _editor.value = null
    }

    /** Tem figurinha começada (editor, vídeo ou lista) que se perderia se outra imagem abrisse por cima. */
    val temTrabalhoAberto: Boolean
        get() = _editor.value != null || _video.value != null || _batch.value.isNotEmpty() || _batchAnimadas.value.isNotEmpty()

    /** A pessoa escolheu abrir outra coisa: fecha o que estava começado (editor, vídeo e lista). */
    fun descartarTrabalhoAberto() {
        if (_editingVideoIndex.value != null) closeBatchVideo() else fecharVideo()
        closeBatchEditor()
        discardBatch()
    }

    private fun render() {
        renderJob?.cancel()
        val atual = _editor.value
        if (atual != null && atual.needsTrace) {
            _editor.value = atual.copy(preview = null, busy = false)
            return
        }
        renderJob = viewModelScope.launch {
            val start = _editor.value ?: return@launch
            val ready = withContext(work) { prepared(start) }
            val preview = withContext(work) { renderSticker(contentOf(ready), ready.border, ready.sharpCorners) }
            // A frase não refaz a prévia, então pode ter mudado enquanto esta rodava: vale a de agora.
            val agora = _editor.value
            if (agora?.source === start.source) {
                _editor.value = ready.copy(preview = preview, busy = false, text = agora.text)
            }
        }
    }

    /** O que falta rodar antes de desenhar: o ajuste pedido ou o recorte automático. */
    private suspend fun prepared(ed: EditorState): EditorState =
        if (ed.adjusting && ed.mode == Mode.MANUAL) withAdjust(ed).copy(adjusting = false) else withCutout(ed)

    /** Roda o recorte (uma vez por foto) e cai para a imagem completa quando não dá. */
    private suspend fun withCutout(ed: EditorState): EditorState {
        if (ed.mode != Mode.CUTOUT) return ed
        if (ed.cutTried) {
            return if (ed.cutout != null) ed else ed.copy(mode = Mode.FULL, message = ed.message ?: MSG_NOTHING_TO_CUT)
        }
        return try {
            val cut = cutter.cut(ed.source)
            if (cut == null) ed.copy(cutTried = true, mode = Mode.FULL, message = MSG_NOTHING_TO_CUT)
            else ed.copy(cutTried = true, cutout = cut)
        } catch (_: ModelNotReadyException) {
            // Não marca como tentado: na próxima vez o modelo pode já estar pronto.
            ed.copy(mode = Mode.FULL, message = MSG_MODEL_NOT_READY)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Qualquer outro erro do ML Kit: segue com a imagem completa em vez de fechar o app.
            ed.copy(cutTried = true, mode = Mode.FULL, message = MSG_CUT_FAILED)
        }
    }

    /** Roda [block] marcando "salvando"; ignora um segundo toque e avisa se der erro. */
    private fun saving(block: suspend () -> Unit) {
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _toast.value = "Não consegui salvar. Tente de novo."
            } finally {
                _saving.value = false
            }
        }
    }

    private fun contentOf(ed: EditorState): Bitmap = when (ed.mode) {
        Mode.CUTOUT -> ed.cutout ?: ed.source
        Mode.FULL -> cropBitmap(ed.source, ed.crop)
        Mode.SHAPE -> applyMask(ed.source, shapeMask(ed.source.width, ed.source.height, ed.shape))
        Mode.MANUAL -> {
            val mask = if (ed.useAdjusted && ed.adjusted != null) ed.adjusted
            else lassoMask(ed.source.width, ed.source.height, ed.trace)
            // Sem traço (só acontece com item antigo da lista) sai a imagem inteira, nunca vazia.
            if (mask == null) ed.source else applyMask(ed.source, mask)
        }
    }

    // ---------- Recorte manual ----------

    fun setTrace(pontos: List<PontoN>) {
        val ed = _editor.value ?: return
        if (!traceIsBigEnough(pontos)) {
            _toast.value = MSG_TRACE_TOO_SMALL
            return
        }
        _editor.value = ed.copy(trace = pontos, adjusted = null, useAdjusted = false, adjusting = false, message = null, busy = true)
        render()
    }

    fun clearTrace() {
        val ed = _editor.value ?: return
        renderJob?.cancel()
        _editor.value = ed.copy(trace = emptyList(), adjusted = null, useAdjusted = false, adjusting = false, message = null, preview = null, busy = false)
    }

    /** "Ajustar ao contorno": o recorte automático só dentro do traço; se não der, o traço suavizado. */
    fun adjustTrace() {
        val ed = _editor.value ?: return
        if (ed.mode != Mode.MANUAL || ed.trace.isEmpty()) return
        _editor.value = ed.copy(adjusting = true, busy = true)
        render()
    }

    private suspend fun withAdjust(ed: EditorState): EditorState {
        val w = ed.source.width
        val h = ed.source.height
        val traco = lassoMask(w, h, ed.trace) ?: return ed
        val suave = lassoMask(w, h, smoothTrace(ed.trace)) ?: traco
        var base = ed
        var falha: String? = null
        if (!ed.cutTried) {
            try {
                base = ed.copy(cutTried = true, cutout = cutter.cut(ed.source))
            } catch (_: ModelNotReadyException) {
                falha = MSG_MODEL_NOT_READY
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                base = ed.copy(cutTried = true)
                falha = MSG_CUT_FAILED
            }
        }
        fun suavizado(msg: String) = base.copy(adjusted = suave, useAdjusted = true, message = msg)
        if (falha != null) return suavizado(falha)
        val cut = base.cutout ?: return suavizado(MSG_ADJUST_NOTHING)
        val alargado = lassoMask(w, h, ed.trace, growPx = ADJUST_GROW_FRACTION * minOf(w, h)) ?: traco
        val resultado = intersectMasks(cut, alargado)
        if (opaqueFraction(resultado) < ADJUST_MIN_KEEP * opaqueFraction(traco)) return suavizado(MSG_ADJUST_NOTHING)
        return base.copy(adjusted = resultado, useAdjusted = true, message = null)
    }

    /** Troca entre "Meu traço" e "Ajustado" sem recalcular nada. */
    fun chooseAdjusted(use: Boolean) {
        val ed = _editor.value ?: return
        if (ed.adjusted == null || ed.useAdjusted == use) return
        // O aviso fala do ajuste; no traço da pessoa ele não faz sentido.
        _editor.value = ed.copy(useAdjusted = use, message = if (use) ed.message else null, busy = true)
        render()
    }

    // ---------- Forma ----------

    fun setShape(spec: ShapeSpec) {
        val ed = _editor.value ?: return
        _editor.value = ed.copy(shape = spec.clamped(), busy = true)
        render()
    }

    // ---------- Corte ----------

    fun setCrop(spec: CropSpec) {
        val ed = _editor.value ?: return
        _editor.value = ed.copy(crop = spec, busy = true)
        render()
    }

    /** A figurinha que vai pro arquivo: a prévia mais a frase (na tela a frase é desenhada por cima). */
    private fun finalSticker(ed: EditorState): Bitmap {
        val sticker = renderSticker(contentOf(ed), ed.border, ed.sharpCorners)
        if (!ed.text.isBlank) drawStickerText(Canvas(sticker), sticker.width, ed.text, fonte(ed.text.font))
        return sticker
    }

    // ---------- Frase ----------

    /** Muda a frase; não refaz a prévia (a frase é desenhada por cima dela na tela). */
    fun setText(spec: TextSpec) {
        val ed = _editor.value ?: return
        _editor.value = ed.copy(text = spec.clamped())
    }

    fun save() {
        val ed = _editor.value ?: return
        if (ed.needsTrace) { _toast.value = MSG_TRACE_FIRST; return }
        saving {
            renderJob?.join()
            val current = _editor.value ?: ed
            val target = destino(animada = false)
            val before = store.packs().associate { it.id to it.stickers.size }
            val landed = withContext(work) {
                val ready = prepared(current)
                val sticker = finalSticker(ready)
                store.addSticker(target, encodeStickerWebp(sticker), encodeTrayPng(sticker))
            }
            afterSaving(listOf(landed), target, count = 1, before = before)
            _editor.value = null
        }
    }

    /** Pasta onde a figurinha vai cair; cria uma se nenhuma serve para o tipo. */
    private fun destino(animada: Boolean): String =
        (pastaPara(store.packs(), if (animada) _targetAnimadaId.value else _targetFolderId.value, animada)
            ?: store.createPack(if (animada) PASTA_ANIMADAS else PASTA_PARADAS)).id

    /** [touched] = pastas onde as figurinhas caíram, na ordem; [before] = quantas a primeira tinha antes. */
    private fun afterSaving(touched: List<Pack>, target: String, count: Int, before: Map<String, Int>) {
        val landed = touched.first()
        _packs.value = store.packs()
        _justAdded.value = landed.stickers.drop(before[landed.id] ?: 0).toSet()
        _openFolderId.value = landed.id
        setTarget(landed.id)
        _toast.value = when {
            landed.id != target -> "Pasta cheia — salvei em ${landed.name}"
            touched.size > 1 -> "$count figurinhas salvas — as últimas foram para ${touched.last().name}"
            count > 1 -> "$count figurinhas salvas"
            else -> "Figurinha salva"
        }
    }

    // ---------- Várias fotos ----------

    private val _batch = MutableStateFlow<List<BatchItem>>(emptyList())
    val batch: StateFlow<List<BatchItem>> = _batch.asStateFlow()

    private val _editingIndex = MutableStateFlow<Int?>(null)
    val editingIndex: StateFlow<Int?> = _editingIndex.asStateFlow()

    /** [pedidas] = quantas a pessoa escolheu (a tela só carrega as [MAX_BATCH] primeiras). */
    fun openMany(sources: List<Bitmap>, pedidas: Int = sources.size) {
        if (sources.isEmpty()) return
        if (sources.size == 1) { open(sources[0]); return }
        abrirLista(sources, emptyList(), pedidas)
    }

    /** Lista com fotos e animadas: cada uma abre no seu editor e, no fim, vai pra pasta do seu tipo. */
    private fun abrirLista(fotos: List<Bitmap>, animadas: List<VideoSource>, pedidas: Int) {
        if (pedidas > MAX_BATCH) _toast.value = "Só dá pra fazer $MAX_BATCH de uma vez — peguei as $MAX_BATCH primeiras."
        _batch.value = fotos.take(MAX_BATCH).map { EditorState(source = it) }
        _batch.value.forEach { renderBatchItem(it) }
        _batchAnimadas.value = animadas.take(MAX_BATCH - _batch.value.size).map { VideoState(it, Trecho.inicial(it.duracaoMs)) }
        _batchAnimadas.value.forEach { renderBatchVideo(it) }
    }

    /** Acha a foto pela identidade (não pela posição) e só grava se ninguém mexeu nela desde então. */
    private fun renderBatchItem(item: BatchItem) {
        viewModelScope.launch {
            val ready = withContext(work) { prepared(item) }
            val preview = withContext(work) { renderSticker(contentOf(ready), ready.border, ready.sharpCorners) }
            _batch.value = _batch.value.map {
                if (it.source === item.source && it.rev == item.rev) ready.copy(preview = preview, busy = false) else it
            }
        }
    }

    fun editBatchItem(index: Int) {
        val item = _batch.value.getOrNull(index) ?: return
        _editingIndex.value = index
        _editor.value = item
        if (item.preview == null) render()
    }

    fun doneBatchItem() {
        val index = _editingIndex.value ?: return
        val ed = _editor.value ?: return
        if (ed.needsTrace) { _toast.value = MSG_TRACE_FIRST; return }
        val current = _batch.value.getOrNull(index) ?: return closeBatchEditor()
        val updated = ed.copy(rev = current.rev + 1)
        _batch.value = _batch.value.mapIndexed { i, it -> if (i == index) updated else it }
        if (updated.busy) renderBatchItem(updated)
        closeBatchEditor()
    }

    fun applyToAll() {
        val ed = _editor.value ?: return
        if (ed.needsTrace) { _toast.value = MSG_TRACE_FIRST; return }
        doneBatchItem()
        if (ed.mode == Mode.MANUAL || ed.mode == Mode.SHAPE) {
            // Contorno e forma valem só para a foto em que foram feitos: nas outras, só a borda.
            _batch.value = _batch.value.map {
                if (it.source === ed.source) it else it.copy(border = ed.border, busy = true, rev = it.rev + 1)
            }
            _batch.value.filter { it.source !== ed.source }.forEach { renderBatchItem(it) }
            _toast.value = MSG_APPLIED_BORDER_ONLY
            return
        }
        _batch.value = _batch.value.map { it.copy(mode = ed.mode, border = ed.border, message = null, busy = true, rev = it.rev + 1) }
        _batch.value.forEach { renderBatchItem(it) }
        _toast.value = if (ed.mode == Mode.FULL && !ed.crop.isFull) MSG_APPLIED_NOT_CROP else "Opções aplicadas em todas as fotos"
    }

    fun closeBatchEditor() {
        renderJob?.cancel()
        _editingIndex.value = null
        _editor.value = null
    }

    fun removeBatchItem(index: Int) {
        _batch.value = _batch.value.filterIndexed { i, _ -> i != index }
    }

    fun discardBatch() {
        _batch.value = emptyList()
        closeBatchEditor()
        fecharAnimadasDaLista()
    }

    // ---------- Vídeos e GIFs na lista ----------

    private val _batchAnimadas = MutableStateFlow<List<VideoState>>(emptyList())
    val batchAnimadas: StateFlow<List<VideoState>> = _batchAnimadas.asStateFlow()

    private val _editingVideoIndex = MutableStateFlow<Int?>(null)
    val editingVideoIndex: StateFlow<Int?> = _editingVideoIndex.asStateFlow()

    private fun renderBatchVideo(item: VideoState) {
        viewModelScope.launch {
            val previa = withContext(work) {
                runCatching { item.quadroEm(item.trecho.inicio)?.let { montarQuadro(it, item.border) } }.getOrNull()
            } ?: return@launch
            _batchAnimadas.value = _batchAnimadas.value.map {
                if (it.source === item.source && it.trecho == item.trecho && it.enquadre == item.enquadre && it.border == item.border) it.copy(preview = previa) else it
            }
        }
    }

    fun editBatchVideo(index: Int) {
        val item = _batchAnimadas.value.getOrNull(index) ?: return
        _editingVideoIndex.value = index
        _video.value = item
        if (item.preview == null) renderVideo()
    }

    /** "Pronto": guarda o que mudou e volta pra lista, sem fechar o vídeo (ele ainda vai ser salvo). */
    fun doneBatchVideo() {
        val index = _editingVideoIndex.value ?: return
        val v = _video.value ?: return
        videoJob?.cancel()
        val antes = _batchAnimadas.value.getOrNull(index)
        if (antes?.source === v.source) {
            _batchAnimadas.value = _batchAnimadas.value.mapIndexed { i, it -> if (i == index) v else it }
            if (v.preview == null || v.trecho != antes.trecho || v.enquadre != antes.enquadre || v.border != antes.border) renderBatchVideo(v)
        }
        closeBatchVideo()
    }

    fun closeBatchVideo() {
        videoJob?.cancel()
        _editingVideoIndex.value = null
        _video.value = null
    }

    fun removeBatchVideo(index: Int) {
        val saiu = _batchAnimadas.value.getOrNull(index) ?: return
        _batchAnimadas.value = _batchAnimadas.value.filterIndexed { i, _ -> i != index }
        Thread { saiu.source.close() }.start()
    }

    private fun fecharAnimadasDaLista() {
        closeBatchVideo()
        val todas = _batchAnimadas.value
        _batchAnimadas.value = emptyList()
        if (todas.isNotEmpty()) Thread { todas.forEach { it.source.close() } }.start()
    }

    fun saveBatch() {
        val items = _batch.value
        val animadas = _batchAnimadas.value
        if (items.isEmpty() && animadas.isEmpty()) return
        _videoProgress.value = 0f
        saving {
            val before = store.packs().associate { it.id to it.stickers.size }
            val touched = mutableListOf<Pack>()
            var primeiroAlvo: String? = null
            var somFalhou = 0
            if (items.isNotEmpty()) {
                val target = destino(animada = false).also { primeiroAlvo = it }
                touched += withContext(work) {
                    val encoded = items.map { item ->
                        val ready = prepared(item)
                        val sticker = finalSticker(ready)
                        encodeStickerWebp(sticker) to encodeTrayPng(sticker)
                    }
                    store.addStickers(target, encoded)
                }
                // As fotos já estão salvas: se uma animada der erro, elas não se perdem.
                _batch.value = emptyList()
            }
            if (animadas.isNotEmpty()) {
                val prontas = withContext(work) {
                    animadas.mapIndexed { i, v ->
                        criarAnimada(v, fonte(v.text.font)) { p -> _videoProgress.value = maxOf(_videoProgress.value, (i + p) / animadas.size) }
                    }
                }
                somFalhou = prontas.count { it.somFalhou }
                val target = destino(animada = true).also { if (primeiroAlvo == null) primeiroAlvo = it }
                touched += withContext(work) {
                    store.addStickers(target, prontas.map { it.webp to encodeTrayPng(it.primeiroQuadro) }, animated = true, sons = prontas.map { it.som })
                }
                fecharAnimadasDaLista()
            }
            afterSaving(touched, primeiroAlvo!!, items.size + animadas.size, before)
            // Com os dois tipos, o aviso diz onde foi parar cada um (a não ser que alguma pasta tenha enchido).
            val pastaAnimadas = touched.lastOrNull { it.animated }
            if (items.isNotEmpty() && pastaAnimadas != null && touched.size == 2) {
                _toast.value = "${items.size + animadas.size} figurinhas salvas — as animadas foram para ${pastaAnimadas.name}"
            }
            if (somFalhou > 0) _toast.value = "${_toast.value}. ${if (somFalhou == 1) "Uma saiu" else "$somFalhou saíram"} sem som: não consegui ler o áudio."
        }
    }

    // ---------- Vídeo e GIF ----------

    private val _video = MutableStateFlow<VideoState?>(null)
    val video: StateFlow<VideoState?> = _video.asStateFlow()

    /** Quanto falta da figurinha animada, de 0 a 1. */
    private val _videoProgress = MutableStateFlow(0f)
    val videoProgress: StateFlow<Float> = _videoProgress.asStateFlow()

    private var videoJob: Job? = null

    fun openVideo(source: VideoSource) {
        fecharVideo()
        _video.value = VideoState(source, Trecho.inicial(source.duracaoMs))
        renderVideo()
    }

    fun setTrecho(trecho: Trecho) = mudarVideo { it.copy(trecho = trecho) }
    fun setEnquadre(enquadre: Enquadre) = mudarVideo { it.copy(enquadre = enquadre) }
    fun setVideoBorder(border: Border) = mudarVideo { it.copy(border = border) }

    /** Liga ou desliga o som do trecho. Não muda a imagem: não refaz a prévia. */
    fun setComSom(on: Boolean) {
        _video.value = _video.value?.copy(comSom = on)
    }

    /** Como na foto, a frase é desenhada por cima e não refaz a prévia. */
    fun setVideoText(spec: TextSpec) {
        _video.value = _video.value?.copy(text = spec.clamped())
    }

    private fun mudarVideo(change: (VideoState) -> VideoState) {
        _video.value = change(_video.value ?: return)
        renderVideo()
    }

    private fun renderVideo() {
        videoJob?.cancel()
        videoJob = viewModelScope.launch {
            val v = _video.value ?: return@launch
            val previa = withContext(work) {
                runCatching { v.quadroEm(v.trecho.inicio)?.let { montarQuadro(it, v.border) } }.getOrNull()
            } ?: return@launch
            _video.value = _video.value?.takeIf { it.source === v.source }?.copy(preview = previa) ?: _video.value
        }
    }

    /** Durante o salvamento não fecha: a conversão ainda está lendo o vídeo. Vindo da lista, só volta pra ela. */
    fun cancelVideo() {
        if (_editingVideoIndex.value != null) closeBatchVideo()
        else if (!_saving.value) fecharVideo()
    }

    private fun fecharVideo() {
        videoJob?.cancel()
        val aberto = _video.value ?: return
        _video.value = null
        // Fora da tela: pode esperar um quadro que ainda está sendo lido.
        Thread { aberto.source.close() }.start()
    }

    override fun onCleared() {
        if (_editingVideoIndex.value == null) fecharVideo()
        fecharAnimadasDaLista()
    }

    fun saveVideo() {
        val v = _video.value ?: return
        _videoProgress.value = 0f
        saving {
            videoJob?.cancel()
            val pronta = withContext(work) { criarAnimada(v, fonte(v.text.font)) { _videoProgress.value = maxOf(_videoProgress.value, it) } }
            val target = destino(animada = true)
            val before = store.packs().associate { it.id to it.stickers.size }
            val landed = withContext(work) {
                store.addStickers(target, listOf(pronta.webp to encodeTrayPng(pronta.primeiroQuadro)), animated = true, sons = listOf(pronta.som)).first()
            }
            afterSaving(listOf(landed), target, count = 1, before = before)
            if (pronta.somFalhou) _toast.value = "${_toast.value}, mas sem som: não consegui ler o áudio desse vídeo."
            fecharVideo()
        }
    }

    // ---------- Pastas ----------

    fun openFolder(id: String?) {
        _openFolderId.value = id
        _justAdded.value = emptySet()
        if (id != null) setTarget(id)
    }

    /**
     * Escolhe a pasta de destino do tipo [animada]. Sem tipo, vale o da pasta: vazia (que serve pros dois)
     * vira o destino de fotos e de animadas.
     */
    fun setTarget(id: String, animada: Boolean? = null) {
        val pack = store.packs().firstOrNull { it.id == id } ?: return
        if (animada != false && pack.accepts(true)) {
            _targetAnimadaId.value = id
            rememberTargetAnimada(id)
        }
        if (animada != true && pack.accepts(false)) {
            _targetFolderId.value = id
            rememberTarget(id)
        }
    }

    fun createFolder(name: String, color: Int? = null, group: String? = null): String {
        val pack = store.createPack(name, color)
        if (group != null) store.setGroup(pack.id, group)
        _packs.value = store.packs()
        _toast.value = "Pasta ${pack.name} criada"
        return pack.id
    }

    fun renameFolder(id: String, name: String) {
        store.renamePack(id, name)
        _packs.value = store.packs()
    }

    /** Nome e cor juntos (diálogo "Editar pasta"); só mexe no nome se ele mudou, pra não pedir reenvio à toa. */
    fun editFolder(id: String, name: String, color: Int) {
        val atual = _packs.value.firstOrNull { it.id == id } ?: return
        if (name.trim().ifEmpty { "Nova pasta" } != atual.name) store.renamePack(id, name)
        if (color != atual.color) store.setPackColor(id, color)
        _packs.value = store.packs()
    }

    fun deleteFolder(id: String) {
        val name = _packs.value.firstOrNull { it.id == id }?.name ?: return
        store.deletePack(id)
        _packs.value = store.packs()
        if (_targetFolderId.value == id) _targetFolderId.value = _packs.value.first().id.also(rememberTarget)
        if (_targetAnimadaId.value == id) _targetAnimadaId.value = null
        if (_openFolderId.value == id) _openFolderId.value = null
        if (_openGroup.value != null && _packs.value.none { it.group == _openGroup.value }) _openGroup.value = null
        _toast.value = "Pasta $name apagada"
    }

    // ---------- Ordem e grupos ----------

    fun setOrdem(ordem: Ordem) {
        _ordem.value = ordem
        rememberOrdem(ordem)
    }

    /** "Do meu jeito": guarda a ordem arrastada (ids das pastas, grupos já abertos em pastas). */
    fun reorder(ids: List<String>, coresAtuais: Map<String, Int> = emptyMap()) {
        store.reorder(ids, coresAtuais)
        _packs.value = store.packs()
        setOrdem(Ordem.MEU_JEITO)
    }

    fun openGroup(nome: String?) {
        _openGroup.value = nome
        _justAdded.value = emptySet()
    }

    fun setGroup(packId: String, group: String?) {
        val antes = _packs.value.firstOrNull { it.id == packId } ?: return
        val pack = store.setGroup(packId, group)
        _packs.value = store.packs()
        _toast.value = if (pack.group == null) "${pack.name} saiu do grupo ${antes.group}" else "${pack.name} está no grupo ${pack.group}"
        // Tirou a última pasta do grupo aberto: não há mais o que mostrar nele.
        if (_openGroup.value != null && _packs.value.none { it.group == _openGroup.value }) _openGroup.value = null
    }

    fun renameGroup(old: String, new: String) {
        store.renameGroup(old, new)
        _packs.value = store.packs()
        val nome = new.trim()
        if (_openGroup.value == old) _openGroup.value = nome.ifEmpty { null }
        _toast.value = if (nome.isEmpty()) "Grupo desfeito — as pastas continuam" else "Grupo agora é $nome"
    }

    fun moveSticker(packId: String, fileName: String, toId: String) {
        try {
            val (_, destino) = store.moveSticker(packId, fileName, toId)
            _packs.value = store.packs()
            _justAdded.value = emptySet()
            _toast.value = "Movida para ${destino.name}"
        } catch (e: IllegalArgumentException) {
            _toast.value = e.message ?: "Não deu pra mover essa figurinha."
        }
    }

    fun deleteSticker(packId: String, fileName: String) {
        store.deleteSticker(packId, fileName)
        _packs.value = store.packs()
        _justAdded.value = emptySet()
        _toast.value = "Figurinha apagada"
    }

    fun markSent(packId: String) {
        val wasSent = _packs.value.firstOrNull { it.id == packId }?.sentVersion != null
        val pack = store.markSent(packId)
        _packs.value = store.packs()
        _toast.value = if (wasSent) "${pack.name} atualizada no WhatsApp" else "${pack.name} foi pro WhatsApp"
    }

    fun showToast(message: String) {
        _toast.value = message
    }

    fun consumeToast() {
        _toast.value = null
    }
}
