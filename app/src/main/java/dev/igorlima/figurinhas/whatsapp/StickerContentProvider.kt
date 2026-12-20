package dev.igorlima.figurinhas.whatsapp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import dev.igorlima.figurinhas.packs.Pack
import dev.igorlima.figurinhas.packs.PackStore
import dev.igorlima.figurinhas.packs.TRAY_FILE
import java.io.File

const val AUTHORITY_SUFFIX = ".stickercontentprovider"
const val PUBLISHER = "Figurinhas"
const val DEFAULT_EMOJI = "😀"

/** Expõe as pastas ao WhatsApp no formato do exemplo oficial de pacotes de figurinhas. */
class StickerContentProvider : ContentProvider() {

    private val store by lazy { PackStore(File(context!!.filesDir, "packs"), trayFrom = { it.readBytes() }) }

    override fun onCreate() = true

    private fun sendable(): List<Pack> = store.packs().filter { it.canSend }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val seg = uri.pathSegments
        return when {
            seg.size == 1 && seg[0] == "metadata" -> metadata(sendable())
            seg.size == 2 && seg[0] == "metadata" -> metadata(sendable().filter { it.id == seg[1] })
            seg.size == 2 && seg[0] == "stickers" -> stickers(packOrThrow(seg[1]))
            else -> throw IllegalArgumentException("URI desconhecida: $uri")
        }
    }

    private fun metadata(packs: List<Pack>): Cursor {
        val cursor = MatrixCursor(METADATA_COLUMNS)
        packs.forEach { p ->
            cursor.addRow(arrayOf<Any>(p.id, p.name, PUBLISHER, TRAY_FILE, "", "", "", "", "", "", p.imageDataVersion.toString(), 0, if (p.animated) 1 else 0))
        }
        return cursor
    }

    private fun stickers(pack: Pack): Cursor {
        // O WhatsApp 2.26.48.10 em diante lê o som; os mais antigos ignoram a coluna.
        val cursor = MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji", "sticker_sound_file_name"))
        pack.stickers.forEach { cursor.addRow(arrayOf(it, DEFAULT_EMOJI, pack.soundOf(it) ?: "")) }
        return cursor
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor {
        val file = assetFile(uri)
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, file.length())
    }

    override fun getType(uri: Uri): String {
        val seg = uri.pathSegments
        return when {
            seg.size == 3 && seg[0] == "stickers_asset" -> when (seg[2].substringAfterLast('.')) {
                "png" -> "image/png"
                "opus" -> "audio/ogg"
                "m4a" -> "audio/mp4"
                else -> "image/webp"
            }
            seg.firstOrNull() == "metadata" -> "vnd.android.cursor.dir/vnd.$AUTHORITY_SUFFIX.metadata"
            seg.firstOrNull() == "stickers" -> "vnd.android.cursor.dir/vnd.$AUTHORITY_SUFFIX.stickers"
            else -> throw IllegalArgumentException("URI desconhecida: $uri")
        }
    }

    /** Só entrega arquivos que pertencem ao pacote (figurinhas, sons delas ou o ícone). */
    private fun assetFile(uri: Uri): File {
        val seg = uri.pathSegments
        require(seg.size == 3 && seg[0] == "stickers_asset") { "URI desconhecida: $uri" }
        val pack = packOrThrow(seg[1])
        val name = seg[2]
        require(name == TRAY_FILE || name in pack.stickers || name in pack.sounds.values) { "Arquivo fora do pacote: $name" }
        return store.file(pack.id, name)
    }

    private fun packOrThrow(id: String) =
        store.packs().firstOrNull { it.id == id } ?: throw IllegalArgumentException("Pacote não existe: $id")

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()

    companion object {
        val METADATA_COLUMNS = arrayOf(
            "sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon",
            "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email",
            "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website",
            "sticker_pack_license_agreement_website", "image_data_version",
            "whatsapp_will_not_cache_stickers", "animated_sticker_pack",
        )
    }
}
