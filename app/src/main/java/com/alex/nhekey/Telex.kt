package com.alex.nhekey
import java.text.Normalizer

object Telex {
  private const val TONES = "\u0301\u0300\u0309\u0303\u0323" // s f r x j
  private const val VOWELS = "aăâeêioôơuưy"
  private val SYL = Regex("(|b|c|ch|d|đ|g|gh|gi|h|k|kh|l|m|n|ng|ngh|nh|p|ph|qu|r|s|t|th|tr|v|x)[$VOWELS]{1,3}(|c|ch|m|n|ng|nh|p|t)")
  fun bare(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}"), "").replace('đ', 'd').replace('Đ', 'D')
  private fun noTone(s: String) = Normalizer.normalize(Normalizer.normalize(s, Normalizer.Form.NFD)
    .filter { it !in TONES }, Normalizer.Form.NFC)
  fun valid(w: String) = SYL.matches(noTone(w.lowercase()))

  fun compose(raw: String): String {
    val b = StringBuilder(); var tone = -1; var off = false; var changed = false
    for (k in raw) {
      val c = k.lowercaseChar()
      if (off) { b.append(c); continue }
      val t = "sfrxj".indexOf(c)
      val hasV = b.any { it in VOWELS }
      if (t >= 0 && hasV) {
        if (tone == t) { tone = -1; off = true; b.append(c) } else { tone = t; changed = true }
      } else if (c == 'z' && tone >= 0) tone = -1
      else if (c in "aeo" && b.lastIndexOf(c.toString()) >= 0) {
        val i = b.lastIndexOf(c.toString()); b.setCharAt(i, "âêô"["aeo".indexOf(c)]); changed = true
      } else if (c in "aeo" && b.indexOf("âêô"["aeo".indexOf(c)].toString()) >= 0) {
        val i = b.indexOf("âêô"["aeo".indexOf(c)].toString()); b.setCharAt(i, c); b.append(c); off = true
      } else if (c == 'w') {
        val uo = b.lastIndexOf("uo"); val i = b.indexOfLast { it in "aou" }
        if (uo >= 0) b.replace(uo, uo + 2, "ươ")
        else if (i >= 0) b.setCharAt(i, "ăơư"["aou".indexOf(b[i])])
        else b.append('ư')
        changed = true
      } else if (c == 'd' && b.startsWith("d")) { b.setCharAt(0, 'đ'); changed = true }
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
    if (changed && !off && b.any { it in VOWELS } && !valid(out)) out = raw.lowercase()
    return when {
      raw.length > 1 && raw.all { it.isUpperCase() } -> out.uppercase()
      raw.firstOrNull()?.isUpperCase() == true -> out.replaceFirstChar { it.uppercase() }
      else -> out }
  }
}
