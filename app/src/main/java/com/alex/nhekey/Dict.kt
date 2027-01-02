package com.alex.nhekey
import android.content.Context
import org.tukaani.xz.XZInputStream
import kotlin.math.ln

class Word(val freq: Int, val next: List<String>, val bare: String)

/** Wikipedia unigram/bigram data plus silent on-device learning. */
class Dict(private val ctx: Context) {
  private val VOWELS = "aeiouyаеиоуыэюяіїєъαεηιουω"
  private val COMMON = "tôi bạn anh em mình không được là có và của cho này đó đi làm gì thì mà rồi cũng như với ở ra vào lại đã đang sẽ rất nhé nha ạ ơi".split(" ").toSet()
  private val prefs = ctx.getSharedPreferences("habit", 0)
  /** The word before the previous one, for two-word context. */
  @Volatile var before = ""
  private val contexts = java.util.concurrent.ConcurrentHashMap<String, List<String>>()
  private val cache = java.util.concurrent.ConcurrentHashMap<String, Map<String, Word>>()
  private val missing = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
  /** Drops the empty tables of a language whose download has arrived since they were built. */
  fun refresh(l: String): Boolean {
    var changed = false
    if (Dicts.has(ctx, "$l.xz") && missing.remove("$l.xz")) { starts.remove(l); cache.remove(l); changed = true }
    if (Dicts.has(ctx, "${l}_roman.xz") && missing.remove("${l}_roman.xz")) { romans.remove(l); changed = true }
    return changed
  }
  fun words(lang: String) = cache.computeIfAbsent(lang) {
    HashMap<String, Word>(40000).also { m ->
      // A language whose dictionary is not here (yet) still types; it only learns from the user.
      if (!Dicts.has(ctx, "$lang.xz")) missing.add("$lang.xz") else
      XZInputStream(Dicts.open(ctx, "$lang.xz")).bufferedReader().forEachLine {
        val p = it.split('\t')
        if (' ' in p[0]) { contexts["$lang:${p[0]}"] = p[2].split(' '); return@forEachLine }
        val bare = if (p[0].all { c -> c.code < 128 }) p[0] else Telex.bare(p[0]) // plain words need no normalising
        m[p[0]] = Word(p[1].toInt(), p[2].split(' ').filter(String::isNotEmpty), bare)
      }
    }
  }
  private val romans = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
  /** Native words for a Latin spelling (hi, bn, ta). With [load] false it never blocks. */
  fun roman(l: String, typed: String, load: Boolean = false): List<String> {
    val table = romans[l] ?: if (!load) return emptyList() else romans.computeIfAbsent(l) {
      HashMap<String, String>(100000).also { m ->
        if (!Dicts.has(ctx, "${l}_roman.xz")) missing.add("${l}_roman.xz") else
          XZInputStream(Dicts.open(ctx, "${l}_roman.xz")).bufferedReader().forEachLine {
            m[it.substringBefore('\t')] = it.substringAfter('\t') }
      }
    }
    return (table[typed] ?: table[typed.lowercase()])?.split(' ').orEmpty()
  }

  private val starts = java.util.concurrent.ConcurrentHashMap<String, Map<String, Int>>()
  /** True once [l] is fully loaded. Never blocks, so the UI thread can ask. */
  fun ready(l: String) = starts.containsKey(l)

  /** Highest frequency of any word beginning with this accent-free text. */
  fun prefixes(l: String) = starts.computeIfAbsent(l) {
    HashMap<String, Int>(80000).also { m ->
      for (w in words(l).values) for (i in 1..w.bare.length) {
        val k = w.bare.substring(0, i)
        if (w.freq > (m[k] ?: 0)) m[k] = w.freq
      }
    }
  }

  /** A common word one neighbouring-key slip away from [raw], or null. */
  fun fix(l: String, rows: List<String>, prev: String, raw: String, shown: String, compose: (String) -> String): String? {
    if (!ready(l)) return null
    val d = words(l); val w = shown.lowercase(loc(l))
    if (raw.length < 2 || raw.drop(1).any(Char::isUpperCase) || count(l, w) >= 2) return null
    val own = d[w]?.freq ?: 0
    if (l != "vi" && l != "en") { // put back missing accents: "tambien" -> "también"
      val accented = d.entries.filter { it.value.bare == w && it.key != w }.maxByOrNull { it.value.freq }
      if (accented != null && accented.value.freq >= maxOf(500, own * 20))
        return if (shown[0].isUpperCase()) cap(accented.key, l) else accented.key
    }
    if (own >= 20) return null
    val next = d[prev.lowercase(loc(l))]?.next ?: emptyList()
    var best: String? = null; var top = 0.0
    for (i in raw.indices) for (c in Keys.near(rows, raw[i])) {
      val typed = raw.substring(0, i) + (if (raw[i].isUpperCase()) up(c, l) else c) + raw.substring(i + 1)
      val out = compose(typed); val key = out.lowercase(loc(l))
      val freq = d[key]?.freq ?: continue
      if (freq < 500 || freq < own * 50) continue
      val score = ln(freq.toDouble()) + (if (key in next) 4 else 0) + 2 * habit(l, prev.lowercase(loc(l)), key)
      if (score > top) { top = score; best = out }
    }
    return best
  }

  private fun count(l: String, w: String) = prefs.getInt("u:$l:$w", 0)
  private fun habit(l: String, p: String, w: String) = prefs.getInt("b:$l:$p $w", 0)
  private val learned = java.util.concurrent.ConcurrentHashMap<String, MutableSet<String>>()
  private fun mine(l: String): Set<String> = learned.computeIfAbsent(l) {
    newSet().apply { prefs.all.keys.filter { it.startsWith("u:$l:") }.map { it.substring(3 + l.length) }.filterTo(this) { count(l, it) >= 2 } }
  }
  private fun newSet(): MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
  /** "t:lang:two words" -> next words. Read from disk once, then kept in memory. */
  private val triples by lazy {
    java.util.concurrent.ConcurrentHashMap<String, MutableSet<String>>().also { m ->
      for (k in prefs.all.keys) if (k.startsWith("t:"))
        m.computeIfAbsent(k.substringBeforeLast(' ')) { newSet() }.add(k.substringAfterLast(' '))
    }
  }

  /** Judge an unknown token: only plausible words are ever counted. */
  private fun plausible(l: String, w: String) = w.length in 2..15 && w.all { isWordChar(it) || it == '\u200C' } &&
    !Regex("(.)\\1\\1").containsMatchIn(w) &&
    if (l == "vi") Telex.valid(w)
    else if (l in CASELESS) true // vowels are mostly unwritten
    else Telex.bare(w).any { it in VOWELS } && !Regex("[^$VOWELS]{6}").containsMatchIn(Telex.bare(w))

  fun learn(l: String, prev: String, word: String, delta: Int = 1) {
    if (!ready(l)) return // still loading: skip rather than stall the key press
    val w = word.lowercase(loc(l))
    if (w !in words(l) && !plausible(l, w)) return
    prefs.edit().putInt("u:$l:$w", maxOf(0, count(l, w) + delta))
      .putInt("b:$l:${prev.lowercase(loc(l))} $w", maxOf(0, habit(l, prev.lowercase(loc(l)), w) + delta)).apply()
    if (before.isNotEmpty() && prev.isNotEmpty() && delta > 0) {
      val context = "t:$l:${before.lowercase(loc(l))} ${prev.lowercase(loc(l))}"
      prefs.edit().putBoolean("$context $w", true).apply()
      triples.computeIfAbsent(context) { newSet() }.add(w)
    }
    learned.computeIfPresent(l) { _, set -> if (count(l, w) >= 2) set.add(w) else set.remove(w); set }
  }

  fun suggest(l: String, prev: String, prefix: String): List<String> {
    val d = words(l); val p = prev.lowercase(loc(l)); val q = prefix.lowercase(loc(l))
    val two = "${before.lowercase(loc(l))} $p"
    val mineTwo = triples["t:$l:$two"].orEmpty()
    // Two-word context (typed, then bundled) ranks ahead of the one-word list.
    val next = (mineTwo + (contexts["$l:$two"] ?: emptyList()) + (d[p]?.next ?: emptyList())).distinct()
    // Korean is matched jamo by jamo, so a half-typed syllable still finds its word.
    val plain = l == "ko" || Telex.bare(q) == q
    val wanted = if (l == "ko") Telex.bare(q) else q
    fun score(w: String): Double {
      val i = next.indexOf(w)
      return ln(1.0 + (d[w]?.freq ?: 0)) + (if (i >= 0) maxOf(12 - i, 1) else 0) + 4 * habit(l, p, w) + count(l, w)
    }
    val pool = if (q.isEmpty()) next + mine(l).filter { habit(l, p, it) > 0 }
      else d.entries.filter { if (plain) it.value.bare.startsWith(wanted) else it.key.startsWith(q) }.map { it.key } +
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
    val a = resample(path); val next = words(l)[prev.lowercase(loc(l))]?.next ?: emptyList()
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

/** Letter layouts, and which letters sit next to each other on the current one. */
object Keys {
  val layouts = linkedMapOf(
    "QWERTY" to listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"),
    "AZERTY" to listOf("azertyuiop", "qsdfghjklm", "wxcvbn"),
    "QWERTZ" to listOf("qwertzuiop", "asdfghjkl", "yxcvbnm"),
    "Dvorak" to listOf("pyfgcrl", "aoeuidhtns", "qjkxbmwvz"))
  private val own = mapOf(
    "ru" to linkedMapOf(
      "ЙЦУКЕН" to listOf("йцукенгшщзх", "фывапролджэ", "ячсмитьбю"),
      "Phonetic" to listOf("явертыуиопшщ", "асдфгхйклэ", "зьцжбнмчю")),
    "uk" to linkedMapOf("ЙЦУКЕН" to listOf("йцукенгшщзхї", "фівапролджє", "ячсмитьбю")),
    "bg" to linkedMapOf(
      "BDS" to listOf("уеишщксдзц", "ьяаожгтнвмч", "юйъфхпрлб"),
      "Phonetic" to listOf("явертъуиопшщ", "асдфгхйклч", "зьцжбнмю")),
    "sr" to linkedMapOf("Ћирилица" to listOf("љњертзуиопшђ", "асдфгхјклчћж", "џцвбнм")),
    "sr-latn" to linkedMapOf("Latinica" to listOf("qwertzuiopšđ", "asdfghjklčćž", "yxcvbnm")),
    "el" to linkedMapOf("Greek" to listOf("ςερτυθιοπ", "ασδφγηξκλ", "ζχψωβνμ")),
    // Right-to-left scripts: rows are still listed as the keys appear, left to right.
    "ar" to linkedMapOf(
      "Arabic" to listOf("ضصثقفغعهخحجد", "شسيبلاتنمكط", "ذءؤرىئةوزظ"),
      "Arabic PC" to listOf("ضصثقفغعهخحجد", "شسيبلاتنمكط", "ئءؤرﻻىةوزظ")), // ﻻ types لا
    "fa" to linkedMapOf(
      "Persian" to listOf("ضصثقفغعهخحجچ", "شسیبلاتنمکگ", "ظطزرذدپو"),
      "Persian Extended" to listOf("ضصثقفغعهخحجچ", "شسیبلاتنمکگ", "ظطژزرذدپوئ\u200C")),
    "ur" to linkedMapOf(
      "Urdu" to listOf("قوعرتےءیہپ", "اسدفگھجکل", "زشچطبنمں"),
      "Urdu Transliteration" to layouts.getValue("QWERTY")),
    "ur-latn" to linkedMapOf("Urdu Latin" to layouts.getValue("QWERTY")),
    "hi" to linkedMapOf(
      "Devanagari" to listOf("ौैाीूबहगदजड\u093C", "ोे्िुपरकतचट", "ंमनवलसयृ"),
      "Transliteration" to layouts.getValue("QWERTY")),
    "hi-latn" to linkedMapOf("Hinglish" to layouts.getValue("QWERTY")),
    "bn" to linkedMapOf(
      "Bengali" to listOf("ৌৈাীূবহগদজড\u09DF", "োে্িুপরকতচট", "ংমনলসযৃ"),
      "Transliteration" to layouts.getValue("QWERTY")),
    "bn-latn" to linkedMapOf("Latin" to layouts.getValue("QWERTY")),
    "ta" to linkedMapOf(
      "Tamil" to listOf("ஆஈஊஐஏளறனடணசஞ", "அஇஉ்எகபமதநய", "ஔஓஒவஙலரழ"),
      "Transliteration" to layouts.getValue("QWERTY")),
    "ta-latn" to linkedMapOf("Latin" to layouts.getValue("QWERTY")),
    "th" to linkedMapOf(
      // "Thai" groups vowels and tone marks above the consonants; rarer letters are on shift.
      "Thai" to listOf("ะาิีุูเแโไใ", "ั่้๊๋์็ึืำๆ", "กขคงจชดตทนบ", "ปพฟมยรลวสหอ"),
      "Thai Kedmanee" to listOf("ๅ/-ภถุึคตจขช", "ๆไำพะัีรนยบลฃ", "ฟหกดเ้่าสวง", "ผปแอิืทมใฝ")),
    "ko" to linkedMapOf(
      "두벌식 (2-set)" to listOf("ㅂㅈㄷㄱㅅㅛㅕㅑㅐㅔ", "ㅁㄴㅇㄹㅎㅗㅓㅏㅣ", "ㅋㅌㅊㅍㅠㅜㅡ"),
      "천지인" to listOf("ㅣㆍㅡ", "ㄱㄴㄷ", "ㅂㅅㅈㅇ"),
      "단모음" to listOf("ㅂㅈㄷㄱㅅㅗㅐㅔ", "ㅁㄴㅇㄹㅎㅓㅏㅣ", "ㅋㅌㅊㅍㅜㅡ"),
      "Handwriting" to listOf("", "", "")),
    "ja" to linkedMapOf(
      "QWERTY Romaji" to layouts.getValue("QWERTY"),
      "Kana" to listOf("ぬふあうえおやゆよわほへ", "たていすかんなにらせ゛を", "ちとしはきくまのりれけむ", "つさそひこみもねるめろー"),
      "Handwriting" to listOf("", "", "")),
    "zh-hans" to linkedMapOf(
      "Pinyin" to layouts.getValue("QWERTY"),
      "Stroke" to listOf("一丨丿", "丶乙", ""),
      "Handwriting" to listOf("", "", "")),
    "zh-hant" to linkedMapOf(
      "Zhuyin (Bopomofo)" to listOf("ㄅㄉˇˋㄓˊ˙ㄚㄞㄢㄦ", "ㄆㄊㄍㄐㄔㄗㄧㄛㄟㄣ", "ㄇㄋㄎㄑㄕㄘㄨㄜㄠㄤ", "ㄈㄌㄏㄒㄖㄙㄩㄝㄡㄥ"),
      "Cangjie" to layouts.getValue("QWERTY"),
      "Pinyin" to layouts.getValue("QWERTY"),
      "Handwriting" to listOf("", "", "")),
    "he" to linkedMapOf(
      "Hebrew" to listOf("קראטוןםפ", "שדגכעיחלךף", "זסבהנמצתץ"),
      "Hebrew QWERTY" to listOf("קוארטיעפףץ", "שסדגהחכלך", "זצתבנמםן")))

  /** Second layer of the native layouts, shown while shift is on. */
  private val layers = mapOf(
    "ko/두벌식 (2-set)" to listOf("ㅃㅉㄸㄲㅆㅛㅕㅑㅒㅖ", "ㅁㄴㅇㄹㅎㅗㅓㅏㅣ", "ㅋㅌㅊㅍㅠㅜㅡ"),
    "hi/Devanagari" to listOf("औऐआईऊभङघधझढऑ", "ओएअइउफऱखथछठ", "ँणञऋळशषः"),
    "bn/Bengali" to listOf("ঔঐআঈঊভঙঘধঝঢৎ", "ওএঅইউফ\u09DCখথছঠ", "ঁণঞঋশষঃ"),
    "ta/Tamil" to listOf("ஜஷஸஹஃௐ", "ாிீுூெேைொோௌ", "்"),
    "th/Thai" to listOf("ฃฅฆฉซฌญฎฏฐฑ", "ฒณถธผฝภศษฬฮ", "ฤฦๅฯฺํ๎฿", "๐๑๒๓๔๕๖๗๘๙"),
    "th/Thai Kedmanee" to listOf("+๑๒๓๔ู฿๕๖๗๘๙", "๐\"ฎฑธํ๊ณฯญฐฅ", "ฤฆฏโฌ็๋ษศซ", "()ฉฮฺ์?ฒฬฦ"))
  fun shifted(lang: String, saved: String?) = layers["$lang/${chosen(lang, saved)}"]

  /** The layouts offered for a language; the first one is its default. */
  fun of(lang: String): Map<String, List<String>> =
    own[lang] ?: if (lang == "vi") layouts.filterKeys { it != "Dvorak" } else layouts
  fun chosen(lang: String, saved: String?) = of(lang).let { if (saved != null && saved in it) saved else it.keys.first() }
  fun rows(lang: String, saved: String?) = of(lang).getValue(chosen(lang, saved))

  fun near(rows: List<String>, c: Char): List<Char> {
    val at = rows.flatMapIndexed { row, s -> s.mapIndexed { i, ch -> ch to (i + (10 - s.length) / 2f to row) } }.toMap()
    val (x, y) = at[c.lowercaseChar()] ?: return emptyList()
    return at.filter { (k, p) -> k != c.lowercaseChar() && kotlin.math.abs(p.first - x) <= 1f && kotlin.math.abs(p.second - y) <= 1 }.keys.toList()
  }
}

/** Languages with a bundled dictionary (dict/<code>.bin, packed to assets/<code>.xz by the workflow), in globe-key order. */
val LANGS = linkedMapOf("vi" to "Tiếng Việt", "en" to "English", "id" to "Indonesia",
  "es" to "Español", "pt" to "Português", "fr" to "Français", "de" to "Deutsch",
  "it" to "Italiano", "nl" to "Nederlands", "tl" to "Tagalog", "pl" to "Polski", "tr" to "Türkçe",
  "af" to "Afrikaans", "ca" to "Català", "cs" to "Čeština", "da" to "Dansk",
  "et" to "Eesti", "fi" to "Suomi", "hr" to "Hrvatski", "hu" to "Magyar",
  "is" to "Íslenska", "lt" to "Lietuvių", "lv" to "Latviešu", "ms" to "Melayu",
  "no" to "Norsk", "ro" to "Română", "sk" to "Slovenčina", "sl" to "Slovenščina",
  "sq" to "Shqip", "sv" to "Svenska", "sw" to "Kiswahili",
  "ru" to "Русский", "uk" to "Українська", "bg" to "Български", "sr" to "Српски", "sr-latn" to "Srpski", "el" to "Ελληνικά",
  "ar" to "العربية", "fa" to "فارسی", "ur" to "اردو", "ur-latn" to "Urdu (Latin)", "he" to "עברית",
  "hi" to "हिन्दी", "hi-latn" to "Hinglish", "bn" to "বাংলা", "bn-latn" to "Bangla (Latin)",
  "ta" to "தமிழ்", "ta-latn" to "Tamil (Latin)", "th" to "ไทย",
  "ko" to "한국어", "ja" to "日本語", "zh-hans" to "简体中文", "zh-hant" to "繁體中文")

/** Scripts without capital letters. */
val CASELESS = setOf("ar", "fa", "ur", "he", "hi", "bn", "ta", "th", "ko", "ja", "zh-hans", "zh-hant")

/** Letters plus the vowel signs and tone marks that belong to a word. */
fun isWordChar(c: Char) = c.isLetter() || Character.getType(c).toByte().let {
  it == Character.NON_SPACING_MARK || it == Character.COMBINING_SPACING_MARK }

/** Punctuation as written in [l]; other characters are returned unchanged. */
fun punct(l: String, c: String): String = if (l == "ja" || l.startsWith("zh")) when (c) {
    "," -> if (l == "ja") "、" else "，"; "." -> "。"; "?" -> "？"; else -> c }
  else if (l == "hi" || l == "bn") (if (c == ".") "।" else c)
  else if (l != "ar" && l != "fa" && l != "ur") c else when (c) {
  "," -> "،"; "?" -> "؟"; ";" -> "؛"; "." -> if (l == "ur") "۔" else c; else -> c }

/** Turkish has a dotted and a dotless i, so casing depends on the language. */
fun loc(l: String): java.util.Locale = if (l == "tr") java.util.Locale("tr") else java.util.Locale.ROOT
fun up(c: Char, l: String) = if (l == "tr" && c == 'i') 'İ' else c.uppercaseChar()
fun cap(s: String, l: String) = s.replaceFirstChar { up(it, l) }

/**
 * Enabled languages in globe-key order. A new install starts with the phone's languages plus English;
 * an existing install that never chose keeps the old Vietnamese + English default.
 */
fun enabledLangs(ctx: Context): List<String> {
  val prefs = ctx.getSharedPreferences("set", 0)
  val saved = prefs.getStringSet("langs", null) ?: run {
    val used = prefs.all.isNotEmpty() || ctx.getSharedPreferences("habit", 0).all.isNotEmpty()
    val system = ctx.resources.configuration.locales
    val phone = (0 until system.size()).map {
      when (val l = system[it].language) { "in" -> "id"; "iw" -> "he"; "fil" -> "tl"; "nb", "nn" -> "no"; else -> l } }
    val first = if (used) setOf("vi", "en") else (phone.filter { it in LANGS } + "en").toSet()
    prefs.edit().putStringSet("langs", first).apply()
    first
  }
  return LANGS.keys.filter { it in saved }.ifEmpty { listOf("en") }
}
