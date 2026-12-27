package com.alex.nhekey
import android.content.Context
import java.util.zip.GZIPInputStream
import kotlin.math.ln

class Word(val freq: Int, val next: List<String>, val bare: String)

/** Wikipedia unigram/bigram data plus silent on-device learning. */
class Dict(private val ctx: Context) {
  private val COMMON = "tôi bạn anh em mình không được là có và của cho này đó đi làm gì thì mà rồi cũng như với ở ra vào lại đã đang sẽ rất nhé nha ạ ơi".split(" ").toSet()
  private val prefs = ctx.getSharedPreferences("habit", 0)
  private val cache = java.util.concurrent.ConcurrentHashMap<String, Map<String, Word>>()
  fun words(lang: String) = cache.computeIfAbsent(lang) {
    HashMap<String, Word>(40000).also { m ->
      GZIPInputStream(ctx.assets.open("$lang.bin")).bufferedReader().forEachLine {
        val p = it.split('\t')
        m[p[0]] = Word(p[1].toInt(), p[2].split(' ').filter(String::isNotEmpty), Telex.bare(p[0]))
      }
    }
  }
  private fun count(l: String, w: String) = prefs.getInt("u:$l:$w", 0)
  private fun habit(l: String, p: String, w: String) = prefs.getInt("b:$l:$p $w", 0)
  private val learned = java.util.concurrent.ConcurrentHashMap<String, List<String>>()
  private fun mine(l: String) = learned.computeIfAbsent(l) {
    prefs.all.keys.filter { it.startsWith("u:$l:") }.map { it.substring(3 + l.length) }.filter { count(l, it) >= 3 }
  }

  /** Judge an unknown token: only plausible words are ever counted. */
  private fun plausible(l: String, w: String) = w.length in 2..15 && w.all(Char::isLetter) &&
    !Regex("(.)\\1\\1").containsMatchIn(w) &&
    if (l == "vi") Telex.valid(w)
    else w.any { it in "aeiouy" } && !Regex("[^aeiouy]{5}").containsMatchIn(w)

  fun learn(l: String, prev: String, word: String, delta: Int = 1) {
    val w = word.lowercase()
    if (w !in words(l) && !plausible(l, w)) return
    prefs.edit().putInt("u:$l:$w", maxOf(0, count(l, w) + delta))
      .putInt("b:$l:${prev.lowercase()} $w", maxOf(0, habit(l, prev.lowercase(), w) + delta)).apply()
    learned.remove(l)
  }

  fun suggest(l: String, prev: String, prefix: String): List<String> {
    val d = words(l); val p = prev.lowercase(); val q = prefix.lowercase()
    val next = d[p]?.next ?: emptyList()
    val plain = Telex.bare(q) == q
    fun score(w: String): Double {
      val i = next.indexOf(w)
      return ln(1.0 + (d[w]?.freq ?: 0)) + (if (i >= 0) 12 - i else 0) + 4 * habit(l, p, w) + count(l, w)
    }
    val pool = if (q.isEmpty()) next + mine(l).filter { habit(l, p, it) > 0 }
      else d.entries.filter { if (plain) it.value.bare.startsWith(q) else it.key.startsWith(q) }.map { it.key } +
        mine(l).filter { Telex.bare(it).startsWith(Telex.bare(q)) }
    val best = ArrayList<Pair<String, Double>>(4)
    for (w in pool.toHashSet()) {
      val v = score(w)
      if (best.size == 3 && v <= best[2].second) continue
      var i = 0; while (i < best.size && best[i].second >= v) i++
      best.add(i, w to v); if (best.size > 3) best.removeAt(3)
    }
    return best.map { it.first }
  }

  /** Swipe decoding: compare the finger path with each word's ideal key path. */
  fun swipe(l: String, prev: String, path: List<Pair<Float, Float>>, key: Map<Char, Pair<Float, Float>>, unit: Float): List<String> {
    val a = resample(path); val next = words(l)[prev.lowercase()]?.next ?: emptyList()
    fun near(c: Char, p: Pair<Float, Float>) = key[c]?.let { dist(it, p) < unit * 1.3f } == true
    return words(l).entries.asSequence()
      .filter { val s = it.value.bare; s.length > 1 && near(s.first(), path.first()) && near(s.last(), path.last()) }
      .map { e ->
        val b = resample(e.value.bare.mapNotNull { key[it] })
        var err = 0f; for (i in a.indices) err += dist(a[i], b[i])
        e.key to (err / a.size / unit * 8 - ln(1.0 + e.value.freq) * .35 - (if (e.key in next) 1.5 else 0.0) -
          (if (e.key in COMMON) 5.0 else 0.0) - ln(1.0 + count(l, e.key)))
      }.sortedBy { it.second }.take(3).map { it.first }.toList()
  }
  private fun dist(a: Pair<Float, Float>, b: Pair<Float, Float>) = kotlin.math.hypot(a.first - b.first, a.second - b.second)
  private fun resample(p: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
    val len = p.zipWithNext { x, y -> dist(x, y) }
    val total = len.sum(); var seg = 0; var done = 0f
    return List(32) { i ->
      val t = total * i / 31
      while (seg < len.size - 1 && done + len[seg] < t) done += len[seg++]
      if (len.isEmpty()) p[0] else {
        val r = if (len[seg] == 0f) 0f else ((t - done) / len[seg]).coerceIn(0f, 1f)
        p[seg].first + (p[seg + 1].first - p[seg].first) * r to p[seg].second + (p[seg + 1].second - p[seg].second) * r
      }
    }
  }
}
