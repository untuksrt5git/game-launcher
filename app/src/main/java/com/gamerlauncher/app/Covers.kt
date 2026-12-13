package com.gamerlauncher.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

object Covers {
    private val cache = LruCache<String, ImageBitmap>(80)

    fun peek(src: String?): ImageBitmap? = if (src == null) null else cache.get(src)

    /** Ganti karakter terlarang sesuai aturan penamaan thumbnail Libretro. */
    fun safe(name: String) = name.replace(Regex("[&*/:`<>?\\\\|\"]"), "_")

    fun load(ctx: Context, src: String): ImageBitmap? {
        cache.get(src)?.let { return it }
        val bmp = try { decode(ctx, src) } catch (_: Throwable) { null } ?: return null
        val ib = bmp.asImageBitmap()
        cache.put(src, ib)
        return ib
    }

    private fun open(ctx: Context, src: String): InputStream? =
        if (src.startsWith("/")) FileInputStream(src) else ctx.contentResolver.openInputStream(Uri.parse(src))

    private fun decode(ctx: Context, src: String): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(ctx, src)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (o.outWidth / s > 360 || o.outHeight / s > 480) s *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = s }
        return open(ctx, src)?.use { BitmapFactory.decodeStream(it, null, o2) }
    }

    /** Unduh cover dari thumbnails.libretro.com (nama file ROM harus cocok dengan nama No-Intro). */
    suspend fun download(ctx: Context, pf: Platform, games: List<Game>, onProgress: (Int, Int) -> Unit): Int {
        val lr = pf.lr ?: return 0
        val dir = File(ctx.filesDir, "covers/${pf.id}").apply { mkdirs() }
        val todo = games.filter { it.cover == null }
        val done = AtomicInteger(0)
        val ok = AtomicInteger(0)
        val sem = Semaphore(4)
        coroutineScope {
            todo.map { g ->
                async(Dispatchers.IO) {
                    sem.withPermit {
                        if (fetch(lr, g.base, File(dir, safe(g.base) + ".png"))) ok.incrementAndGet()
                        onProgress(done.incrementAndGet(), todo.size)
                    }
                }
            }.awaitAll()
        }
        return ok.get()
    }

    private fun fetch(lr: String, base: String, out: File): Boolean {
        for (kind in listOf("Named_Boxarts", "Named_Titles")) {
            val url = "https://thumbnails.libretro.com/${Uri.encode(lr)}/$kind/${Uri.encode(safe(base))}.png"
            var c: HttpURLConnection? = null
            try {
                c = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000; readTimeout = 12000
                }
                if (c.responseCode == 200) {
                    val tmp = File(out.parentFile, out.name + ".tmp")
                    c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                    return tmp.renameTo(out)
                }
            } catch (_: Exception) {
            } finally { c?.disconnect() }
        }
        return false
    }
}
