package dev.igorlima.figurinhas.ui

import dev.igorlima.figurinhas.packs.Ordem
import dev.igorlima.figurinhas.packs.PackStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PastasTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private lateinit var store: PackStore

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = PackStore(tmp.root, trayFrom = { byteArrayOf(1) })
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(ordem: Ordem = Ordem.MEU_JEITO, lembrar: (Ordem) -> Unit = {}) =
        StickerViewModel(store, FakeCutter { circle() }, dispatcher, initialOrdem = ordem, rememberOrdem = lembrar)

    @Test fun ordem_e_lembrada() {
        var guardada: Ordem? = null
        val vm = vm(Ordem.NOME) { guardada = it }
        assertEquals(Ordem.NOME, vm.ordem.value)
        vm.setOrdem(Ordem.RECENTES)
        assertEquals(Ordem.RECENTES, guardada)
    }

    @Test fun reordenar_volta_pro_meu_jeito() {
        val vm = vm(Ordem.NOME)
        val a = vm.createFolder("A")
        vm.reorder(listOf(a, "minhas"))
        assertEquals(listOf(a, "minhas"), vm.packs.value.map { it.id })
        assertEquals(Ordem.MEU_JEITO, vm.ordem.value)
    }

    @Test fun mover_avisa_e_atualiza() {
        store.addSticker("minhas", byteArrayOf(1), byteArrayOf(2))
        val vm = vm()
        val destino = vm.createFolder("Memes")
        vm.moveSticker("minhas", vm.packs.value.first().stickers.first(), destino)
        assertEquals("Movida para Memes", vm.toast.value)
        assertEquals(listOf(0, 1), vm.packs.value.map { it.stickers.size })
    }

    @Test fun mover_pra_pasta_cheia_avisa_sem_quebrar() {
        store.addSticker("minhas", byteArrayOf(1), null)
        val cheia = store.createPack("Cheia")
        repeat(30) { store.addSticker(cheia.id, byteArrayOf(1), null) }
        val vm = vm()
        vm.moveSticker("minhas", vm.packs.value.first().stickers.first(), cheia.id)
        assertEquals("A pasta Cheia está cheia.", vm.toast.value)
        assertEquals(1, vm.packs.value.first().stickers.size)
    }

    @Test fun grupo_pela_tela() {
        val vm = vm()
        val a = vm.createFolder("Gatos", group = "Bichos")
        val b = vm.createFolder("Cães", group = "Bichos")
        vm.openGroup("Bichos")
        vm.renameGroup("Bichos", "Animais")
        assertEquals("Animais", vm.openGroup.value)
        vm.setGroup(a, null)
        assertEquals("Gatos saiu do grupo Animais", vm.toast.value)
        vm.setGroup(b, null)
        assertNull(vm.openGroup.value)
    }
}
