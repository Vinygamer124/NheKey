package com.alex.nhekey

import android.content.Context
import org.tukaani.xz.XZInputStream
import kotlin.math.hypot

/** A candidate and how much of the typed code it stands for. */
class Cand(val text: String, val used: Int)

/** Composing and candidate lookup for Korean, Japanese and Chinese. */
object Cjk {
  val LANGS = setOf("ko", "ja", "zh-hans", "zh-hant")

  // ---------- Korean ----------
  private const val LEADS = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"
  private const val VOWELS = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ"
  private const val TAILS = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ"
  private fun pairs(s: String) = s.split(' ').associate { it.substring(0, 2) to it[2] }
  private val JOIN_V = pairs("ㅗㅏㅘ ㅗㅐㅙ ㅗㅣㅚ ㅜㅓㅝ ㅜㅔㅞ ㅜㅣㅟ ㅡㅣㅢ")
  private val JOIN_T = pairs("ㄱㅅㄳ ㄴㅈㄵ ㄴㅎㄶ ㄹㄱㄺ ㄹㅁㄻ ㄹㅂㄼ ㄹㅅㄽ ㄹㅌㄾ ㄹㅍㄿ ㄹㅎㅀ ㅂㅅㅄ")

  /** The single jamo a Korean word is typed with; compound vowels and tails are split. */
  fun jamo(s: String): String {
    val out = StringBuilder()
    fun add(c: Char) {
      val pair = JOIN_V.entries.firstOrNull { it.value == c }?.key ?: JOIN_T.entries.firstOrNull { it.value == c }?.key
      if (pair != null) pair.forEach(::add) else out.append(c)
    }
    for (c in s) if (c in '\uAC00'..'\uD7A3') {
      val n = c - '\uAC00'
      add(LEADS[n / 588]); add(VOWELS[n % 588 / 28]); if (n % 28 > 0) add(TAILS[n % 28])
    } else add(c)
    return out.toString()
  }

  /** Builds syllable blocks from single jamo. */
  fun hangul(jamo: String): String {
    val out = StringBuilder(); var l = -1; var v = -1; var t = 0
    fun flush() {
      if (l >= 0 && v >= 0) out.append((0xAC00 + (l * 21 + v) * 28 + t).toChar())
      else if (l >= 0) out.append(LEADS[l]) else if (v >= 0) out.append(VOWELS[v])
      l = -1; v = -1; t = 0
    }
    for (c in jamo) {
      val vi = VOWELS.indexOf(c); val li = LEADS.indexOf(c)
      if (vi >= 0) {
        val joined = if (v >= 0 && t == 0) JOIN_V["${VOWELS[v]}$c"] else null
        if (joined != null) v = VOWELS.indexOf(joined)
        else if (t > 0) { // the last consonant moves on to this vowel
          val tail = TAILS[t]
          val split = JOIN_T.entries.firstOrNull { it.value == tail }?.key
          val next = split?.get(1) ?: tail
          t = if (split != null) TAILS.indexOf(split[0]) else 0
          flush(); l = LEADS.indexOf(next); v = vi
        } else if (v >= 0) { flush(); v = vi } else v = vi
      } else if (li >= 0) {
        val joined = if (t > 0) JOIN_T["${TAILS[t]}$c"] else null
        if (joined != null) t = TAILS.indexOf(joined)
        else if (l >= 0 && v >= 0 && t == 0 && TAILS.indexOf(c) > 0) t = TAILS.indexOf(c)
        else { flush(); l = li }
      } else { flush(); out.append(c) }
    }
    flush(); return out.toString()
  }

  /** 단모음: pressing a key twice gives the y-vowel or the tense consonant. */
  private fun danmoeum(raw: String): String {
    val from = "ㅏㅓㅗㅜㅐㅔㄱㄷㅂㅅㅈ"; val to = "ㅑㅕㅛㅠㅒㅖㄲㄸㅃㅆㅉ"
    val out = StringBuilder(); var last = ' '
    for (c in raw) {
      if (c == last && c in from) { out.setCharAt(out.length - 1, to[from.indexOf(c)]); last = ' ' }
      else { out.append(c); last = c }
    }
    return out.toString()
  }

  private val CYCLES = mapOf('ㄱ' to "ㄱㅋㄲ", 'ㄴ' to "ㄴㄹ", 'ㄷ' to "ㄷㅌㄸ", 'ㅂ' to "ㅂㅍㅃ", 'ㅅ' to "ㅅㅎㅆ", 'ㅈ' to "ㅈㅊㅉ", 'ㅇ' to "ㅇㅁ")
  private val STROKES = pairs("ㅣㆍㅏ ㅏㆍㅑ ㆍㅣㅓ ᆢㅣㅕ ㆍㅡㅗ ᆢㅡㅛ ㅡㆍㅜ ㅜㆍㅠ ㅏㅣㅐ ㅓㅣㅔ ㅑㅣㅒ ㅕㅣㅖ ㅗㅣㅚ ㅚㆍㅘ ㅘㅣㅙ ㅜㅣㅟ ㅠㅣㅝ ㅝㅣㅞ ㅡㅣㅢ ㆍㆍᆢ")

  /** 천지인: consonant keys cycle and vowels are drawn from ㅣ ㆍ ㅡ. '|' ends a cycle. */
  private fun cheonjiin(raw: String): String {
    val out = StringBuilder(); var key = ' '; var turn = 0
    for (c in raw) {
      val cycle = CYCLES[c]
      if (cycle != null) {
        if (c == key) { turn++; out.setCharAt(out.length - 1, cycle[turn % cycle.length]) }
        else { turn = 0; out.append(cycle[0]); key = c }
        continue
      }
      key = ' '
      if (c == '|') continue
      val joined = if (out.isNotEmpty()) STROKES["${out.last()}$c"] else null
      if (joined != null) out.setCharAt(out.length - 1, joined) else out.append(c)
    }
    return out.toString()
  }

  // ---------- Japanese ----------
  private val ROMAJI: Map<String, String> = HashMap<String, String>().also { m ->
    fun add(heads: String, kana: String) = heads.split(' ').zip(kana.split(' ')).forEach { (r, k) -> m[r] = k }
    add("a i u e o", "あ い う え お")
    for ((c, row) in listOf("k" to "かきくけこ", "s" to "さしすせそ", "t" to "たちつてと", "n" to "なにぬねの", "h" to "はひふへほ",
      "m" to "まみむめも", "r" to "らりるれろ", "g" to "がぎぐげご", "z" to "ざじずぜぞ", "d" to "だぢづでど", "b" to "ばびぶべぼ", "p" to "ぱぴぷぺぽ")) {
      "aiueo".forEachIndexed { i, v -> m["$c$v"] = row[i].toString() }
      for ((v, small) in listOf("a" to "ゃ", "u" to "ゅ", "o" to "ょ")) m["${c}y$v"] = "${row[1]}$small"
    }
    add("ya yu yo wa wo nn", "や ゆ よ わ を ん")
    add("shi chi tsu fu ji", "し ち つ ふ じ")
    add("sha shu sho she cha chu cho che ja ju jo je", "しゃ しゅ しょ しぇ ちゃ ちゅ ちょ ちぇ じゃ じゅ じょ じぇ")
    add("fa fi fe fo -", "ふぁ ふぃ ふぇ ふぉ ー")
    add("xa xi xu xe xo xtsu xya xyu xyo", "ぁ ぃ ぅ ぇ ぉ っ ゃ ゅ ょ")
  }

  fun kana(raw: String): String {
    val s = raw.lowercase(); val out = StringBuilder(); var i = 0
    while (i < s.length) {
      val n = (4 downTo 1).firstOrNull { i + it <= s.length && s.substring(i, i + it) in ROMAJI }
      val c = s[i]; val next = s.getOrNull(i + 1)
      if (c == 'n' && next == 'n') { out.append('ん'); i += if (s.getOrNull(i + 2)?.let { it in "aiueoy" } == true) 1 else 2 }
      else if (n != null) { out.append(ROMAJI[s.substring(i, i + n)]); i += n }
      else if (next == c && c !in "aiueon") { out.append('っ'); i++ }
      else if (c == 'n' && next != null && next !in "aiueoy") { out.append('ん'); i++ }
      else { out.append(c); i++ }
    }
    return out.toString()
  }

  private val VARIANTS = "あぁ いぃ うぅゔ えぇ おぉ かが きぎ くぐ けげ こご さざ しじ すず せぜ そぞ ただ ちぢ つっづ てで とど はばぱ ひびぴ ふぶぷ へべぺ ほぼぽ やゃ ゆゅ よょ わゎ".split(' ')

  /** The ゛ key: step the last kana through its voiced and small forms. */
  fun vary(raw: String): String {
    val c = raw.lastOrNull() ?: return raw
    val group = VARIANTS.firstOrNull { c in it } ?: return raw
    return raw.dropLast(1) + group[(group.indexOf(c) + 1) % group.length]
  }

  // ---------- Chinese ----------
  private const val CANGJIE = "日月金木水火土竹戈十大中一弓人心手口尸廿山女田難卜重" // a to z
  private const val PEN = "一丨丿丶乙" // h s p n z

  /** What the text field shows while composing. */
  fun preedit(layout: String, raw: String): String = when (layout) {
    "두벌식 (2-set)" -> hangul(raw)
    "단모음" -> hangul(danmoeum(raw))
    "천지인" -> hangul(cheonjiin(raw))
    "QWERTY Romaji" -> kana(raw)
    "Cangjie" -> raw.map { if (it in 'a'..'z') CANGJIE[it - 'a'] else it }.joinToString("")
    else -> raw
  }

  // ---------- Tables ----------
  private class Table(val codes: Array<String>, val values: Array<String>) {
    fun at(code: String) = codes.binarySearch(code)
    fun exact(code: String) = at(code).let { if (it >= 0) values[it].split(' ') else emptyList() }
    /** Best entries of longer codes that start with [code]. */
    fun longer(code: String): List<String> {
      var i = at(code).let { if (it >= 0) it + 1 else -it - 1 }
      val out = ArrayList<String>()
      while (i < codes.size && codes[i].startsWith(code) && out.size < 20) out.add(values[i++].substringBefore(' '))
      return out
    }
  }
  private val tables = java.util.concurrent.ConcurrentHashMap<String, Table>()

  private fun lines(ctx: Context, name: String): List<String> =
    if ("cjk_$name.xz" !in ctx.assets.list("").orEmpty()) emptyList()
    else XZInputStream(ctx.assets.open("cjk_$name.xz")).bufferedReader().readLines()

  private fun table(ctx: Context, name: String) = tables.computeIfAbsent(name) {
    val all = lines(ctx, it)
    Table(Array(all.size) { i -> all[i].substringBefore('\t') }, Array(all.size) { i -> all[i].substringAfter('\t') })
  }

  fun candidates(ctx: Context, lang: String, layout: String, raw: String): List<Cand> {
    if (raw.isEmpty() || lang == "ko") return emptyList()
    val script = if (lang == "zh-hans") "s" else "t"
    var code = raw
    val name = when (layout) {
      "Pinyin" -> { code = raw.lowercase().replace('ü', 'v'); "py_$script" }
      "Stroke" -> { code = raw.map { "hspnz"[PEN.indexOf(it).coerceAtLeast(0)] }.joinToString(""); "st_$script" }
      "Zhuyin (Bopomofo)" -> { code = raw.filter { it !in "ˊˇˋ˙" }; "zy" }
      "Cangjie" -> "cj"
      else -> { if (layout == "QWERTY Romaji") code = kana(raw); "ja" }
    }
    val t = table(ctx, name)
    val whole = raw.length
    val out = ArrayList<Cand>()
    t.exact(code).forEach { out.add(Cand(it, whole)) }
    if (lang == "ja") {
      out.add(Cand(code, whole))
      out.add(Cand(code.map { if (it in 'ぁ'..'ゖ') it + 0x60 else it }.joinToString(""), whole))
    }
    t.longer(code).forEach { out.add(Cand(it, whole)) }
    // Pinyin and Zhuyin: also offer the leading syllables, keeping the rest for the next pick.
    if (layout == "Pinyin" || layout.startsWith("Zhuyin"))
      for (n in raw.length - 1 downTo 1) {
        val head = if (layout == "Pinyin") code.take(n) else raw.take(n).filter { it !in "ˊˇˋ˙" }
        var used = n
        while (used < raw.length && raw[used] in "ˊˇˋ˙") used++
        t.exact(head).take(8).forEach { out.add(Cand(it, used)) }
        if (out.size >= 40) break
      }
    return out.distinctBy { it.text }.take(40)
  }

  // ---------- Handwriting ----------
  // The whole drawing is compared as a cloud of points, so stroke order, direction and joined strokes matter little.
  private const val N = 64
  private const val CELLS = 5
  private class Shape(val cloud: FloatArray, val grid: FloatArray, val strokes: Int)
  private class Glyph(val text: String, val shape: Shape)
  private var glyphs: List<Glyph>? = null
  private val ranks = java.util.concurrent.ConcurrentHashMap<String, Map<String, Int>>()

  /** N points spread evenly along the ink: x, y and the line's angle (doubled, so direction is ignored). */
  private fun shape(ink: List<List<Pair<Float, Float>>>): Shape {
    var left = Float.MAX_VALUE; var right = -Float.MAX_VALUE; var top = Float.MAX_VALUE; var bottom = -Float.MAX_VALUE
    for (s in ink) for ((x, y) in s) { left = minOf(left, x); right = maxOf(right, x); top = minOf(top, y); bottom = maxOf(bottom, y) }
    val size = maxOf(right - left, bottom - top, 1f); val cx = (left + right) / 2; val cy = (top + bottom) / 2
    var total = 0f
    for (s in ink) for (i in 1 until s.size) total += hypot(s[i].first - s[i - 1].first, s[i].second - s[i - 1].second)
    val step = maxOf(total / N, 0.001f)
    val cloud = FloatArray(N * 4); val grid = FloatArray(CELLS * CELLS)
    var n = 0; var next = step / 2; var walked = 0f
    fun emit(x: Float, y: Float, cos: Float, sin: Float) {
      val px = (x - cx) / size; val py = (y - cy) / size
      cloud[n * 4] = px; cloud[n * 4 + 1] = py; cloud[n * 4 + 2] = cos; cloud[n * 4 + 3] = sin; n++
      val col = ((px + .5f) * CELLS).toInt().coerceIn(0, CELLS - 1); val row = ((py + .5f) * CELLS).toInt().coerceIn(0, CELLS - 1)
      grid[row * CELLS + col] += 1f / N
    }
    for (s in ink) for (i in 1 until s.size) {
      val dx = s[i].first - s[i - 1].first; val dy = s[i].second - s[i - 1].second; val len = hypot(dx, dy)
      if (len <= 0f) continue
      val cos = (dx * dx - dy * dy) / (len * len); val sin = 2 * dx * dy / (len * len)
      while (n < N && next <= walked + len) {
        val t = (next - walked) / len
        emit(s[i - 1].first + dx * t, s[i - 1].second + dy * t, cos, sin); next += step
      }
      walked += len
    }
    while (n < N) { val p = ink.last().last(); emit(p.first, p.second, 0f, 0f) }
    return Shape(cloud, grid, ink.size)
  }

  @Synchronized private fun loadGlyphs(ctx: Context): List<Glyph> = glyphs ?: lines(ctx, "hand").map { line ->
    val strokes = line.substringAfter('\t').split(';').map { s ->
      val v = s.split(',')
      List(v.size / 2) { v[it * 2].toFloat() to v[it * 2 + 1].toFloat() }
    }
    Glyph(line.substringBefore('\t'), shape(strokes))
  }.also { glyphs = it }

  private fun rank(ctx: Context, lang: String) = ranks.computeIfAbsent(if (lang == "zh-hans") "rank_s" else "rank_t") { name ->
    lines(ctx, name).withIndex().associate { it.value to it.index }
  }

  /** Loads the handwriting data ahead of the first stroke. Call off the UI thread. */
  fun prepare(ctx: Context, lang: String) { val chinese = lang.startsWith("zh"); if (net(ctx) == null && chinese) loadGlyphs(ctx); if (chinese) rank(ctx, lang) }

  private var net: HandNet? = null
  private var netChecked = false
  /** The trained model, mapped from the APK, or null when the build has no hand.bin. */
  @Synchronized private fun net(ctx: Context): HandNet? {
    if (!netChecked) {
      netChecked = true
      net = runCatching {
        ctx.assets.openFd("hand.bin").use { fd ->
          fd.createInputStream().use { HandNet(it.channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.length)) }
        }
      }.getOrNull()
    }
    return net
  }

  /** Average distance from each point of [a] to the closest point of [b]. */
  private fun chamfer(a: FloatArray, b: FloatArray): Float {
    var sum = 0f
    for (i in 0 until N * 4 step 4) {
      var best = Float.MAX_VALUE
      for (j in 0 until N * 4 step 4) {
        val dx = a[i] - b[j]; val dy = a[i + 1] - b[j + 1]; var d = dx * dx + dy * dy
        if (d >= best) continue
        val c = a[i + 2] - b[j + 2]; val s = a[i + 3] - b[j + 3]
        d += (c * c + s * s) * .012f
        if (d < best) best = d
      }
      sum += kotlin.math.sqrt(best)
    }
    return sum / N
  }

  fun recognise(ctx: Context, lang: String, ink: List<List<Pair<Float, Float>>>): List<Cand> {
    if (ink.isEmpty() || ink.all { it.size < 2 }) return emptyList()
    val chinese = lang.startsWith("zh")
    val rank = if (chinese) rank(ctx, lang) else emptyMap()
    net(ctx)?.let { model ->
      val bit = when (lang) { "ja" -> 2; "ko" -> 4; else -> 1 }
      val strokes = ink.filter { it.size > 1 }.map { s -> FloatArray(s.size * 2) { if (it % 2 == 0) s[it / 2].first else s[it / 2].second } }
      val scores = model.scores(strokes.toTypedArray())
      return (0 until model.classes).asSequence()
        .filter { model.has(it, bit) }
        .map { model.text(it) to it }
        .filter { rank.isEmpty() || it.first in rank }
        .map { (text, i) -> text to scores[i] - .15f * kotlin.math.ln(1f + (rank[text] ?: 0)) }
        .sortedByDescending { it.second }.take(20).map { Cand(it.first, 0) }.toList()
    }
    if (!chinese) return emptyList() // the old matcher only has Chinese characters
    val mine = shape(ink.filter { it.size > 1 })
    // Cheap first pass on where the ink lies, then the point-by-point comparison on the best few hundred.
    return loadGlyphs(ctx).asSequence()
      .filter { (rank.isEmpty() || it.text in rank) && kotlin.math.abs(it.shape.strokes - mine.strokes) <= 6 }
      .map { g -> var e = 0f; for (i in mine.grid.indices) e += kotlin.math.abs(mine.grid[i] - g.shape.grid[i]); g to e }
      .sortedBy { it.second }.take(700)
      .map { (g, _) ->
        val score = (chamfer(mine.cloud, g.shape.cloud) + chamfer(g.shape.cloud, mine.cloud)) / 2 +
          .004f * kotlin.math.abs(g.shape.strokes - mine.strokes) + // a hint only, strokes often get joined
          .0025f * kotlin.math.ln(1f + (rank[g.text] ?: 0)) // common characters first
        g.text to score
      }.sortedBy { it.second }.take(20).map { Cand(it.first, 0) }.toList()
  }
}
