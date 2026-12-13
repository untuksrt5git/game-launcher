package com.gamerlauncher.app

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PfCfg(val folder: String? = null, val emu: String? = null, val core: String? = null)
data class ScanProgress(val label: String, val files: Int, val games: Int, val step: Int, val total: Int)
data class LaunchInfo(val title: String, val sub: String, val color: Long, val pkg: String?, val cover: String?)

class MainVm(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    val store = Store(app)
    val sfx = Sfx(app).also { it.enabled = store.sound }

    var apps by mutableStateOf<List<AppItem>>(emptyList()); private set
    var icons by mutableStateOf<Map<String, ImageBitmap>>(emptyMap()); private set
    var games by mutableStateOf<Map<String, List<Game>>>(emptyMap()); private set
    var cfg by mutableStateOf(loadCfg()); private set
    var favs by mutableStateOf(store.favs()); private set
    var recentKeys by mutableStateOf(store.recent()); private set
    var total by mutableIntStateOf(store.total); private set
    var soundOn by mutableStateOf(store.sound); private set
    var loading by mutableStateOf(true); private set
    var launching by mutableStateOf<LaunchInfo?>(null); private set
    var status by mutableStateOf<String?>(null); private set
    var scan by mutableStateOf<ScanProgress?>(null); private set
    var banner by mutableStateOf<String?>(null)

    var pickTarget: String = ROOT

    private var lastScan = 0L
    private var busy = false
    private var job: Job? = null
    private var dlJob: Job? = null

    init { refresh(true) }

    private fun loadCfg(): Map<String, PfCfg> =
        Platforms.all.associate { it.id to PfCfg(store.pf(it.id, "folder"), store.pf(it.id, "emu"), store.pf(it.id, "core")) }

    private fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    // ---------- scan ----------
    fun refresh(full: Boolean) {
        job?.cancel()
        job = viewModelScope.launch {
            busy = true
            if (full) scan = ScanProgress("aplikasi & emulator", 0, 0, 0, 0)
            val (a, ic) = withContext(Dispatchers.IO) { scanApps(ctx, store.overrides()) }
            apps = a; icons = ic; loading = false
            lastScan = SystemClock.elapsedRealtime()
            if (full) {
                val targets = Platforms.all.filter { cfg[it.id]?.folder != null }
                targets.forEachIndexed { i, pf -> scanPlatform(pf, i, targets.size) }
                scan = null
            }
            busy = false
        }
    }

    private suspend fun scanPlatform(pf: Platform, step: Int = 0, total: Int = 1) {
        val f = cfg[pf.id]?.folder
        if (f == null) { games = games - pf.id; return }
        scan = ScanProgress(pf.name, 0, 0, step, total)
        val l = withContext(Dispatchers.IO) {
            runCatching {
                scanGames(ctx, pf, Uri.parse(f)) { files, roms -> scan = ScanProgress(pf.name, files, roms, step, total) }
            }.getOrDefault(emptyList())
        }
        games = games + (pf.id to l)
    }

    fun rescan(pfId: String) {
        val pf = Platforms.byId[pfId] ?: return
        viewModelScope.launch { scanPlatform(pf); scan = null }
    }

    fun onResume() {
        if (!busy && SystemClock.elapsedRealtime() - lastScan > 15_000) refresh(false)
        if (banner != null) {
            sfx.play(Sfx.LEVELUP)
            viewModelScope.launch { delay(4000); banner = null }
        }
    }

    // ---------- konfigurasi platform ----------
    private fun setCfg(id: String, f: (PfCfg) -> PfCfg) {
        val n = f(cfg[id] ?: PfCfg())
        cfg = cfg + (id to n)
        store.setPf(id, "folder", n.folder)
        store.setPf(id, "emu", n.emu)
        store.setPf(id, "core", n.core)
    }

    fun onFolderPicked(uri: Uri) {
        val t = pickTarget
        pickTarget = ROOT
        if (t == ROOT) setRoot(uri) else setPlatformFolder(t, uri)
    }

    private fun setPlatformFolder(id: String, uri: Uri) {
        setCfg(id) { it.copy(folder = uri.toString()) }
        rescan(id)
    }

    private fun setRoot(uri: Uri) {
        viewModelScope.launch {
            scan = ScanProgress("folder platform", 0, 0, 0, 0)
            val found = withContext(Dispatchers.IO) { mapRoot(ctx, uri) }
            if (found.isEmpty()) {
                scan = null
                toast("Tidak ada subfolder platform (mis. psp, ps2, gba). Atur folder tiap platform lewat ⚙️.")
                return@launch
            }
            found.forEach { (id, u) -> setCfg(id) { it.copy(folder = u) } }
            toast("${found.size} platform ditemukan")
            val targets = Platforms.all.filter { it.id in found }
            targets.forEachIndexed { i, pf -> scanPlatform(pf, i, targets.size) }
            scan = null
        }
    }

    fun setEmu(id: String, emuId: String?) = setCfg(id) { it.copy(emu = emuId) }
    fun setCore(id: String, core: String) = setCfg(id) { it.copy(core = core.ifBlank { null }) }

    fun installedEmus(pfId: String): List<Pair<Emu, String>> {
        val pk = apps.map { it.pkg }.toSet()
        return Emus.all.filter { pfId in it.platforms }.mapNotNull { e -> e.pkgs.firstOrNull { it in pk }?.let { e to it } }
    }

    fun emuFor(pfId: String): Pair<Emu, String>? {
        val l = installedEmus(pfId)
        val chosen = cfg[pfId]?.emu
        return l.firstOrNull { it.first.id == chosen } ?: l.firstOrNull()
    }

    fun visiblePlatforms(): List<Platform> =
        Platforms.all.filter { cfg[it.id]?.folder != null || installedEmus(it.id).isNotEmpty() }

    // ---------- cover ----------
    fun downloadCovers(pfId: String) {
        val pf = Platforms.byId[pfId] ?: return
        val list = games[pfId] ?: return
        if (dlJob?.isActive == true) return
        if (pf.lr == null) { toast("Cover otomatis tidak tersedia untuk platform ini."); return }
        dlJob = viewModelScope.launch {
            status = "🖼 Mengunduh cover…"
            val ok = Covers.download(ctx, pf, list) { d, t -> status = "🖼 Cover $d/$t" }
            status = null
            toast(if (ok > 0) "$ok cover berhasil diunduh" else "Tidak ada cover ditemukan. Pastikan internet aktif & nama file ROM standar (No-Intro).")
            scanPlatform(pf)
            scan = null
        }
    }

    // ---------- favorit / tandai / suara ----------
    fun toggleFav(key: String) {
        favs = if (key in favs) favs - key else favs + key
        store.saveFavs(favs)
    }

    fun setKind(pkg: String, kind: Kind?) {
        store.setOverride(pkg, kind)
        refresh(false)
    }

    fun toggleSound() {
        soundOn = !soundOn
        store.sound = soundOn
        sfx.enabled = soundOn
        sfx.play(Sfx.SELECT)
    }

    fun recents(): List<Item> = recentKeys.mapNotNull { k ->
        apps.firstOrNull { it.key == k } ?: games.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.key == k } }
    }

    // ---------- launch ----------
    fun play(g: Game) {
        val pf = Platforms.byId[g.platform] ?: return
        val em = emuFor(g.platform)
        if (em == null) {
            toast("Belum ada emulator untuk ${pf.name}. Pasang emulator atau pilih lewat ⚙️.")
            return
        }
        val core = cfg[g.platform]?.core ?: pf.raCore
        begin(LaunchInfo(g.title, pf.name, pf.color, em.second, g.cover), g.key) {
            Launch.start(ctx, em.first, em.second, g, core) || openApp(em.second)
        }
    }

    fun playApp(a: AppItem) {
        val sub = when (a.kind) { Kind.EMULATOR -> "Emulator"; Kind.GAME -> "Game Android"; Kind.OTHER -> "Aplikasi" }
        begin(LaunchInfo(a.title, sub, a.color, a.pkg, null), a.key) { openApp(a.pkg) }
    }

    private fun begin(info: LaunchInfo, key: String, starter: () -> Boolean) {
        if (launching != null) return
        launching = info
        sfx.play(Sfx.LAUNCH)
        viewModelScope.launch {
            delay(750)
            val ok = starter()
            launching = null
            if (ok) record(key, info) else toast("Gagal membuka ${info.title}")
        }
    }

    private fun openApp(pkg: String): Boolean = try {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        true
    } catch (_: Exception) { false }

    private fun record(key: String, info: LaunchInfo) {
        recentKeys = (listOf(key) + recentKeys.filter { it != key }).take(20)
        store.setRecent(recentKeys)
        val t = store.total + 1
        store.total = t
        total = t
        val ach = Achievements.at(t)
        val lvl = 1 + t / 5
        when {
            ach != null -> {
                banner = "🏆 ACHIEVEMENT: $ach"
                Notifier.post(ctx, 2, "🏆 Achievement Unlocked!", "$ach — $t kali main")
            }
            t % 5 == 0 -> {
                banner = "⬆️ LEVEL UP! LV $lvl"
                Notifier.post(ctx, 3, "⬆️ LEVEL UP!", "Kamu naik ke LV $lvl. Terus gaspol!")
            }
            else -> Notifier.post(ctx, 1, "🎮 Game Mode ON", "Selamat bermain ${info.title} (${info.sub})!")
        }
    }

    override fun onCleared() { sfx.release() }
}
