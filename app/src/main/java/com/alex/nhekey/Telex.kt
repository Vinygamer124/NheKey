package com.alex.nhekey
import java.text.Normalizer

object Telex {
  var wToU = true
  private const val TONES = "\u0301\u0300\u0309\u0303\u0323" // s f r x j
  private const val VOWELS = "aăâeêioôơuưy"
  private val SYL = Regex("(|b|c|ch|d|đ|g|gh|gi|h|k|kh|l|m|n|ng|ngh|nh|p|ph|qu|r|s|t|th|tr|v|x)[$VOWELS]{1,3}(|c|ch|m|n|ng|nh|p|t)")
  private val MARKS = Regex("\\p{Mn}")
  // Cyrillic й and ї are letters of their own, so only the long-press variants are folded.
  // Hebrew, Arabic, Indic and Thai text is kept whole: stripping marks would break words.
  fun bare(s: String) = if (s.any { it in '\uAC00'..'\uD7A3' || it in 'ㄱ'..'ㅣ' }) Cjk.jamo(s)
    else if (s.any { it in '\u0590'..'\u0E7F' || it >= '\u1100' }) s
    else if (s.any { it in '\u0400'..'\u04FF' }) s.replace('ё', 'е').replace('ґ', 'г').replace('ѝ', 'и')
    else Normalizer.normalize(s, Normalizer.Form.NFD)
    .replace(MARKS, "").replace('đ', 'd').replace('Đ', 'D').replace('ı', 'i').replace('ł', 'l').replace('Ł', 'L')
    .replace('ø', 'o').replace('æ', 'a').replace('ð', 'd').replace('þ', 't')
  private fun noTone(s: String) = Normalizer.normalize(Normalizer.normalize(s, Normalizer.Form.NFD)
    .filter { it !in TONES }, Normalizer.Form.NFC)
  fun valid(w: String): Boolean {
    val low = w.lowercase(); val plain = noTone(low)
    val stop = plain.endsWith("c") || plain.endsWith("ch") || plain.endsWith("p") || plain.endsWith("t")
    val badTone = Normalizer.normalize(low, Normalizer.Form.NFD).any { it == '\u0300' || it == '\u0309' || it == '\u0303' }
    return SYL.matches(plain) && !(stop && badTone)
  }

  private fun open(b: CharSequence, i: Int) = Regex("[iuy]*[^$VOWELS]*").matches(b.substring(i + 1))

  fun compose(raw: String): String {
    var b = StringBuilder(); var tone = -1; var off = false; var changed = false
    var beforeW: String? = null; var unhat = false; var prev = ' '
    for (k in raw) {
      val c = k.lowercaseChar(); val p = prev; prev = c
      if (off) { b.append(c); continue }
      val t = "sfrxj".indexOf(c)
      val m = "aeo".indexOf(c)
      val i = if (m >= 0) b.lastIndexOf(c.toString()) else -1
      val j = if (m >= 0) b.lastIndexOf("âêô"[m].toString()) else -1
      if (t >= 0 && b.any { it in VOWELS }) {
        if (tone == t) { tone = -1; off = true; b.append(c) } else { tone = t; changed = true }
      } else if (c == 'z' && tone >= 0) tone = -1
      else if (i >= 0 && open(b, i)) { b.setCharAt(i, "âêô"[m]); changed = true }
      else if (j >= 0 && open(b, j)) { b.setCharAt(j, c); b.append(c); off = true; unhat = true }
      else if (c == 'w') {
        val old = beforeW
        if (p == 'w' && old != null) { b = StringBuilder(old).append('w'); off = true; continue }
        beforeW = b.toString()
        val qu = b.startsWith("qu"); val uo = b.lastIndexOf("uo"); val ua = b.lastIndexOf("ua")
        val v = b.indexOfLast { it in "aou" }
        if (uo >= 0 && !qu) b.replace(uo, uo + 2, "ươ")
        else if (ua >= 0 && !qu) b.setCharAt(ua, 'ư')
        else if (v >= 0) b.setCharAt(v, "ăơư"["aou".indexOf(b[v])])
        else if (wToU) b.append('ư')
        else { b.append('w'); beforeW = null }
        changed = true
      } else if (c == 'd' && b.startsWith("d")) { b.setCharAt(0, 'đ'); changed = true }
      else if (c == 'd' && b.toString() == "đ") { b = StringBuilder("dd"); off = true }
      else b.append(c)
    }
    if (tone >= 0) {
      var v = b.indices.filter { b[it] in VOWELS }
      if (v.size > 1 && (b.startsWith("qu") || b.startsWith("gi"))) v = v.drop(1)
      if (v.isNotEmpty()) {
        val i = v.lastOrNull { b[it] in "ăâêôơ" } ?: when {
          v.size == 3 -> v[1]
          v.size == 2 && v.last() < b.length - 1 -> v[1]
          else -> v[0] }
        b.insert(i + 1, TONES[tone])
      }
    }
    var out = Normalizer.normalize(b, Normalizer.Form.NFC)
    val foreign = out.any { it.code > 127 } && b.any { it in VOWELS } && !valid(out)
    val split = unhat && Regex("[$VOWELS][^$VOWELS]+[$VOWELS]").containsMatchIn(out)
    if (changed && (foreign || split)) out = raw.lowercase()
    return when {
      raw.length > 1 && raw.all { it.isUpperCase() } -> out.uppercase()
      raw.firstOrNull()?.isUpperCase() == true -> out.replaceFirstChar { it.uppercase() }
      else -> out }
  }

  /** Keystrokes that rebuild [word], so editing can continue after deleting a letter. */
  fun toRaw(word: String): String {
    val out = StringBuilder(); var tone = ""
    for (ch in word) {
      val parts = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
      parts.forEach { if (it in TONES) tone += "sfrxj"[TONES.indexOf(it)] }
      val base = Normalizer.normalize(parts.filter { it !in TONES }, Normalizer.Form.NFC)
      val low = base.lowercase()
      val keys = mapOf("â" to "aa", "ê" to "ee", "ô" to "oo", "ă" to "aw", "ơ" to "ow", "ư" to "uw", "đ" to "dd")[low]
      out.append(if (keys == null) base else if (base != low) keys.replaceFirstChar { it.uppercase() } else keys)
    }
    return out.toString() + tone
  }
}
