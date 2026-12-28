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
  private class Glyph(val text: String, val points: IntArray)
  private var glyphs: Map<Int, List<Glyph>>? = null

  @Synchronized private fun glyphs(ctx: Context): Map<Int, List<Glyph>> = glyphs ?: lines(ctx, "hand").map { line ->
    Glyph(line.substringBefore('\t'), line.substringAfter('\t').split(',').map(String::toInt).toIntArray())
  }.groupBy { it.points.size / 6 }.also { glyphs = it }

  /** Matches strokes by count, order and the start, middle and end of each. */
  fun recognise(ctx: Context, ink: List<List<Pair<Float, Float>>>): List<Cand> {
    if (ink.isEmpty()) return emptyList()
    val xs = ink.flatten().map { it.first }; val ys = ink.flatten().map { it.second }
    val size = maxOf(xs.max() - xs.min(), ys.max() - ys.min(), 1f)
    val cx = (xs.max() + xs.min()) / 2; val cy = (ys.max() + ys.min()) / 2
    val mine = FloatArray(ink.size * 6)
    ink.forEachIndexed { s, stroke ->
      val lengths = stroke.zipWithNext { a, b -> hypot(a.first - b.first, a.second - b.second) }
      val total = lengths.sum()
      var i = 0; var done = 0f
      while (i < lengths.size - 1 && done + lengths[i] < total / 2) done += lengths[i++]
      listOf(stroke.first(), stroke[minOf(i + 1, stroke.size - 1)], stroke.last()).forEachIndexed { k, p ->
        mine[s * 6 + k * 2] = (p.first - cx) / size * 200
        mine[s * 6 + k * 2 + 1] = (p.second - cy) / size * 200
      }
    }
    return glyphs(ctx)[ink.size].orEmpty().map { g ->
      var error = 0f
      for (i in mine.indices step 2) error += hypot(mine[i] - g.points[i], mine[i + 1] - g.points[i + 1])
      g.text to error
    }.sortedBy { it.second }.take(20).map { Cand(it.first, 0) }
  }
}
