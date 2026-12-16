package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.igorlima.figurinhas.packs.Pack
import dev.igorlima.figurinhas.packs.PackStore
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
    /** Fonte de verdade de cada [FontKind] (vem do app; nos testes, a padrão). */
    private val fonte: (FontKind) -> Typeface = { Typeface.DEFAULT_BOLD },
) : ViewModel() {

    private val _packs = MutableStateFlow(store.packs())
    val packs: StateFlow<List<Pack>> = _packs.asStateFlow()

    private val _openFolderId = MutableStateFlow<String?>(null)
    val openFolderId: StateFlow<String?> = _openFolderId.asStateFlow()

    private val _targetFolderId = MutableStateFlow(
        initialTarget?.takeIf { id -> _packs.value.any { it.id == id } } ?: _packs.value.first().id
    )
    val targetFolderId: StateFlow<String> = _targetFolderId.asStateFlow()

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
    fun openUris(uris: List<Uri>, load: suspend (Uri) -> Bitmap?) {
        if (uris.isEmpty()) return
        _loading.value = true
        viewModelScope.launch {
            try {
                val pedidas = uris.take(MAX_BATCH)
                val bitmaps = withContext(work) {
                    pedidas.mapNotNull { uri ->
                        try { load(uri) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                    }
                }
                if (bitmaps.isEmpty()) {
                    _toast.value = "Não consegui abrir essa imagem."
                } else {
                    openMany(bitmaps, pedidas = uris.size)
                    val falharam = pedidas.size - bitmaps.size
                    if (falharam > 0) _toast.value = "Não consegui abrir $falharam das fotos."
                }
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
            val target = _targetFolderId.value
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
        if (pedidas > MAX_BATCH) _toast.value = "Só dá pra fazer $MAX_BATCH de uma vez — peguei as $MAX_BATCH primeiras."
        _batch.value = sources.take(MAX_BATCH).map { EditorState(source = it) }
        _batch.value.forEach { renderBatchItem(it) }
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
    }

    fun saveBatch() {
        val items = _batch.value
        if (items.isEmpty()) return
        saving {
            val target = _targetFolderId.value
            val before = store.packs().associate { it.id to it.stickers.size }
            val touched = withContext(work) {
                val encoded = items.map { item ->
                    val ready = prepared(item)
                    val sticker = finalSticker(ready)
                    encodeStickerWebp(sticker) to encodeTrayPng(sticker)
                }
                store.addStickers(target, encoded)
            }
            afterSaving(touched, target, items.size, before)
            _batch.value = emptyList()
        }
    }

    // ---------- Pastas ----------

    fun openFolder(id: String?) {
        _openFolderId.value = id
        _justAdded.value = emptySet()
        if (id != null) setTarget(id)
    }

    fun setTarget(id: String) {
        _targetFolderId.value = id
        rememberTarget(id)
    }

    fun createFolder(name: String, color: Int? = null): String {
        val pack = store.createPack(name, color)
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
        if (_targetFolderId.value == id) setTarget(_packs.value.first().id)
        if (_openFolderId.value == id) _openFolderId.value = null
        _toast.value = "Pasta $name apagada"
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
