package com.gamerlauncher.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/** "Launch profile" per emulator: daftar intent yang dicoba berurutan sampai ada yang berhasil. */
object Launch {

    /** content://...externalstorage... -> /storage/emulated/0/... (dibutuhkan RetroArch). */
    fun path(uri: Uri): String? {
        if (uri.authority != "com.android.externalstorage.documents") return null
        val id = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
        val vol = id.substringBefore(':')
        val rest = id.substringAfter(':', "")
        return if (vol == "primary") "/storage/emulated/0/$rest" else "/storage/$vol/$rest"
    }

    private fun main() = Intent(Intent.ACTION_MAIN)

    fun candidates(emu: Emu, pkg: String, g: Game, core: String?): List<Intent> {
        val u = g.uri
        val us = u.toString()
        fun view() = Intent(Intent.ACTION_VIEW).setPackage(pkg).setDataAndType(u, "*/*")

        val list: List<Intent> = when (emu.id) {
            "dolphin" -> listOf(
                main().setClassName(pkg, "org.dolphinemu.dolphinemu.ui.main.MainActivity").putExtra("AutoStartFile", us),
                view()
            )
            "aethersx2" -> listOf(
                main().setClassName(pkg, "xyz.aethersx2.android.EmulationActivity").putExtra("bootPath", us),
                view()
            )
            "duckstation" -> listOf(
                main().setClassName(pkg, "com.github.stenzek.duckstation.EmulationActivity").putExtra("bootPath", us),
                view()
            )
            "melonds" -> listOf(
                main().setClassName(pkg, "me.magnum.melonds.ui.emulator.EmulatorActivity").putExtra("uri", us),
                view()
            )
            "retroarch" -> {
                val p = path(u)
                val c = core?.removeSuffix("_libretro_android.so")?.removeSuffix("_libretro")
                if (p == null || c.isNullOrBlank()) emptyList()
                else listOf(
                    main().setClassName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture")
                        .putExtra("ROM", p)
                        .putExtra("LIBRETRO", "/data/data/$pkg/cores/${c}_libretro_android.so")
                        .putExtra("CONFIGFILE", "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg")
                        .putExtra("QUITFOCUS", "")
                        .putExtra("IME", "com.android.inputmethod.latin/.LatinIME")
                )
            }
            else -> listOf(view())   // PPSSPP, Citra/Lime3DS, Yuzu/Eden, Flycast, Mupen64, dll: ACTION_VIEW
        }
        return list.map {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .apply { clipData = ClipData.newRawUri("rom", u) }
        }
    }

    fun start(ctx: Context, emu: Emu, pkg: String, g: Game, core: String?): Boolean {
        runCatching { ctx.grantUriPermission(pkg, g.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        for (i in candidates(emu, pkg, g, core)) {
            try { ctx.startActivity(i); return true } catch (_: Exception) { }
        }
        return false
    }
}
