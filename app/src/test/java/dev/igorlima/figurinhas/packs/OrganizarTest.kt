package dev.igorlima.figurinhas.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OrganizarTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun p(id: String, nome: String, grupo: String? = null, n: Int = 1) = Pack(id, nome, List(n) { "s$it.webp" }, group = grupo)
    private fun nomes(e: List<Entrada>) = e.map { it.nome }

    // Criadas nesta ordem (o id guarda o momento): Família, Gatinhos, Memes, Gatinhos 2, Ágape.
    private val packs = listOf(
        p("minhas", "Família"), p("p100", "Gatinhos", "Gatinhos"), p("p200", "memes"),
        p("p300", "Gatinhos 2", "Gatinhos"), p("p400", "Ágape"),
    )

    @Test fun grupo_aparece_uma_vez_com_as_pastas_dentro() {
        val e = entradas(packs, Ordem.MEU_JEITO)
        assertEquals(listOf("Família", "Gatinhos", "memes", "Ágape"), nomes(e))
        val g = e[1] as Entrada.Grupo
        assertEquals(listOf("Gatinhos", "Gatinhos 2"), g.packs.map { it.name })
    }

    @Test fun grupo_com_uma_pasta_so_vira_pasta_solta() {
        val e = entradas(listOf(p("p1", "Sozinha", "Grupo"), p("p2", "Outra")), Ordem.MEU_JEITO)
        assertTrue(e[0] is Entrada.Solta)
    }

    @Test fun ordens() {
        assertEquals(listOf("Ágape", "Gatinhos", "memes", "Família"), nomes(entradas(packs, Ordem.RECENTES)))
        assertEquals(listOf("Família", "Gatinhos", "memes", "Ágape"), nomes(entradas(packs, Ordem.ANTIGAS)))
        // Sem ligar pra acento nem maiúscula.
        assertEquals(listOf("Ágape", "Família", "Gatinhos", "memes"), nomes(entradas(packs, Ordem.NOME)))
    }

    @Test fun busca_sem_acento_e_por_pasta_de_dentro_do_grupo() {
        assertEquals(listOf("Ágape"), nomes(entradas(packs, Ordem.MEU_JEITO, "aga")))
        assertEquals(listOf("Gatinhos"), nomes(entradas(packs, Ordem.MEU_JEITO, "  2 ")))
        assertEquals(listOf("Família", "Gatinhos", "memes", "Ágape"), nomes(entradas(packs, Ordem.MEU_JEITO, "")))
        assertTrue(entradas(packs, Ordem.MEU_JEITO, "zzz").isEmpty())
    }

    @Test fun ordem_por_nome_dentro_do_grupo_tambem() {
        val g = entradas(listOf(p("p1", "B", "G"), p("p2", "A", "G")), Ordem.NOME).single() as Entrada.Grupo
        assertEquals(listOf("A", "B"), g.packs.map { it.name })
    }

    // ---------- Na pasta guardada ----------

    private fun store() = PackStore(tmp.root, trayFrom = { byteArrayOf(7) })

    @Test fun pasta_cheia_abre_a_2_no_mesmo_grupo_e_cor() {
        val s = store()
        val gatos = s.createPack("Gatinhos", color = 0x123456)
        repeat(31) { s.addSticker(gatos.id, byteArrayOf(1), byteArrayOf(2)) }
        val (a, b) = s.packs().drop(1)
        assertEquals("Gatinhos", a.group)
        assertEquals("Gatinhos 2", b.name)
        assertEquals("Gatinhos", b.group)
        assertEquals(0x123456, b.color)
    }

    @Test fun ja_num_grupo_a_nova_fica_nele() {
        val s = store()
        val x = s.createPack("Gatos pretos")
        s.setGroup(x.id, "Bichos")
        repeat(31) { s.addSticker(x.id, byteArrayOf(1), null) }
        assertEquals(listOf("Bichos", "Bichos"), s.packs().drop(1).map { it.group })
    }

    @Test fun grupo_renomear_e_desfazer() {
        val s = store()
        val a = s.createPack("A"); val b = s.createPack("B")
        s.setGroup(a.id, " Bichos "); s.setGroup(b.id, "Bichos")
        assertEquals("Bichos", s.packs().first { it.id == a.id }.group)
        s.renameGroup("Bichos", "Animais")
        assertEquals(listOf("Animais", "Animais"), s.packs().drop(1).map { it.group })
        s.renameGroup("Animais", "  ")
        assertEquals(listOf(null, null), s.packs().drop(1).map { it.group })
        // O grupo não muda nada no WhatsApp: não pede reenvio.
        assertEquals(1, s.packs().first { it.id == a.id }.imageDataVersion)
    }

    @Test fun reordenar_guarda_a_ordem_e_nao_perde_pasta() {
        val s = store()
        val a = s.createPack("A"); val b = s.createPack("B")
        s.reorder(listOf(b.id, "minhas"))
        assertEquals(listOf(b.id, "minhas", a.id), s.packs().map { it.id })
    }

    @Test fun reordenar_guarda_a_cor_de_quem_nao_tinha() {
        val s = store()
        val a = s.createPack("A", color = 0x111111)
        s.reorder(listOf(a.id, "minhas"), coresAtuais = mapOf("minhas" to 0x222222, a.id to 0x999999))
        val (pa, minhas) = s.packs()
        assertEquals(0x111111, pa.color)
        assertEquals(0x222222, minhas.color)
    }

    @Test fun mover_figurinha() {
        val s = store()
        val de = s.packs().first().id
        repeat(2) { s.addSticker(de, byteArrayOf(it.toByte()), byteArrayOf(9)) }
        val para = s.createPack("Destino")
        val nome = s.packs().first().stickers.first()
        val (origem, destino) = s.moveSticker(de, nome, para.id)
        assertEquals(1, origem.stickers.size)
        assertEquals(listOf(nome), destino.stickers)
        assertTrue(s.file(para.id, nome).exists())
        assertFalse(s.file(de, nome).exists())
        assertTrue(s.file(para.id, TRAY_FILE).exists())
        assertEquals(2, destino.imageDataVersion)
        assertEquals(4, origem.imageDataVersion)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nao_move_pra_pasta_de_outro_tipo() {
        val s = store()
        s.addSticker("minhas", byteArrayOf(1), null)
        val anim = s.createPack("Vídeos")
        s.addSticker(anim.id, byteArrayOf(1), null, animated = true)
        s.moveSticker("minhas", s.packs().first().stickers.first(), anim.id)
    }

    @Test fun grupos_existentes_por_nome_sem_repetir() {
        val g = gruposExistentes(listOf(p("p1", "x", "memes"), p("p2", "y", "Ágape"), p("p3", "z"), p("p4", "w", "memes"), p("p5", "v", "Bichos")))
        assertEquals(listOf("Ágape", "Bichos", "memes"), g)
        assertTrue(gruposExistentes(listOf(p("p1", "x"))).isEmpty())
    }

    @Test fun criada_em() {
        assertEquals(0L, criadaEm(p("minhas", "x")))
        assertEquals(1797471862024L, criadaEm(p("p1797471862024", "x")))
        assertNull(Pack("p1", "x", emptyList()).group)
    }
}
