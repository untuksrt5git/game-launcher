package com.gamerlauncher.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val LocalWide = compositionLocalOf { false }

@Composable
fun rememberCover(src: String?): ImageBitmap? {
    val ctx = LocalContext.current
    var bmp by remember(src) { mutableStateOf(Covers.peek(src)) }
    LaunchedEffect(src) {
        if (src != null && bmp == null) bmp = withContext(Dispatchers.IO) { Covers.load(ctx, src) }
    }
    return bmp
}

@Composable
fun Backdrop() {
    val t = rememberInfiniteTransition(label = "bg")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Bg)
        drawRect(
            Brush.radialGradient(
                listOf(Purple.copy(alpha = 0.38f), Color.Transparent),
                center = Offset(size.width * (0.15f + 0.7f * a), size.height * 0.12f), radius = size.width * 0.9f
            )
        )
        drawRect(
            Brush.radialGradient(
                listOf(Magenta.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(size.width * (0.9f - 0.7f * a), size.height * 0.85f), radius = size.width * 0.8f
            )
        )
    }
}

@Composable
fun Header(vm: MainVm, pickRoot: () -> Unit, tapFx: () -> Unit) {
    val lvl = 1 + vm.total / 5
    Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "GAMER LAUNCHER",
                    style = TextStyle(
                        brush = Brush.horizontalGradient(listOf(Cyan, Magenta)),
                        fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp
                    )
                )
                Text("LV $lvl  •  ${vm.total}x main", color = Dim, fontSize = 11.sp)
            }
            IconBtn("📁") { tapFx(); pickRoot() }
            IconBtn(if (vm.soundOn) "🔊" else "🔇") { vm.toggleSound() }
        }
        LinearProgressIndicator(
            progress = { (vm.total % 5) / 5f },
            modifier = Modifier.fillMaxWidth().padding(end = 8.dp, top = 6.dp).height(5.dp).clip(RoundedCornerShape(50)),
            color = Lime, trackColor = Color(0x22FFFFFF)
        )
    }
}

@Composable
fun IconBtn(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 20.sp) }
}

@Composable
fun SearchField(value: String, hint: String, onChange: (String) -> Unit) {
    CompactSearch(value, hint, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), onChange)
}

@Composable
fun CompactSearch(value: String, hint: String, modifier: Modifier, onChange: (String) -> Unit) {
    Row(
        modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(Panel)
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🔍", fontSize = 13.sp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = Dim, fontSize = 13.sp, maxLines = 1)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = SolidColor(Cyan), modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) Text("✕", color = Color.White, fontSize = 13.sp, modifier = Modifier.clickable { onChange("") }.padding(start = 8.dp))
    }
}

@Composable
fun NeonChip(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.clip(shape)
            .background(if (selected) color.copy(alpha = 0.92f) else Panel)
            .border(1.dp, color.copy(alpha = if (selected) 1f else 0.4f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, color = if (selected) Bg else Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 1.5.sp)
}

@Composable
fun CenterMsg(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
        Text(text, color = Dim, textAlign = TextAlign.Center, fontSize = 14.sp)
    }
}

@Composable
fun Hint(text: String, button: String?, onButton: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Panel).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp)).padding(16.dp)
    ) {
        Text(text, color = Color.White, fontSize = 13.sp)
        if (button != null) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onButton, colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Bg)) {
                Text(button, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun Shelf(title: String, onMore: (() -> Unit)?, content: LazyListScope.() -> Unit) {
    Column {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionTitle(title) }
            if (onMore != null) TextButton(onClick = onMore) { Text("Lihat semua ›", color = Cyan, fontSize = 12.sp) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            content()
        }
    }
}

@Composable
private fun pressScale(src: MutableInteractionSource): Float {
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.45f), label = "press")
    return s
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GameCard(g: Game, pf: Platform?, fav: Boolean, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val scale = pressScale(src)
    val c = Color(pf?.color ?: COLOR_GAME)
    val cover = rememberCover(g.cover)
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.aspectRatio(0.75f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Panel)
            .border(1.dp, Brush.linearGradient(listOf(c, c.copy(alpha = 0.15f))), shape)
            .combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = onLong)
    ) {
        if (cover != null) {
            Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(
                Modifier.fillMaxSize().background(Brush.linearGradient(listOf(c.copy(alpha = 0.6f), Panel))),
                contentAlignment = Alignment.Center
            ) {
                Text(pf?.emoji ?: "🎮", fontSize = 40.sp)
            }
        }
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF00A0B14))))
                .padding(start = 8.dp, end = 8.dp, top = 22.dp, bottom = 8.dp)
        ) {
            Text(
                g.title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 13.sp
            )
        }
        if (fav) Text("⭐", fontSize = 13.sp, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(a: AppItem, icon: ImageBitmap?, fav: Boolean, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val scale = pressScale(src)
    val c = Color(a.color)
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.copy(alpha = 0.22f), Panel)))
            .border(1.dp, Brush.linearGradient(listOf(c, c.copy(alpha = 0.15f))), shape)
            .combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = onLong)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            if (icon != null) {
                Image(icon, null, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
            } else {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(c.copy(alpha = 0.3f)), Alignment.Center) {
                    Text(a.title.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
                }
            }
            if (fav) Text("⭐", fontSize = 12.sp, modifier = Modifier.align(Alignment.TopEnd))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            a.title, color = Color.White, fontSize = 12.sp, maxLines = 2, minLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
        )
        Text(
            when (a.kind) { Kind.EMULATOR -> "Emulator"; Kind.GAME -> "Game"; Kind.OTHER -> "App" },
            color = c, fontSize = 10.sp, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ItemCard(item: Item, vm: MainVm, onItem: (Item) -> Unit, onLong: (Item) -> Unit) {
    when (item) {
        is Game -> GameCard(item, Platforms.byId[item.platform], item.key in vm.favs, Modifier.width(if (LocalWide.current) 100.dp else 112.dp), { onItem(item) }, { onLong(item) })
        is AppItem -> AppTile(item, vm.icons[item.pkg], item.key in vm.favs, Modifier.width(if (LocalWide.current) 92.dp else 104.dp), { onItem(item) }, { onLong(item) })
    }
}

@Composable
fun PlatformCard(pf: Platform, count: Int, emuIcon: ImageBitmap?, hasEmu: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val scale = pressScale(src)
    val c = Color(pf.color)
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.height(if (LocalWide.current) 88.dp else 112.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.copy(alpha = 0.8f), c.copy(alpha = 0.12f), Panel)))
            .border(1.dp, Brush.linearGradient(listOf(c, c.copy(alpha = 0.2f))), shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
    ) {
        Text(pf.emoji, fontSize = if (LocalWide.current) 44.sp else 58.sp, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp).alpha(0.35f))
        Column(Modifier.align(Alignment.CenterStart).padding(14.dp)) {
            Text(pf.name, color = Color.White, fontWeight = FontWeight.Black, fontSize = if (LocalWide.current) 14.sp else 16.sp, maxLines = 2, lineHeight = 18.sp)
            Spacer(Modifier.height(2.dp))
            Text("$count game", color = Color(0xCCFFFFFF), fontSize = 11.sp)
        }
        Box(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            if (emuIcon != null) Image(emuIcon, null, Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)))
            else if (!hasEmu) Text("⚠ pilih emulator", color = Color(0xFFFFD54F), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun Hero(item: Item, vm: MainVm, onPlay: () -> Unit) {
    val (sub, color, cover, icon) = when (item) {
        is Game -> {
            val pf = Platforms.byId[item.platform]
            Quad(pf?.name ?: "Game", pf?.color ?: COLOR_GAME, item.cover, vm.emuFor(item.platform)?.second?.let { vm.icons[it] })
        }
        is AppItem -> Quad(
            when (item.kind) { Kind.EMULATOR -> "Emulator"; Kind.GAME -> "Game Android"; Kind.OTHER -> "Aplikasi" },
            item.color, null, vm.icons[item.pkg]
        )
    }
    val c = Color(color)
    val img = rememberCover(cover)
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(c.copy(alpha = 0.55f), Panel)))
            .border(1.dp, Brush.linearGradient(listOf(c, Color.Transparent)), shape)
            .clickable(onClick = onPlay).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("LANJUTKAN BERMAIN", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            Text(item.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 23.sp)
            Text(sub, color = Color(0xCCFFFFFF), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Cyan).padding(horizontal = 20.dp, vertical = 8.dp)
            ) { Text("▶  MAIN", color = Bg, fontWeight = FontWeight.Black, fontSize = 13.sp) }
        }
        Spacer(Modifier.width(12.dp))
        if (img != null) {
            Image(img, null, Modifier.width(96.dp).aspectRatio(0.75f).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        } else if (icon != null) {
            Image(icon, null, Modifier.size(84.dp).clip(RoundedCornerShape(18.dp)))
        }
    }
}

private data class Quad(val a: String, val b: Long, val c: String?, val d: ImageBitmap?)

@Composable
fun LaunchOverlay(info: LaunchInfo, vm: MainVm) {
    val t = rememberInfiniteTransition(label = "p")
    val s by t.animateFloat(0.94f, 1.1f, infiniteRepeatable(tween(350), RepeatMode.Reverse), label = "s")
    val cover = rememberCover(info.cover)
    val icon = info.pkg?.let { vm.icons[it] }
    Box(
        Modifier.fillMaxSize().background(Color(0xEB0A0B14)).pointerInput(Unit) {},
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (cover != null) {
                Image(cover, null, Modifier.height(190.dp).aspectRatio(0.75f).graphicsLayer { scaleX = s; scaleY = s }.clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
            } else if (icon != null) {
                Image(icon, null, Modifier.size(96.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(RoundedCornerShape(22.dp)))
            }
            Spacer(Modifier.height(20.dp))
            Text("PRESS START", color = Cyan, fontWeight = FontWeight.Black, fontSize = 20.sp, letterSpacing = 5.sp)
            Spacer(Modifier.height(6.dp))
            Text(info.title, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(horizontal = 32.dp))
            Text(info.sub, color = Color(info.color), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(Modifier.width(200.dp).clip(RoundedCornerShape(50)), color = Magenta, trackColor = Color(0x22FFFFFF))
        }
    }
}

@Composable
fun MenuItem(text: String, onClick: () -> Unit) {
    Text(text, color = Color.White, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp))
}

@Composable
fun MenuDialog(item: Item, vm: MainVm, onDismiss: () -> Unit) {
    val fav = item.key in vm.favs
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Panel,
        title = { Text(item.title, color = Color.White, maxLines = 2) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Cyan) } },
        text = {
            Column {
                MenuItem(if (fav) "★ Hapus dari Favorit" else "☆ Tambah ke Favorit") { vm.toggleFav(item.key); onDismiss() }
                if (item is AppItem) {
                    MenuItem("🕹️ Tandai sebagai Emulator") { vm.setKind(item.pkg, Kind.EMULATOR); onDismiss() }
                    MenuItem("🎮 Tandai sebagai Game") { vm.setKind(item.pkg, Kind.GAME); onDismiss() }
                    MenuItem("📱 Tandai sebagai Aplikasi biasa") { vm.setKind(item.pkg, Kind.OTHER); onDismiss() }
                    MenuItem("↺ Deteksi otomatis") { vm.setKind(item.pkg, null); onDismiss() }
                }
            }
        }
    )
}

@Composable
fun ScanBar(p: ScanProgress, modifier: Modifier = Modifier) {
    val frac by animateFloatAsState(if (p.total > 1) (p.step + 0.5f) / p.total else 0f, label = "scan")
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth(0.9f).widthIn(max = 380.dp).clip(shape).background(Panel)
            .border(1.dp, Brush.linearGradient(listOf(Cyan, Magenta)), shape).padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔍", fontSize = 14.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                "Memindai ${p.label}" + if (p.total > 1) "  (${p.step + 1}/${p.total})" else "",
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (p.files > 0 || p.games > 0) {
            Text("${p.files} file diperiksa  •  ${p.games} game ditemukan", color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.height(8.dp))
        val bar = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50))
        if (p.total > 1) LinearProgressIndicator(progress = { frac }, modifier = bar, color = Lime, trackColor = Color(0x22FFFFFF))
        else LinearProgressIndicator(modifier = bar, color = Lime, trackColor = Color(0x22FFFFFF))
    }
}
