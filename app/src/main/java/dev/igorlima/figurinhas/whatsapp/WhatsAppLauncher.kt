package dev.igorlima.figurinhas.whatsapp

import android.content.Intent
import android.content.pm.PackageManager
import dev.igorlima.figurinhas.packs.Pack

val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

/** WhatsApp e/ou WhatsApp Business instalados, nessa ordem. */
fun installedWhatsApps(pm: PackageManager): List<String> = WHATSAPP_PACKAGES.filter { name ->
    try {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(name, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}

/** Intent oficial que abre o WhatsApp perguntando se quer adicionar o pacote. */
fun addPackIntent(packageName: String, authority: String, pack: Pack): Intent =
    Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
        putExtra("sticker_pack_id", pack.id)
        putExtra("sticker_pack_authority", authority)
        putExtra("sticker_pack_name", pack.name)
        setPackage(packageName)
    }
