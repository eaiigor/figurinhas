package dev.igorlima.figurinhas.packs

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import dev.igorlima.figurinhas.video.Som
import java.io.File

const val MAX_PER_PACK = 30
const val MIN_TO_SEND = 3
const val DEFAULT_PACK_NAME = "Minhas figurinhas"
const val TRAY_FILE = "tray.png"

/** Uma pasta do app = um pacote no WhatsApp. */
@Serializable
data class Pack(
    val id: String,
    val name: String,
    val stickers: List<String>,
    val imageDataVersion: Int = 1,
    val sentVersion: Int? = null,
    /** Cor escolhida para a pasta (ARGB). `null` = pasta antiga, usa a cor pela posição. Não vai pro WhatsApp. */
    val color: Int? = null,
    /** O WhatsApp não deixa misturar: a pasta é toda de animadas ou toda de paradas. */
    val animated: Boolean = false,
    /** Nome do grupo (ex.: "Gatinhos" junta Gatinhos, Gatinhos 2…). Só existe no app. */
    val group: String? = null,
    /** Figurinha → arquivo de som dela (`.opus` ou `.m4a`, na mesma pasta). Figurinha sem som não aparece. */
    val sounds: Map<String, String> = emptyMap(),
) {
    fun soundOf(sticker: String): String? = sounds[sticker]

    /** Pasta vazia que nunca foi pro WhatsApp serve para os dois tipos; a primeira figurinha decide. */
    fun accepts(animada: Boolean) = animated == animada || (stickers.isEmpty() && sentVersion == null)

    val canSend get() = stickers.size >= MIN_TO_SEND
    val missing get() = (MIN_TO_SEND - stickers.size).coerceAtLeast(0)
    val needsUpdate get() = sentVersion != null && sentVersion != imageDataVersion
    val isUpToDate get() = sentVersion != null && sentVersion == imageDataVersion
}

/** Onde salvar: a pasta escolhida, se servir; senão outra do mesmo tipo. `null` = precisa criar uma. */
fun pastaPara(packs: List<Pack>, alvoId: String?, animada: Boolean): Pack? =
    packs.firstOrNull { it.id == alvoId && it.accepts(animada) }
        ?: packs.lastOrNull { it.animated == animada && it.stickers.isNotEmpty() }
        ?: packs.lastOrNull { it.accepts(animada) }

@Serializable
private data class StoreFile(val packs: List<Pack>)

/**
 * Guarda pastas e figurinhas em [root]: `packs.json` + `root/<packId>/<arquivo>`.
 * Relê o JSON a cada operação porque o provider do WhatsApp usa outra instância.
 * [trayFrom] gera o ícone da bandeja a partir do arquivo de uma figurinha.
 */
class PackStore(private val root: File, private val trayFrom: (File) -> ByteArray) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val index get() = File(root, "packs.json")

    @Synchronized
    fun packs(): List<Pack> {
        if (!index.exists()) {
            val initial = listOf(Pack(id = "minhas", name = DEFAULT_PACK_NAME, stickers = emptyList()))
            write(initial)
            return initial
        }
        return json.decodeFromString<StoreFile>(index.readText()).packs
    }

    fun file(packId: String, fileName: String) = File(File(root, packId), fileName)

    @Synchronized
    fun createPack(name: String, color: Int? = null): Pack {
        val all = packs()
        val pack = Pack(id = newId(all), name = cleanName(name), stickers = emptyList(), color = color)
        write(all + pack)
        return pack
    }

    @Synchronized
    fun renamePack(packId: String, name: String): Pack =
        update(packId) { it.copy(name = cleanName(name), imageDataVersion = it.imageDataVersion + 1) }

    /** Só muda a cor no app: não mexe na versão, então não pede pra reenviar ao WhatsApp. */
    @Synchronized
    fun setPackColor(packId: String, color: Int): Pack = update(packId) { it.copy(color = color) }

    @Synchronized
    fun deletePack(packId: String) {
        val all = packs()
        check(all.size > 1) { "Não dá pra apagar a única pasta." }
        write(all.filterNot { it.id == packId })
        File(root, packId).deleteRecursively()
    }

    /** Adiciona na pasta; se ela estiver cheia, vai para "<nome> 2" (e assim por diante). Retorna onde caiu. */
    @Synchronized
    fun addSticker(packId: String, webp: ByteArray, trayPng: ByteArray?, animated: Boolean = false): Pack =
        addStickers(packId, listOf(webp to trayPng), animated).first()

    /**
     * Várias de uma vez, com uma única escrita do índice. Retorna as pastas onde caíram,
     * na ordem (a primeira é a de destino, a não ser que ela já estivesse cheia).
     */
    @Synchronized
    fun addStickers(packId: String, items: List<Pair<ByteArray, ByteArray?>>, animated: Boolean = false, sons: List<Som?> = emptyList()): List<Pack> {
        var all = packs()
        val origin = all.first { it.id == packId }
        require(origin.accepts(animated)) { "Figurinha animada e parada não ficam na mesma pasta." }
        val touched = LinkedHashSet<String>()
        for ((k, item) in items.withIndex()) {
            val (webp, trayPng) = item
            var target = all.first { it.id == packId }
            var n = 2
            while (target.stickers.size >= MAX_PER_PACK || !target.accepts(animated)) {
                val name = "${origin.name} $n"
                // A continuação fica no mesmo grupo (e com a mesma cor) da pasta que encheu.
                val grupo = origin.group ?: origin.name
                if (origin.group == null) all = all.map { if (it.id == origin.id) it.copy(group = grupo) else it }
                target = all.firstOrNull { it.name == name }
                    ?: Pack(id = newId(all), name = name, stickers = emptyList(), color = origin.color, group = grupo).also { all = all + it }
                n++
            }
            val dir = File(root, target.id).apply { mkdirs() }
            val fileName = newStickerName(dir)
            File(dir, fileName).writeBytes(webp)
            val tray = File(dir, TRAY_FILE)
            if (!tray.exists() && trayPng != null) tray.writeBytes(trayPng)
            val som = sons.getOrNull(k)?.let { s ->
                val nome = fileName.removeSuffix(".webp") + "." + s.extensao
                File(dir, nome).writeBytes(s.bytes)
                fileName to nome
            }
            val updated = target.copy(
                stickers = target.stickers + fileName, imageDataVersion = target.imageDataVersion + 1, animated = animated,
                sounds = if (som != null) target.sounds + som else target.sounds,
            )
            all = all.map { if (it.id == updated.id) updated else it }
            touched += updated.id
        }
        write(all)
        return touched.map { id -> all.first { it.id == id } }
    }

    @Synchronized
    fun deleteSticker(packId: String, fileName: String): Pack {
        val pack = packs().first { it.id == packId }
        val wasFirst = pack.stickers.firstOrNull() == fileName
        file(packId, fileName).delete()
        pack.soundOf(fileName)?.let { file(packId, it).delete() }
        val updated = update(packId) { it.copy(stickers = it.stickers - fileName, imageDataVersion = it.imageDataVersion + 1, sounds = it.sounds - fileName) }
        val tray = file(packId, TRAY_FILE)
        when {
            updated.stickers.isEmpty() -> tray.delete()
            wasFirst -> tray.writeBytes(trayFrom(file(packId, updated.stickers.first())))
        }
        return updated
    }

    /** Põe a pasta num grupo (ou tira, com `null` ou nome vazio). Não muda nada no WhatsApp. */
    @Synchronized
    fun setGroup(packId: String, group: String?): Pack = update(packId) { it.copy(group = group?.trim()?.ifEmpty { null }) }

    /** Renomeia o grupo em todas as pastas dele; nome vazio desfaz o grupo (as pastas continuam). */
    @Synchronized
    fun renameGroup(old: String, new: String) {
        val nome = new.trim().ifEmpty { null }
        write(packs().map { if (it.group == old) it.copy(group = nome) else it })
    }

    /**
     * Nova ordem "do meu jeito". Pasta que não veio em [ids] vai pro fim, na ordem de antes.
     * Pasta antiga sem cor própria pega a cor pela posição: [coresAtuais] guarda a que ela mostra agora, pra não mudar de cor ao trocar de lugar.
     */
    @Synchronized
    fun reorder(ids: List<String>, coresAtuais: Map<String, Int> = emptyMap()) {
        val all = packs().map { it.copy(color = it.color ?: coresAtuais[it.id]) }
        val porId = all.associateBy { it.id }
        val primeiro = ids.distinct().mapNotNull { porId[it] }
        write(primeiro + all.filter { it !in primeiro })
    }

    /** Leva a figurinha pra outra pasta do mesmo tipo, com espaço. Retorna (origem, destino). */
    @Synchronized
    fun moveSticker(fromId: String, fileName: String, toId: String): Pair<Pack, Pack> {
        val all = packs()
        val de = all.first { it.id == fromId }
        val para = all.first { it.id == toId }
        require(fromId != toId && fileName in de.stickers) { "Nada pra mover." }
        require(para.accepts(de.animated)) { "Figurinha animada e parada não ficam na mesma pasta." }
        require(para.stickers.size < MAX_PER_PACK) { "A pasta ${para.name} está cheia." }
        val dir = File(root, toId).apply { mkdirs() }
        val novoNome = if (File(dir, fileName).exists()) newStickerName(dir) else fileName
        val origem = file(fromId, fileName)
        val destino = File(dir, novoNome)
        if (!origem.renameTo(destino)) { origem.copyTo(destino, overwrite = true); origem.delete() }
        val tray = File(dir, TRAY_FILE)
        if (!tray.exists()) tray.writeBytes(trayFrom(destino))
        // O som vai junto, com o nome novo da figurinha.
        val somNovo = de.soundOf(fileName)?.let { antigo ->
            val nome = novoNome.removeSuffix(".webp") + "." + antigo.substringAfterLast('.')
            val f = file(fromId, antigo)
            if (!f.renameTo(File(dir, nome))) { f.copyTo(File(dir, nome), overwrite = true); f.delete() }
            novoNome to nome
        }
        val novoPara = para.copy(
            stickers = para.stickers + novoNome, imageDataVersion = para.imageDataVersion + 1, animated = de.animated,
            sounds = if (somNovo != null) para.sounds + somNovo else para.sounds,
        )
        val novoDe = de.copy(stickers = de.stickers - fileName, imageDataVersion = de.imageDataVersion + 1, sounds = de.sounds - fileName)
        write(all.map { when (it.id) { fromId -> novoDe; toId -> novoPara; else -> it } })
        // Ícone da origem: some se ela esvaziou, e muda se a figurinha que saiu era o ícone.
        val trayDe = file(fromId, TRAY_FILE)
        when {
            novoDe.stickers.isEmpty() -> trayDe.delete()
            de.stickers.first() == fileName -> trayDe.writeBytes(trayFrom(file(fromId, novoDe.stickers.first())))
        }
        return novoDe to novoPara
    }

    @Synchronized
    fun markSent(packId: String): Pack = update(packId) { it.copy(sentVersion = it.imageDataVersion) }

    private fun update(packId: String, change: (Pack) -> Pack): Pack {
        val all = packs()
        val updated = change(all.first { it.id == packId })
        write(all.map { if (it.id == packId) updated else it })
        return updated
    }

    private fun write(packs: List<Pack>) {
        root.mkdirs()
        val tmp = File(root, "packs.json.tmp")
        tmp.writeText(json.encodeToString(StoreFile.serializer(), StoreFile(packs)))
        if (!tmp.renameTo(index)) {
            index.delete()
            tmp.renameTo(index)
        }
    }

    private fun cleanName(name: String) = name.trim().ifEmpty { "Nova pasta" }

    private fun newId(all: List<Pack>): String {
        var stamp = System.currentTimeMillis()
        while (all.any { it.id == "p$stamp" }) stamp++
        return "p$stamp"
    }

    private fun newStickerName(dir: File): String {
        var stamp = System.currentTimeMillis()
        while (File(dir, "s_$stamp.webp").exists()) stamp++
        return "s_$stamp.webp"
    }
}
