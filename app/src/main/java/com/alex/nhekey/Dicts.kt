package com.alex.nhekey
import android.content.Context
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import org.tukaani.xz.XZInputStream

/** English ships inside the APK; other dictionaries are fetched once from the "dict" release. */
object Dicts {
  private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
  private val busy = ConcurrentHashMap.newKeySet<String>()
  private val retryAt = ConcurrentHashMap<String, Long>()
  private val romanized = setOf("hi", "bn", "ta")

  private fun local(ctx: Context, file: String) = File(ctx.filesDir, "dict/$file")
  fun has(ctx: Context, file: String) = file in ctx.assets.list("").orEmpty() || local(ctx, file).exists()
  fun open(ctx: Context, file: String): InputStream =
    local(ctx, file).let { if (it.exists()) it.inputStream() else ctx.assets.open(file) }

  /** Downloads whatever [langs] still lack, silently. [done] runs on a background thread. */
  fun fetch(ctx: Context, langs: List<String>, done: (String) -> Unit = {}) {
    val app = ctx.applicationContext
    for (l in langs) for (file in listOfNotNull("$l.xz", "${l}_roman.xz".takeIf { l in romanized })) {
      if (has(app, file) || System.currentTimeMillis() < (retryAt[file] ?: 0L) || !busy.add(file)) continue
      worker.execute {
        try { download(app, file); done(l) }
        catch (e: Exception) {
          // 404: this language has no dictionary. Anything else (offline...): try again in a minute.
          retryAt[file] = if (e is java.io.FileNotFoundException) Long.MAX_VALUE else System.currentTimeMillis() + 60_000
        }
        finally { busy.remove(file) }
      }
    }
  }

  private fun download(ctx: Context, file: String) {
    val out = local(ctx, file)
    out.parentFile?.mkdirs()
    val part = File(out.path + ".part")
    val http = URL(ctx.getString(R.string.dict_url) + file).openConnection() as HttpURLConnection
    http.connectTimeout = 15_000; http.readTimeout = 30_000
    try {
      http.inputStream.use { i -> part.outputStream().use { i.copyTo(it) } }
      // Unpack once: a truncated or damaged file fails its xz checksum here, not while typing.
      XZInputStream(part.inputStream()).use { val b = ByteArray(65536); while (it.read(b) >= 0) {} }
      check(part.renameTo(out))
    } finally { http.disconnect(); part.delete() }
  }
}
