package dev.igorlima.figurinhas.whatsapp

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import dev.igorlima.figurinhas.packs.Pack
import dev.igorlima.figurinhas.packs.PackStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class StickerContentProviderTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val authority get() = context.packageName + AUTHORITY_SUFFIX
    private lateinit var provider: StickerContentProvider
    private lateinit var store: PackStore

    @Before fun setUp() {
        store = PackStore(File(context.filesDir, "packs"), trayFrom = { it.readBytes() })
        provider = Robolectric.buildContentProvider(StickerContentProvider::class.java).create(authority).get()
    }

    private fun fill(n: Int): Pack {
        var p = store.packs().first()
        repeat(n) { p = store.addSticker(p.id, ByteArray(10) { 1 }, byteArrayOf(5)) }
        return p
    }

    private fun uri(path: String) = Uri.parse("content://$authority/$path")

    @Test fun metadata_lists_sendable_packs_only() {
        fill(2)
        provider.query(uri("metadata"), null, null, null, null)!!.use { assertEquals(0, it.count) }
        fill(1)
        provider.query(uri("metadata"), null, null, null, null)!!.use { assertEquals(1, it.count) }
    }

    @Test fun metadata_row_values() {
        val pack = fill(3)
        provider.query(uri("metadata/${pack.id}"), null, null, null, null)!!.use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            fun s(col: String) = c.getString(c.getColumnIndexOrThrow(col))
            assertEquals(pack.id, s("sticker_pack_identifier"))
            assertEquals("Minhas figurinhas", s("sticker_pack_name"))
            assertEquals("Figurinhas", s("sticker_pack_publisher"))
            assertEquals("tray.png", s("sticker_pack_icon"))
            assertEquals(pack.imageDataVersion.toString(), s("image_data_version"))
            assertEquals(0, c.getInt(c.getColumnIndexOrThrow("animated_sticker_pack")))
        }
    }

    @Test fun som_vai_pro_whatsapp() {
        val p = store.createPack("Vídeos")
        val com = dev.igorlima.figurinhas.video.Som(byteArrayOf(7, 7, 7), "opus")
        store.addStickers(p.id, List(3) { ByteArray(10) { 1 } to byteArrayOf(5) }, animated = true, sons = listOf(com, null, null))
        val pack = store.packs().first { it.id == p.id }
        val nome = pack.sounds.getValue(pack.stickers[0])
        provider.query(uri("stickers/${p.id}"), null, null, null, null)!!.use { c ->
            val col = c.getColumnIndexOrThrow("sticker_sound_file_name")
            c.moveToFirst(); assertEquals(nome, c.getString(col))
            c.moveToNext(); assertEquals("", c.getString(col))
        }
        assertEquals("audio/ogg", provider.getType(uri("stickers_asset/${p.id}/$nome")))
        provider.openAssetFile(uri("stickers_asset/${p.id}/$nome"), "r").use { assertEquals(3L, it.length) }
    }

    @Test fun pasta_de_animadas_avisa_o_whatsapp() {
        val p = store.createPack("Vídeos")
        repeat(3) { store.addSticker(p.id, ByteArray(10) { 1 }, byteArrayOf(5), animated = true) }
        provider.query(uri("metadata/${p.id}"), null, null, null, null)!!.use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(c.getColumnIndexOrThrow("animated_sticker_pack")))
        }
    }

    @Test fun stickers_rows() {
        val pack = fill(3)
        provider.query(uri("stickers/${pack.id}"), null, null, null, null)!!.use { c ->
            assertEquals(3, c.count)
            c.moveToFirst()
            assertEquals(pack.stickers[0], c.getString(c.getColumnIndexOrThrow("sticker_file_name")))
            assertEquals("😀", c.getString(c.getColumnIndexOrThrow("sticker_emoji")))
        }
    }

    @Test fun asset_opens_file() {
        val pack = fill(3)
        val fd = provider.openAssetFile(uri("stickers_asset/${pack.id}/${pack.stickers[0]}"), "r")
        assertNotNull(fd)
        assertEquals(10L, fd!!.length)
        assertEquals("image/webp", provider.getType(uri("stickers_asset/${pack.id}/${pack.stickers[0]}")))
        assertEquals("image/png", provider.getType(uri("stickers_asset/${pack.id}/tray.png")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknown_uri_throws() {
        provider.query(uri("qualquer/coisa"), null, null, null, null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun asset_path_traversal_is_refused() {
        val pack = fill(3)
        provider.openAssetFile(uri("stickers_asset/${pack.id}/..%2Fpacks.json"), "r")
    }
}
