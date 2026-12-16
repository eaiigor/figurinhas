package dev.igorlima.figurinhas.whatsapp

import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import dev.igorlima.figurinhas.packs.Pack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class WhatsAppLauncherTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val pm get() = context.packageManager

    private fun install(name: String) = shadowOf(pm).installPackage(PackageInfo().apply { packageName = name })

    @Test fun none_installed() = assertTrue(installedWhatsApps(pm).isEmpty())

    @Test fun only_business() {
        install("com.whatsapp.w4b")
        assertEquals(listOf("com.whatsapp.w4b"), installedWhatsApps(pm))
    }

    @Test fun both_in_order() {
        install("com.whatsapp.w4b")
        install("com.whatsapp")
        assertEquals(listOf("com.whatsapp", "com.whatsapp.w4b"), installedWhatsApps(pm))
    }

    @Test fun intent_extras() {
        val pack = Pack(id = "minhas", name = "Minhas figurinhas", stickers = listOf("a", "b", "c"))
        val intent = addPackIntent("com.whatsapp", "x.y.stickercontentprovider", pack)
        assertEquals("com.whatsapp.intent.action.ENABLE_STICKER_PACK", intent.action)
        assertEquals("com.whatsapp", intent.`package`)
        assertEquals("minhas", intent.getStringExtra("sticker_pack_id"))
        assertEquals("x.y.stickercontentprovider", intent.getStringExtra("sticker_pack_authority"))
        assertEquals("Minhas figurinhas", intent.getStringExtra("sticker_pack_name"))
    }
}
