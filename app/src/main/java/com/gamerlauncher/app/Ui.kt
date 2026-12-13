package com.gamerlauncher.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun App(vm: MainVm, pickFolder: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var tab by rememberSaveable { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var openPf by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf<Item?>(null) }
    val q = query.trim()
    val inPf = tab == 1 && openPf != null && q.isEmpty()

    BackHandler {
        if (query.isNotEmpty()) query = ""
        else if (tab == 1 && openPf != null) openPf = null
        else if (tab != 0) tab = 0
    }

    val androidGames = remember(vm.apps) { vm.apps.filter { it.kind == Kind.GAME } }
    val otherApps = remember(vm.apps) {
        vm.apps.filter { it.kind != Kind.GAME }.sortedWith(compareBy({ it.kind != Kind.EMULATOR }, { it.title.lowercase() }))
    }
    val pfs = remember(vm.apps, vm.cfg) { vm.visiblePlatforms() }
    val allGames = remember(vm.games) { vm.games.values.flatten() }
    val sGames = remember(allGames, q) {
        if (q.isEmpty()) emptyList() else allGames.filter { it.title.contains(q, true) || it.base.contains(q, true) }.take(300)
    }
    val sApps = remember(vm.apps, q) {
        if (q.isEmpty()) emptyList() else vm.apps.filter { it.title.contains(q, true) }
    }
    val recents = remember(vm.recentKeys, vm.apps, vm.games) { vm.recents() }
    val favGames = remember(allGames, vm.favs) { allGames.filter { it.key in vm.favs } }
    val favApps = remember(vm.apps, vm.favs) { vm.apps.filter { it.key in vm.favs } }
    val favItems: List<Item> = remember(favGames, favApps) { favGames + favApps }

    val tapFx = { vm.sfx.play(Sfx.TAP); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val onGame: (Game) -> Unit = {
        vm.sfx.play(Sfx.SELECT); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); vm.play(it)
    }
    val onApp: (AppItem) -> Unit = {
        vm.sfx.play(Sfx.SELECT); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); vm.playApp(it)
    }
    val onItem: (Item) -> Unit = { item ->
        when (item) {
            is Game -> onGame(item)
            is AppItem -> onApp(item)
        }
    }
    val onLong: (Item) -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.sfx.play(Sfx.TAP); menu = it
    }
    val openPlatform: (String) -> Unit = { vm.sfx.play(Sfx.SELECT); tab = 1; openPf = it }
    val pickRoot = { vm.pickTarget = ROOT; pickFolder() }

    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Header(vm, pickRoot, tapFx)
            if (!inPf) SearchField(query, "Cari game, platform, emulator…") { query = it }
            if (!inPf && q.isEmpty()) {
                val labels = listOf("🏠 Beranda", "🕹️ Platform", "🎮 Android", "⭐ Favorit", "🧰 Aplikasi")
                LazyRow(
                    modifier = Modifier.padding(vertical = 8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(labels) { i, l ->
                        NeonChip(l, tab == i, Cyan) { tapFx(); tab = i; if (i != 1) openPf = null }
                    }
                }
            } else if (q.isNotEmpty()) {
                Text(
                    "${sGames.size + sApps.size} hasil untuk \"$q\"", color = Dim, fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            Box(Modifier.weight(1f)) {
                if (vm.loading && vm.apps.isEmpty()) {
                    CenterMsg("⏳ Memindai game & emulator…")
                } else if (q.isNotEmpty()) {
                    ItemsGrid(sGames, sApps, vm, "Tidak ada hasil.", onGame, onApp, onLong)
                } else if (tab == 0) {
                    Home(vm, recents, pfs, androidGames, favItems, openPlatform, onItem, onLong, { tab = it }, pickRoot)
                } else if (tab == 1) {
                    val pf = openPf?.let { Platforms.byId[it] }
                    if (pf != null) PlatformScreen(pf, vm, { openPf = null }, onGame, onLong, pickFolder)
                    else PlatformsTab(vm, pfs, openPlatform, pickRoot)
                } else if (tab == 2) {
                    ItemsGrid(emptyList(), androidGames, vm, "Belum ada game Android.\nTekan lama aplikasi di tab Aplikasi lalu tandai sebagai Game.", onGame, onApp, onLong)
                } else if (tab == 3) {
                    ItemsGrid(favGames, favApps, vm, "Belum ada favorit.\nTekan lama game untuk menambahkan ⭐", onGame, onApp, onLong)
                } else {
                    ItemsGrid(emptyList(), otherApps, vm, "Tidak ada aplikasi.", onGame, onApp, onLong)
                }
            }
        }

        vm.status?.let { s ->
            Box(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(50)).background(Panel)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) { Text(s, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }

        vm.launching?.let { LaunchOverlay(it, vm) }

        vm.banner?.let { b ->
            Box(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Purple, Magenta)))
                    .clickable { vm.banner = null }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) { Text(b, color = Color.White, fontWeight = FontWeight.Black, letterSpacing = 1.sp) }
        }

        menu?.let { MenuDialog(it, vm) { menu = null } }
    }
}

@Composable
fun Home(
    vm: MainVm, recents: List<Item>, pfs: List<Platform>, androidGames: List<AppItem>, favs: List<Item>,
    openPlatform: (String) -> Unit, onItem: (Item) -> Unit, onLong: (Item) -> Unit,
    goTab: (Int) -> Unit, pickRoot: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            if (recents.isNotEmpty()) Hero(recents.first(), vm) { onItem(recents.first()) }
            else Hint("Selamat datang, Gamer! 🎮 Mainkan sesuatu dan di sini akan muncul kartu \"Lanjutkan bermain\".", null) {}
        }
        if (vm.cfg.values.none { it.folder != null }) item {
            Hint(
                "Pilih folder ROM utama (misalnya Roms). Subfolder bernama psp, ps2, gba, gamecube, dll akan otomatis menjadi platform.",
                "📁 Pilih folder ROM", pickRoot
            )
        }
        if (pfs.isNotEmpty()) item {
            Shelf("🕹️ PLATFORM", { goTab(1) }) {
                items(pfs, key = { it.id }) { pf ->
                    val em = vm.emuFor(pf.id)
                    PlatformCard(pf, vm.games[pf.id]?.size ?: 0, em?.second?.let { vm.icons[it] }, em != null, Modifier.width(150.dp)) {
                        openPlatform(pf.id)
                    }
                }
            }
        }
        if (recents.size > 1) item {
            Shelf("🔥 TERAKHIR DIMAINKAN", null) {
                items(recents.drop(1), key = { it.key }) { r -> ItemCard(r, vm, onItem, onLong) }
            }
        }
        if (favs.isNotEmpty()) item {
            Shelf("⭐ FAVORIT", { goTab(3) }) {
                items(favs.take(20), key = { it.key }) { f -> ItemCard(f, vm, onItem, onLong) }
            }
        }
        if (androidGames.isNotEmpty()) item {
            Shelf("🎮 GAME ANDROID (${androidGames.size})", { goTab(2) }) {
                items(androidGames.take(20), key = { it.key }) { a -> ItemCard(a, vm, onItem, onLong) }
            }
        }
    }
}

@Composable
fun PlatformsTab(vm: MainVm, pfs: List<Platform>, openPlatform: (String) -> Unit, pickRoot: () -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Hint(
                if (pfs.isEmpty()) "Belum ada platform. Pasang emulator atau pilih folder ROM utama."
                else "Perbarui folder ROM utama untuk mendeteksi platform baru.",
                "📁 Pilih folder ROM utama", pickRoot
            )
        }
        items(pfs, key = { it.id }) { pf ->
            val em = vm.emuFor(pf.id)
            PlatformCard(pf, vm.games[pf.id]?.size ?: 0, em?.second?.let { vm.icons[it] }, em != null, Modifier.fillMaxWidth()) {
                openPlatform(pf.id)
            }
        }
    }
}

@Composable
fun ItemsGrid(
    games: List<Game>, apps: List<AppItem>, vm: MainVm, empty: String,
    onGame: (Game) -> Unit, onApp: (AppItem) -> Unit, onLong: (Item) -> Unit
) {
    if (games.isEmpty() && apps.isEmpty()) { CenterMsg(empty); return }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (games.isNotEmpty()) {
            if (apps.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("🕹️ GAME EMULATOR (${games.size})") }
            items(games, key = { it.key }) { g ->
                GameCard(g, Platforms.byId[g.platform], g.key in vm.favs, Modifier.fillMaxWidth(), { onGame(g) }, { onLong(g) })
            }
        }
        if (apps.isNotEmpty()) {
            if (games.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("📱 APLIKASI (${apps.size})") }
            items(apps, key = { it.key }) { a ->
                AppTile(a, vm.icons[a.pkg], a.key in vm.favs, Modifier.fillMaxWidth(), { onApp(a) }, { onLong(a) })
            }
        }
    }
}

@Composable
fun PlatformScreen(
    pf: Platform, vm: MainVm, onBack: () -> Unit, onGame: (Game) -> Unit,
    onLong: (Item) -> Unit, pickFolder: () -> Unit
) {
    var q by rememberSaveable(pf.id) { mutableStateOf("") }
    var mode by rememberSaveable(pf.id) { mutableStateOf(0) }
    var showCfg by remember { mutableStateOf(false) }
    val all = vm.games[pf.id] ?: emptyList()
    val em = vm.emuFor(pf.id)
    val list = remember(all, q, mode, vm.favs, vm.recentKeys) {
        val base = if (q.isBlank()) all else all.filter { it.title.contains(q.trim(), true) || it.base.contains(q.trim(), true) }
        when (mode) {
            1 -> base.filter { it.key in vm.favs }
            2 -> base.filter { it.key in vm.recentKeys }.sortedBy { vm.recentKeys.indexOf(it.key) }
            else -> base
        }
    }
    val c = Color(pf.color)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn("←") { vm.sfx.play(Sfx.TAP); onBack() }
            Column(Modifier.weight(1f)) {
                Text("${pf.emoji}  ${pf.name}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                Text(
                    "${all.size} game  •  " + (em?.first?.name ?: "⚠ belum ada emulator"),
                    color = if (em == null) Color(0xFFFFD54F) else c, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { showCfg = true }
                )
            }
            IconBtn("⚙️") { vm.sfx.play(Sfx.TAP); showCfg = true }
        }
        SearchField(q, "Cari di ${pf.name}…") { q = it }
        LazyRow(
            modifier = Modifier.padding(vertical = 6.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { NeonChip("Semua", mode == 0, c) { mode = 0 } }
            item { NeonChip("⭐ Favorit", mode == 1, c) { mode = 1 } }
            item { NeonChip("🕘 Terakhir", mode == 2, c) { mode = 2 } }
        }
        Box(Modifier.weight(1f)) {
            if (all.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Hint(
                        if (vm.cfg[pf.id]?.folder == null) "Folder ROM ${pf.name} belum dipilih."
                        else "Tidak ada ROM ${pf.exts.joinToString(", .", prefix = ".")} di folder ini.",
                        "📁 Pilih folder ${pf.name}"
                    ) { vm.pickTarget = pf.id; pickFolder() }
                }
            } else if (list.isEmpty()) {
                CenterMsg("Tidak ada game yang cocok.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(108.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(list, key = { it.key }) { g ->
                        GameCard(g, pf, g.key in vm.favs, Modifier.fillMaxWidth(), { onGame(g) }, { onLong(g) })
                    }
                }
            }
        }
    }
    if (showCfg) PlatformDialog(pf, vm, pickFolder) { showCfg = false }
}

@Composable
private fun Label(t: String) {
    Text(t, color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
}

@Composable
fun PlatformDialog(pf: Platform, vm: MainVm, pickFolder: () -> Unit, onDismiss: () -> Unit) {
    val c = vm.cfg[pf.id] ?: PfCfg()
    val inst = vm.installedEmus(pf.id)
    val cur = vm.emuFor(pf.id)
    var core by remember { mutableStateOf(c.core ?: pf.raCore ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Panel,
        title = { Text("⚙️ ${pf.name}", color = Color.White) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai", color = Cyan) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Label("FOLDER ROM")
                Text(prettyPath(c.folder), color = Color.White, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { vm.pickTarget = pf.id; onDismiss(); pickFolder() },
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Bg)
                ) { Text("📁 Pilih folder", fontWeight = FontWeight.Bold) }

                Label("EMULATOR")
                if (inst.isEmpty()) {
                    Text("Belum ada emulator terpasang untuk ${pf.name}.", color = Dim, fontSize = 13.sp)
                } else inst.forEach { (e, _) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.setEmu(pf.id, e.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = cur?.first?.id == e.id, onClick = { vm.setEmu(pf.id, e.id) })
                        Text(e.name, color = Color.White, fontSize = 14.sp)
                    }
                }
                if (cur?.first?.id == "retroarch") {
                    Label("CORE RETROARCH")
                    OutlinedTextField(
                        value = core, onValueChange = { core = it; vm.setCore(pf.id, it) }, singleLine = true,
                        placeholder = { Text("mis. mgba", color = Dim) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Cyan)
                    )
                    Text("Core harus sudah diunduh di RetroArch (Load Core → Download a Core).", color = Dim, fontSize = 11.sp)
                }

                Label("COVER")
                OutlinedButton(onClick = { vm.rescan(pf.id); onDismiss() }) { Text("🔄 Pindai ulang folder", color = Color.White) }
                if (pf.lr != null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { vm.downloadCovers(pf.id); onDismiss() }) { Text("🖼 Unduh cover (internet)", color = Color.White) }
                    Text("Cocok bila nama file ROM standar (No-Intro). Atau taruh gambar .png/.jpg bernama sama dengan ROM di folder ROM.", color = Dim, fontSize = 11.sp)
                }
            }
        }
    )
}
