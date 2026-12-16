package dev.igorlima.figurinhas.packs

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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
) {
    val canSend get() = stickers.size >= MIN_TO_SEND
    val missing get() = (MIN_TO_SEND - stickers.size).coerceAtLeast(0)
    val needsUpdate get() = sentVersion != null && sentVersion != imageDataVersion
    val isUpToDate get() = sentVersion != null && sentVersion == imageDataVersion
}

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
    fun addSticker(packId: String, webp: ByteArray, trayPng: ByteArray?): Pack =
        addStickers(packId, listOf(webp to trayPng)).first()

    /**
     * Várias de uma vez, com uma única escrita do índice. Retorna as pastas onde caíram,
     * na ordem (a primeira é a de destino, a não ser que ela já estivesse cheia).
     */
    @Synchronized
    fun addStickers(packId: String, items: List<Pair<ByteArray, ByteArray?>>): List<Pack> {
        var all = packs()
        val origin = all.first { it.id == packId }
        val touched = LinkedHashSet<String>()
        for ((webp, trayPng) in items) {
            var target = all.first { it.id == packId }
            var n = 2
            while (target.stickers.size >= MAX_PER_PACK) {
                val name = "${origin.name} $n"
                target = all.firstOrNull { it.name == name }
                    ?: Pack(id = newId(all), name = name, stickers = emptyList()).also { all = all + it }
                n++
            }
            val dir = File(root, target.id).apply { mkdirs() }
            val fileName = newStickerName(dir)
            File(dir, fileName).writeBytes(webp)
            val tray = File(dir, TRAY_FILE)
            if (!tray.exists() && trayPng != null) tray.writeBytes(trayPng)
            val updated = target.copy(stickers = target.stickers + fileName, imageDataVersion = target.imageDataVersion + 1)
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
        val updated = update(packId) { it.copy(stickers = it.stickers - fileName, imageDataVersion = it.imageDataVersion + 1) }
        val tray = file(packId, TRAY_FILE)
        when {
            updated.stickers.isEmpty() -> tray.delete()
            wasFirst -> tray.writeBytes(trayFrom(file(packId, updated.stickers.first())))
        }
        return updated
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
