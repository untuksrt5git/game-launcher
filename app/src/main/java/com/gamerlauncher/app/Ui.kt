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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun App(vm: MainVm, pickFolder: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val conf = LocalConfiguration.current
    val wide = conf.screenWidthDp >= 600 && conf.screenWidthDp > conf.screenHeightDp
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
    val openPlatform: (String) -> Unit = { vm.sfx.play(Sfx.SELECT); tab = 1; openPf = it; query = "" }
    val pickRoot = { vm.pickTarget = ROOT; pickFolder() }

    val content: @Composable () -> Unit = {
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

    CompositionLocalProvider(LocalWide provides wide) {
        Box(Modifier.fillMaxSize()) {
            Backdrop()
            if (wide) {
                Row(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Rail(
                        vm, pfs, tab, openPf,
                        { tab = it; openPf = null; query = "" },
                        { tab = 1; openPf = it; query = "" },
                        pickRoot, tapFx
                    )
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        if (!inPf) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CompactSearch(query, "Cari game, platform, emulator…", Modifier.weight(1f)) { query = it }
                                if (q.isNotEmpty()) Text(
                                    "  ${sGames.size + sApps.size} hasil", color = Dim, fontSize = 12.sp,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                        Box(Modifier.weight(1f)) { content() }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    Header(vm, pickRoot, tapFx)
                    if (!inPf) SearchField(query, "Cari game, platform, emulator…") { query = it }
                    if (!inPf && q.isEmpty()) {
                        val labels = listOf("🏠 Beranda", "🕹️ Platform", "🎮 Android", "⭐ Favorit", "🧰 Aplikasi")
                        LazyRow(
                            modifier = Modifier.padding(vertical = 6.dp),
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
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    Box(Modifier.weight(1f)) { content() }
                }
            }

            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                vm.scan?.let { ScanBar(it) }
                vm.status?.let { st ->
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(Panel)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { Text(st, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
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
}

/** Sidebar mode landscape: navigasi + daftar platform (seperti Daijisho). */
@Composable
fun Rail(
    vm: MainVm, pfs: List<Platform>, tab: Int, openPf: String?,
    onTab: (Int) -> Unit, onPf: (String) -> Unit, pickRoot: () -> Unit, tapFx: () -> Unit
) {
    val lvl = 1 + vm.total / 5
    Column(Modifier.width(196.dp).fillMaxHeight().background(Color(0x990A0B14)).padding(top = 10.dp)) {
        Column(Modifier.padding(horizontal = 14.dp)) {
            Text(
                "GAMER LAUNCHER",
                style = TextStyle(
                    brush = Brush.horizontalGradient(listOf(Cyan, Magenta)),
                    fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp
                )
            )
            Text("LV $lvl  •  ${vm.total}x main", color = Dim, fontSize = 10.sp)
            LinearProgressIndicator(
                progress = { (vm.total % 5) / 5f },
                modifier = Modifier.fillMaxWidth().padding(top = 5.dp).height(4.dp).clip(RoundedCornerShape(50)),
                color = Lime, trackColor = Color(0x22FFFFFF)
            )
        }
        LazyColumn(
            Modifier.weight(1f).padding(top = 8.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item { RailItem("🏠", "Beranda", tab == 0, null) { tapFx(); onTab(0) } }
            item { RailLabel("PLATFORM") { tapFx(); onTab(1) } }
            items(pfs, key = { it.id }) { pf ->
                RailItem(pf.emoji, pf.name, tab == 1 && openPf == pf.id, (vm.games[pf.id]?.size ?: 0).toString()) {
                    tapFx(); onPf(pf.id)
                }
            }
            item { RailLabel("LAINNYA", null) }
            item { RailItem("🎮", "Game Android", tab == 2, null) { tapFx(); onTab(2) } }
            item { RailItem("⭐", "Favorit", tab == 3, null) { tapFx(); onTab(3) } }
            item { RailItem("🧰", "Aplikasi", tab == 4, null) { tapFx(); onTab(4) } }
        }
        Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
            IconBtn("📁") { tapFx(); pickRoot() }
            IconBtn(if (vm.soundOn) "🔊" else "🔇") { vm.toggleSound() }
        }
    }
}

@Composable
private fun RailLabel(text: String, onClick: (() -> Unit)? = null) {
    Text(
        text, color = Dim, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp,
        modifier = Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 10.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun RailItem(emoji: String, label: String, selected: Boolean, count: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (selected) Cyan.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            label, Modifier.weight(1f), color = if (selected) Cyan else Color.White, fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (count != null) Text(count, color = Dim, fontSize = 11.sp)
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
                    PlatformCard(pf, vm.games[pf.id]?.size ?: 0, em?.second?.let { vm.icons[it] }, em != null, Modifier.width(if (LocalWide.current) 136.dp else 150.dp)) {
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
        columns = GridCells.Adaptive(if (LocalWide.current) 92.dp else 104.dp),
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
    val wide = LocalWide.current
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
    val sub = "${all.size} game  •  " + (em?.first?.name ?: "⚠ belum ada emulator")
    val subColor = if (em == null) Color(0xFFFFD54F) else c

    Column(Modifier.fillMaxSize()) {
        if (wide) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text("${pf.emoji}  ${pf.name}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1)
                    Text(sub, color = subColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.clickable { showCfg = true })
                }
                CompactSearch(q, "Cari di ${pf.name}…", Modifier.weight(1f)) { q = it }
                NeonChip("Semua", mode == 0, c) { mode = 0 }
                NeonChip("⭐ Favorit", mode == 1, c) { mode = 1 }
                NeonChip("🕘 Terakhir", mode == 2, c) { mode = 2 }
                IconBtn("⚙️") { vm.sfx.play(Sfx.TAP); showCfg = true }
            }
        } else {
            Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBtn("←") { vm.sfx.play(Sfx.TAP); onBack() }
                Column(Modifier.weight(1f)) {
                    Text("${pf.emoji}  ${pf.name}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Text(sub, color = subColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { showCfg = true })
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
        }
        Box(Modifier.weight(1f)) {
            if (all.isEmpty() && vm.scan != null) {
                CenterMsg("🔍 Memindai folder ROM…")
            } else if (all.isEmpty()) {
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
                    columns = GridCells.Adaptive(if (wide) 96.dp else 108.dp),
                    contentPadding = PaddingValues(if (wide) 12.dp else 16.dp),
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
