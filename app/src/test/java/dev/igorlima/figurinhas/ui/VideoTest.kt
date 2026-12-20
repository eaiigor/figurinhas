package dev.igorlima.figurinhas.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.packs.pastaPara
import dev.igorlima.figurinhas.sticker.Border
import dev.igorlima.figurinhas.sticker.TextSpec
import dev.igorlima.figurinhas.sticker.duracoes
import dev.igorlima.figurinhas.sticker.firstFrameOf
import dev.igorlima.figurinhas.video.Trecho
import dev.igorlima.figurinhas.video.VideoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Vídeo de mentira: vermelho no primeiro segundo, azul depois. */
class FakeVideo(override val duracaoMs: Long = 8_000, private val falha: (Long) -> Boolean = { false }, private val audio: dev.igorlima.figurinhas.video.Som? = null) : VideoSource {
    override val temSom get() = audio != null
    val pedidosDeSom = mutableListOf<Pair<Long, Long>>()
    override fun som(inicioMs: Long, fimMs: Long) = audio.also { pedidosDeSom += inicioMs to fimMs }
    override val uri: Uri? = null
    override val largura = 640
    override val altura = 360
    val pedidos = mutableListOf<Long>()
    override fun quadro(ms: Long, w: Int, h: Int): Bitmap? {
        pedidos += ms
        if (falha(ms)) return null
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(if (ms < 1_000) Color.RED else Color.BLUE) }
    }
    var fechado = false
    override fun close() { fechado = true }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VideoTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: PackStore

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm() = StickerViewModel(store, FakeCutter { circle() }, dispatcher)
    private fun comFoto() = store.addSticker("minhas", byteArrayOf(1), byteArrayOf(1))

    @Test fun abre_com_previa() = runTest(dispatcher) {
        val vm = vm()
        vm.openUris(listOf(Uri.parse("content://v/1")), loadVideo = { FakeVideo() }) { photo() }
        advanceUntilIdle()
        assertNotNull(vm.video.value!!.preview)
        assertNull(vm.editor.value)
        assertFalse(vm.loading.value)
    }

    @Test fun foto_continua_abrindo_no_editor() = runTest(dispatcher) {
        val vm = vm()
        vm.openUris(listOf(Uri.parse("content://f/1"))) { photo() }
        advanceUntilIdle()
        assertNotNull(vm.editor.value)
        assertNull(vm.video.value)
    }

    @Test fun video_que_nao_abre_avisa() = runTest(dispatcher) {
        val vm = vm()
        vm.openUris(listOf(Uri.parse("content://v/1")), loadVideo = { throw IllegalArgumentException() }) { photo() }
        advanceUntilIdle()
        assertEquals("Não consegui abrir esse vídeo.", vm.toast.value)
        assertFalse(vm.loading.value)
    }

    @Test fun salva_so_o_trecho_escolhido() = runTest(dispatcher) {
        val vm = vm()
        val fonte = FakeVideo()
        vm.openVideo(fonte)
        vm.setTrecho(Trecho(2_000, 4_000, 8_000))
        advanceUntilIdle()
        fonte.pedidos.clear()
        vm.saveVideo()
        advanceUntilIdle()
        assertNull(vm.video.value)
        assertEquals("Figurinha salva", vm.toast.value)
        assertTrue(fonte.pedidos.all { it in 2_000 until 4_000 })
        val pasta = vm.packs.value.single()
        assertTrue(pasta.animated)
        val webp = store.file(pasta.id, pasta.stickers.single()).readBytes()
        assertEquals(30, duracoes(webp).size)
        val q = firstFrameOf(webp)!!.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        assertTrue("o trecho começa no azul", Color.blue(q.getPixel(256, 256)) > 200)
    }

    @Test fun video_com_som_salva_o_som_do_trecho() = runTest(dispatcher) {
        val vm = vm()
        val fonte = FakeVideo(audio = dev.igorlima.figurinhas.video.Som(byteArrayOf(4, 2), "opus"))
        vm.openVideo(fonte)
        assertTrue(vm.video.value!!.comSom)
        vm.setTrecho(Trecho(2_000, 4_000, 8_000))
        vm.saveVideo()
        advanceUntilIdle()
        assertEquals(listOf(2_000L to 4_000L), fonte.pedidosDeSom)
        val pasta = vm.packs.value.single()
        val nome = pasta.sounds.getValue(pasta.stickers.single())
        assertEquals(listOf<Byte>(4, 2), store.file(pasta.id, nome).readBytes().toList())
    }

    @Test fun som_desligado_nao_vai() = runTest(dispatcher) {
        val vm = vm()
        val fonte = FakeVideo(audio = dev.igorlima.figurinhas.video.Som(byteArrayOf(4, 2), "opus"))
        vm.openVideo(fonte)
        vm.setComSom(false)
        vm.saveVideo()
        advanceUntilIdle()
        assertTrue(fonte.pedidosDeSom.isEmpty())
        assertTrue(vm.packs.value.single().sounds.isEmpty())
        assertEquals("Figurinha salva", vm.toast.value)
    }

    @Test fun som_que_falha_salva_sem_som_e_avisa() = runTest(dispatcher) {
        val vm = vm()
        val fonte = object : VideoSource by FakeVideo() {
            override val temSom = true
            override fun som(inicioMs: Long, fimMs: Long): dev.igorlima.figurinhas.video.Som? = throw IllegalStateException()
        }
        vm.openVideo(fonte)
        vm.saveVideo()
        advanceUntilIdle()
        val pasta = vm.packs.value.single()
        assertEquals(1, pasta.stickers.size)
        assertTrue(pasta.sounds.isEmpty())
        assertEquals("Figurinha salva, mas sem som: não consegui ler o áudio desse vídeo.", vm.toast.value)
    }

    @Test fun lista_guarda_som_por_video() = runTest(dispatcher) {
        val vm = vm()
        val som = dev.igorlima.figurinhas.video.Som(byteArrayOf(1), "opus")
        vm.openUris(listOf(Uri.parse("content://v/1"), Uri.parse("content://v/2")), loadVideo = { u -> FakeVideo(audio = som) }) { photo() }
        advanceUntilIdle()
        vm.editBatchVideo(1)
        vm.setComSom(false)
        vm.doneBatchVideo()
        vm.saveBatch()
        advanceUntilIdle()
        val pasta = vm.packs.value.single()
        assertEquals(2, pasta.stickers.size)
        assertEquals(setOf(pasta.stickers[0]), pasta.sounds.keys)
    }

    @Test fun sabe_quando_tem_figurinha_comecada_e_descarta_tudo() = runTest(dispatcher) {
        val vm = vm()
        assertFalse(vm.temTrabalhoAberto)
        val fonte = FakeVideo()
        vm.openVideo(fonte)
        assertTrue(vm.temTrabalhoAberto)
        vm.descartarTrabalhoAberto()
        advanceUntilIdle()
        assertFalse(vm.temTrabalhoAberto)
        assertNull(vm.video.value)
        Thread.sleep(50)
        assertTrue(fonte.fechado)

        vm.openUris(listOf(Uri.parse("content://f/1"), Uri.parse("content://v/2")), loadVideo = { u -> if (u.path == "/2") FakeVideo() else null }) { photo() }
        advanceUntilIdle()
        vm.editBatchItem(0)
        assertTrue(vm.temTrabalhoAberto)
        vm.descartarTrabalhoAberto()
        assertFalse(vm.temTrabalhoAberto)
        assertNull(vm.editor.value)
        assertTrue(vm.batch.value.isEmpty() && vm.batchAnimadas.value.isEmpty())
    }

    @Test fun nao_mistura_com_fotos() = runTest(dispatcher) {
        comFoto()
        val vm = vm()
        vm.openVideo(FakeVideo())
        vm.saveVideo()
        advanceUntilIdle()
        val (fotos, animadas) = vm.packs.value
        assertFalse(fotos.animated)
        assertEquals(1, fotos.stickers.size)
        assertEquals(PASTA_ANIMADAS, animadas.name)
        assertTrue(animadas.animated)
        // E uma foto, com a pasta de animadas aberta, volta para a de fotos.
        vm.open(photo()); advanceUntilIdle(); vm.save(); advanceUntilIdle()
        assertEquals(listOf(2, 1), vm.packs.value.map { it.stickers.size })
    }

    @Test fun borda_e_frase_entram_em_todos_os_quadros() = runTest(dispatcher) {
        val vm = vm()
        vm.openVideo(FakeVideo())
        vm.setVideoBorder(Border(enabled = true, widthPx = 20))
        vm.setVideoText(TextSpec(text = "OI"))
        advanceUntilIdle()
        assertEquals(Color.WHITE, vm.video.value!!.preview!!.getPixel(26, 256))
        assertEquals("OI", vm.video.value!!.text.text)
        vm.saveVideo()
        advanceUntilIdle()
        assertEquals("Figurinha salva", vm.toast.value)
    }

    @Test fun quadro_que_falha_repete_o_anterior() = runTest(dispatcher) {
        val vm = vm()
        vm.openVideo(FakeVideo(falha = { it > 500 }))
        vm.saveVideo()
        advanceUntilIdle()
        assertEquals(1, vm.packs.value.single().stickers.size)
    }

    @Test fun video_ilegivel_avisa_e_nao_perde_a_edicao() = runTest(dispatcher) {
        val vm = vm()
        vm.openVideo(FakeVideo(falha = { true }))
        vm.saveVideo()
        advanceUntilIdle()
        assertEquals("Não consegui salvar. Tente de novo.", vm.toast.value)
        assertNotNull(vm.video.value)
        assertFalse(vm.saving.value)
    }

    @Test fun progresso_nunca_volta() = runTest(dispatcher) {
        val vm = vm()
        val vistos = mutableListOf<Float>()
        val escuta = launch(kotlinx.coroutines.Dispatchers.Unconfined) { vm.videoProgress.collect { vistos += it } }
        vm.openVideo(FakeVideo())
        vm.saveVideo()
        advanceUntilIdle()
        escuta.cancel()
        assertTrue(vistos.size > 5)
        assertEquals(vistos.sorted(), vistos)
        assertEquals(1f, vistos.last(), 0.01f)
    }

    private val uriVideo = Uri.parse("content://v/1")
    private val uriFoto = Uri.parse("content://f/1")
    private fun abrir(vm: StickerViewModel, vararg uris: Uri, videos: Map<Uri, FakeVideo>) =
        vm.openUris(uris.toList(), loadVideo = { videos[it] }) { photo() }

    @Test fun gif_junto_com_foto_continua_animado() = runTest(dispatcher) {
        val vm = vm()
        val gif = FakeVideo(1_000)
        abrir(vm, uriFoto, uriVideo, Uri.parse("content://f/2"), videos = mapOf(uriVideo to gif))
        advanceUntilIdle()
        assertEquals(2, vm.batch.value.size)
        assertEquals(1, vm.batchAnimadas.value.size)
        assertNotNull(vm.batchAnimadas.value.single().preview)
        assertNull(vm.video.value)
    }

    @Test fun varios_videos_abrem_em_lista() = runTest(dispatcher) {
        val vm = vm()
        val u2 = Uri.parse("content://v/2")
        abrir(vm, uriVideo, u2, videos = mapOf(uriVideo to FakeVideo(), u2 to FakeVideo()))
        advanceUntilIdle()
        assertEquals(2, vm.batchAnimadas.value.size)
        assertTrue(vm.batch.value.isEmpty())
        assertEquals(Trecho(0, 3_000, 8_000), vm.batchAnimadas.value[0].trecho)
    }

    @Test fun editar_video_da_lista_guarda_e_nao_fecha() = runTest(dispatcher) {
        val vm = vm()
        val v1 = FakeVideo(); val u2 = Uri.parse("content://v/2")
        abrir(vm, uriVideo, u2, videos = mapOf(uriVideo to v1, u2 to FakeVideo()))
        advanceUntilIdle()
        vm.editBatchVideo(0)
        assertNotNull(vm.video.value)
        vm.setTrecho(Trecho(2_000, 4_000, 8_000))
        vm.setVideoText(TextSpec(text = "OI"))
        vm.doneBatchVideo()
        advanceUntilIdle()
        assertNull(vm.video.value)
        assertEquals(Trecho(2_000, 4_000, 8_000), vm.batchAnimadas.value[0].trecho)
        assertEquals("OI", vm.batchAnimadas.value[0].text.text)
        assertFalse(v1.fechado)
        // Voltar sem "Pronto" descarta a mudança e também não fecha.
        vm.editBatchVideo(0)
        vm.setTrecho(Trecho(0, 1_000, 8_000))
        vm.cancelVideo()
        assertEquals(Trecho(2_000, 4_000, 8_000), vm.batchAnimadas.value[0].trecho)
        assertFalse(v1.fechado)
    }

    @Test fun lista_mista_salva_cada_tipo_na_sua_pasta() = runTest(dispatcher) {
        val vm = vm()
        abrir(vm, uriFoto, uriVideo, Uri.parse("content://f/2"), videos = mapOf(uriVideo to FakeVideo()))
        advanceUntilIdle()
        vm.saveBatch()
        advanceUntilIdle()
        assertEquals("3 figurinhas salvas — as animadas foram para $PASTA_ANIMADAS", vm.toast.value)
        val (fotos, animadas) = vm.packs.value
        assertEquals(2, fotos.stickers.size); assertFalse(fotos.animated)
        assertEquals(1, animadas.stickers.size); assertTrue(animadas.animated)
        assertTrue(vm.batch.value.isEmpty() && vm.batchAnimadas.value.isEmpty())
    }

    @Test fun escolher_pasta_de_animadas_nao_muda_a_de_fotos() = runTest(dispatcher) {
        comFoto()
        val anim = store.createPack("Vídeos")
        store.addSticker(anim.id, byteArrayOf(1), null, animated = true)
        val vm = vm()
        vm.setTarget(anim.id, animada = true)
        assertEquals("minhas", vm.targetFolderId.value)
        assertEquals(anim.id, vm.targetAnimadaId.value)
        vm.setTarget("minhas")
        assertEquals(anim.id, vm.targetAnimadaId.value)
        // Pasta vazia serve pros dois.
        val vazia = vm.createFolder("Nova")
        vm.setTarget(vazia)
        assertEquals(vazia, vm.targetFolderId.value)
        assertEquals(vazia, vm.targetAnimadaId.value)
    }

    @Test fun escolha_da_pasta() {
        comFoto()
        assertNull(pastaPara(store.packs(), "minhas", animada = true))
        val vazia = store.createPack("Vídeos")
        assertEquals(vazia.id, pastaPara(store.packs(), "minhas", animada = true)!!.id)
        store.addSticker(vazia.id, byteArrayOf(1), null, animated = true)
        assertEquals("minhas", pastaPara(store.packs(), vazia.id, animada = false)!!.id)
    }

    @Test(expected = IllegalArgumentException::class)
    fun pasta_de_fotos_recusa_animada() {
        comFoto()
        store.addSticker("minhas", byteArrayOf(1), null, animated = true)
    }

    @Test fun pasta_de_animadas_cheia_vai_para_a_2() {
        val p = store.createPack("Vídeos")
        var caiu = p
        repeat(31) { caiu = store.addSticker(p.id, byteArrayOf(1), null, animated = true) }
        assertEquals("Vídeos 2", caiu.name)
        assertTrue(caiu.animated)
    }
}
