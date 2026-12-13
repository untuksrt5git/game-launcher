package com.gamerlauncher.app

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.documentfile.provider.DocumentFile
import java.io.File

const val ROOT = "*root*"

enum class Kind { EMULATOR, GAME, OTHER }

sealed interface Item {
    val key: String
    val title: String
}

data class AppItem(val pkg: String, override val title: String, val kind: Kind, val color: Long) : Item {
    override val key: String get() = "app:$pkg"
}

data class Game(
    val platform: String,
    override val title: String,
    val base: String,        // nama file tanpa ekstensi (dipakai untuk cover)
    val uri: Uri,
    val cover: String?,      // uri gambar (SAF) atau path file lokal
) : Item {
    override val key: String get() = "rom:$platform:$uri"
}

data class Platform(
    val id: String,
    val name: String,
    val emoji: String,
    val color: Long,
    val exts: Set<String>,
    val aliases: Set<String>,   // sudah dinormalisasi (huruf kecil, tanpa spasi/simbol)
    val lr: String?,            // nama folder di thumbnails.libretro.com
    val raCore: String?,        // core RetroArch bawaan
)

data class Emu(
    val id: String,
    val name: String,
    val pkgs: List<String>,
    val platforms: Set<String>,
    val color: Long,
)

fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

object Platforms {
    // Platform cartridge: ROM sering disimpan dalam zip/7z (didukung RetroArch & beberapa emulator)
    private val zipOk = setOf("nes", "snes", "gb", "gbc", "gba", "nds", "n64", "genesis", "sms", "gg")
    private val base = listOf(
        Platform("nes", "NES", "👾", 0xFFFF5C5C, setOf("nes", "fds"), setOf("nes", "nintendo", "famicom", "nintendoentertainmentsystem"), "Nintendo - Nintendo Entertainment System", "fceumm"),
        Platform("snes", "Super Nintendo", "🎮", 0xFFB26BFF, setOf("sfc", "smc", "fig", "swc"), setOf("snes", "supernintendo", "superfamicom", "sfc"), "Nintendo - Super Nintendo Entertainment System", "snes9x"),
        Platform("gb", "Game Boy", "🟩", 0xFF8BC34A, setOf("gb"), setOf("gb", "gameboy"), "Nintendo - Game Boy", "gambatte"),
        Platform("gbc", "Game Boy Color", "🌈", 0xFFFFC107, setOf("gbc"), setOf("gbc", "gameboycolor"), "Nintendo - Game Boy Color", "gambatte"),
        Platform("gba", "Game Boy Advance", "🟪", 0xFF7C4DFF, setOf("gba"), setOf("gba", "gameboyadvance"), "Nintendo - Game Boy Advance", "mgba"),
        Platform("nds", "Nintendo DS", "📱", 0xFFFFA63D, setOf("nds", "dsi"), setOf("nds", "ds", "nintendods"), "Nintendo - Nintendo DS", "melonds"),
        Platform("3ds", "Nintendo 3DS", "🔺", 0xFFFF3D6E, setOf("3ds", "cia", "cxi", "3dsx"), setOf("3ds", "nintendo3ds"), "Nintendo - Nintendo 3DS", null),
        Platform("n64", "Nintendo 64", "🕹️", 0xFF3DDC84, setOf("n64", "z64", "v64"), setOf("n64", "nintendo64"), "Nintendo - Nintendo 64", "mupen64plus_next_gles3"),
        Platform("gc", "GameCube", "🟣", 0xFF6C5CE7, setOf("iso", "gcm", "rvz", "gcz", "ciso"), setOf("gc", "gamecube", "ngc", "nintendogamecube"), "Nintendo - GameCube", null),
        Platform("wii", "Wii", "⚪", 0xFF35C7FF, setOf("wbfs", "iso", "rvz", "wad", "gcz"), setOf("wii", "nintendowii"), "Nintendo - Wii", null),
        Platform("switch", "Nintendo Switch", "🔴", 0xFFFF2B4D, setOf("nsp", "xci"), setOf("switch", "nsw", "nintendoswitch"), "Nintendo - Nintendo Switch", null),
        Platform("ps1", "PlayStation", "💿", 0xFF8E9BFF, setOf("cue", "chd", "pbp", "iso", "m3u", "img"), setOf("ps1", "psx", "psone", "playstation", "playstation1", "sonyplaystation"), "Sony - PlayStation", "pcsx_rearmed"),
        Platform("ps2", "PlayStation 2", "💽", 0xFF4D8DFF, setOf("iso", "chd", "cso", "gz"), setOf("ps2", "playstation2", "sonyplaystation2"), "Sony - PlayStation 2", null),
        Platform("psp", "PSP", "🎵", 0xFF2D6BFF, setOf("iso", "cso", "pbp"), setOf("psp", "playstationportable", "sonyplaystationportable"), "Sony - PlayStation Portable", null),
        Platform("vita", "PS Vita", "🔷", 0xFF00B3FF, setOf("vpk"), setOf("vita", "psvita", "playstationvita"), "Sony - PlayStation Vita", null),
        Platform("dc", "Dreamcast", "🌀", 0xFFFF9A3D, setOf("gdi", "cdi", "chd", "cue"), setOf("dc", "dreamcast", "segadreamcast"), "Sega - Dreamcast", "flycast"),
        Platform("genesis", "Sega Genesis", "⚡", 0xFF5CE1E6, setOf("md", "gen", "smd"), setOf("genesis", "megadrive", "md", "segagenesis", "segamegadrive"), "Sega - Mega Drive - Genesis", "genesis_plus_gx"),
        Platform("sms", "Master System", "🔵", 0xFF4FC3F7, setOf("sms"), setOf("sms", "mastersystem", "segamastersystem"), "Sega - Master System - Mark III", "genesis_plus_gx"),
        Platform("gg", "Game Gear", "🔋", 0xFF26A69A, setOf("gg"), setOf("gg", "gamegear", "segagamegear"), "Sega - Game Gear", "genesis_plus_gx"),
        Platform("arcade", "Arcade", "🕹️", 0xFFFFEB3B, setOf("zip"), setOf("arcade", "mame", "fbneo"), null, "fbneo"),
    )
    val all: List<Platform> = base.map { if (it.id in zipOk) it.copy(exts = it.exts + setOf("zip", "7z")) else it }
    val byId: Map<String, Platform> = all.associateBy { it.id }
}

object Emus {
    // Urutan = prioritas default. RetroArch sengaja paling akhir.
    val all = listOf(
        Emu("ppsspp", "PPSSPP", listOf("org.ppsspp.ppsspp", "org.ppsspp.ppssppgold"), setOf("psp"), 0xFF2D6BFF),
        Emu("dolphin", "Dolphin", listOf("org.dolphinemu.dolphinemu", "org.dolphinemu.mmjr"), setOf("gc", "wii"), 0xFF35C7FF),
        Emu("aethersx2", "NetherSX2 / AetherSX2", listOf("xyz.aethersx2.android"), setOf("ps2"), 0xFF4D8DFF),
        Emu("duckstation", "DuckStation", listOf("com.github.stenzek.duckstation"), setOf("ps1"), 0xFF8E9BFF),
        Emu("epsxe", "ePSXe", listOf("com.epsxe.ePSXe"), setOf("ps1"), 0xFF8E9BFF),
        Emu("citra", "Lime3DS / Citra", listOf("io.github.lime3ds.android", "org.citra.citra_emu", "org.citra.citra_emu.canary", "io.github.mandarine3ds.mandarine"), setOf("3ds"), 0xFFFF3D6E),
        Emu("melonds", "melonDS", listOf("me.magnum.melonds"), setOf("nds"), 0xFFFFA63D),
        Emu("drastic", "DraStic", listOf("com.dsemu.drastic"), setOf("nds"), 0xFFFFA63D),
        Emu("mupen64", "Mupen64Plus FZ", listOf("org.mupen64plusae.v3.fzurita"), setOf("n64"), 0xFF3DDC84),
        Emu("flycast", "Flycast", listOf("com.flycast.emulator"), setOf("dc"), 0xFFFF9A3D),
        Emu("redream", "Redream", listOf("io.recompiled.redream"), setOf("dc"), 0xFFFF9A3D),
        Emu("yuzu", "Eden / Yuzu", listOf("dev.eden.eden_emulator", "org.yuzu.yuzu_emu", "org.yuzu.yuzu_emu.ea"), setOf("switch"), 0xFFFF2B4D),
        Emu("vita3k", "Vita3K", listOf("org.vita3k.emulator"), setOf("vita"), 0xFF00B3FF),
        Emu("johngba", "John GBA", listOf("com.johnemulators.johngba"), setOf("gba"), 0xFF7C4DFF),
        Emu("pizzaboy", "Pizza Boy GBA", listOf("it.dbtecno.pizzaboygba"), setOf("gba"), 0xFF7C4DFF),
        Emu("gbaemu", "GBA.emu", listOf("com.explusalpha.GbaEmu"), setOf("gba"), 0xFF7C4DFF),
        Emu("snes9x", "Snes9x EX+", listOf("com.explusalpha.Snes9xPlus"), setOf("snes"), 0xFFB26BFF),
        Emu("mdemu", "MD.emu", listOf("com.explusalpha.MdEmu"), setOf("genesis", "sms", "gg"), 0xFF5CE1E6),
        Emu("nesemu", "NES.emu", listOf("com.explusalpha.NesEmu"), setOf("nes"), 0xFFFF5C5C),
        Emu("winlator", "Winlator", listOf("com.winlator", "com.winlator.cmod"), emptySet(), 0xFFB26BFF),
        Emu("retroarch", "RetroArch", listOf("com.retroarch", "com.retroarch.aarch64", "com.retroarch.ra32"),
            setOf("nes", "snes", "gb", "gbc", "gba", "nds", "n64", "ps1", "genesis", "sms", "gg", "arcade", "dc"), 0xFFE6E6E6),
    )
    val byPkg: Map<String, Emu> = all.flatMap { e -> e.pkgs.map { it to e } }.toMap()
}

object Achievements {
    val list = listOf(1 to "PRESS START", 10 to "ROOKIE GAMER", 25 to "PRO PLAYER", 50 to "ELITE", 100 to "LEGEND")
    fun at(total: Int): String? = list.firstOrNull { it.first == total }?.second
}

const val COLOR_EMU = 0xFF00E5FF
const val COLOR_GAME = 0xFFFF2BD6
const val COLOR_OTHER = 0xFF7C8CFF

fun prettyPath(s: String?): String =
    if (s == null) "Belum dipilih" else (Uri.parse(s).lastPathSegment?.substringAfter(':') ?: s)

private val tagRegex = Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]")
fun cleanTitle(base: String): String {
    val t = base.replace('_', ' ').replace(tagRegex, "").trim()
    return t.ifEmpty { base }
}

@Suppress("DEPRECATION")
private fun isGame(ai: ApplicationInfo): Boolean =
    ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0

fun scanApps(ctx: Context, overrides: Map<String, String>): Pair<List<AppItem>, Map<String, ImageBitmap>> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val icons = HashMap<String, ImageBitmap>()
    val out = ArrayList<AppItem>()
    for (ri in pm.queryIntentActivities(intent, 0).distinctBy { it.activityInfo.packageName }) {
        val pkg = ri.activityInfo.packageName
        if (pkg == ctx.packageName) continue
        val label = ri.loadLabel(pm).toString()
        val emu = Emus.byPkg[pkg]
        val kind = overrides[pkg]?.let { runCatching { Kind.valueOf(it) }.getOrNull() } ?: when {
            emu != null -> Kind.EMULATOR
            label.contains("emulator", true) || label.lowercase().endsWith(" emu") -> Kind.EMULATOR
            isGame(ri.activityInfo.applicationInfo) -> Kind.GAME
            else -> Kind.OTHER
        }
        val color = when (kind) {
            Kind.EMULATOR -> emu?.color ?: COLOR_EMU
            Kind.GAME -> COLOR_GAME
            Kind.OTHER -> COLOR_OTHER
        }
        runCatching { icons[pkg] = ri.loadIcon(pm).toBitmap(112, 112).asImageBitmap() }
        out.add(AppItem(pkg, label, kind, color))
    }
    out.sortBy { it.title.lowercase() }
    return out to icons
}

private val IMG_EXT = setOf("png", "jpg", "jpeg", "webp")

/** Pindai folder ROM satu platform. Cover diambil dari gambar bernama sama di folder yang sama/subfolder, atau cover hasil unduhan. */
fun scanGames(ctx: Context, pf: Platform, folder: Uri, onProgress: (Int, Int) -> Unit = { _, _ -> }): List<Game> {
    val root = DocumentFile.fromTreeUri(ctx, folder) ?: return emptyList()
    val roms = ArrayList<DocumentFile>()
    val images = HashMap<String, String>()
    var count = 0
    fun walk(dir: DocumentFile, depth: Int) {
        if (depth > 6 || count > 8000) return
        for (f in dir.listFiles()) {
            count++
            if (count % 20 == 0) onProgress(count, roms.size)
            val n = f.name ?: continue
            if (f.isDirectory) { walk(f, depth + 1); continue }
            val ext = n.substringAfterLast('.', "").lowercase()
            val base = n.substringBeforeLast('.')
            if (ext in pf.exts) roms.add(f)
            else if (ext in IMG_EXT) images.putIfAbsent(base.lowercase(), f.uri.toString())
        }
    }
    walk(root, 0)
    onProgress(count, roms.size)
    val dl = File(ctx.filesDir, "covers/${pf.id}")
    return roms.mapNotNull { f ->
        val n = f.name ?: return@mapNotNull null
        val base = n.substringBeforeLast('.')
        val local = File(dl, Covers.safe(base) + ".png")
        val cover = images[base.lowercase()] ?: if (local.exists()) local.absolutePath else null
        Game(pf.id, cleanTitle(base), base, f.uri, cover)
    }.sortedBy { it.title.lowercase() }
}

/** Dari satu folder induk (mis. /Roms) cari subfolder yang namanya cocok dengan platform. */
fun mapRoot(ctx: Context, root: Uri): Map<String, String> {
    val r = DocumentFile.fromTreeUri(ctx, root) ?: return emptyMap()
    val out = HashMap<String, String>()
    fun visit(d: DocumentFile, depth: Int) {
        for (c in d.listFiles()) {
            if (!c.isDirectory) continue
            val n = norm(c.name ?: continue)
            val pf = Platforms.all.firstOrNull { n in it.aliases }
            if (pf != null) out.putIfAbsent(pf.id, c.uri.toString())
            else if (depth < 1) visit(c, depth + 1)
        }
    }
    visit(r, 0)
    return out
}
