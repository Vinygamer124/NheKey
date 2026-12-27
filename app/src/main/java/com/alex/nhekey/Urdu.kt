package com.alex.nhekey

/**
 * Rule-based Roman Urdu to Urdu script. Long vowels are written, short ones inside a word are not,
 * so type "kitaab" for کتاب. Capitals give the retroflex and Arabic-origin letters.
 */
object Urdu {
  private val pairs = mapOf("kh" to "خ", "gh" to "غ", "sh" to "ش", "ch" to "چ", "zh" to "ژ",
    "bh" to "بھ", "ph" to "پھ", "th" to "تھ", "jh" to "جھ", "dh" to "دھ", "Th" to "ٹھ", "Dh" to "ڈھ", "Rh" to "ڑھ")
  private val singles = mapOf('b' to "ب", 'c' to "ک", 'd' to "د", 'f' to "ف", 'g' to "گ", 'h' to "ہ",
    'j' to "ج", 'k' to "ک", 'l' to "ل", 'm' to "م", 'n' to "ن", 'p' to "پ", 'q' to "ق", 'r' to "ر",
    's' to "س", 't' to "ت", 'v' to "و", 'w' to "و", 'x' to "خ", 'y' to "ی", 'z' to "ز",
    'T' to "ٹ", 'D' to "ڈ", 'R' to "ڑ", 'S' to "ص", 'Z' to "ض", 'H' to "ح", 'N' to "ں", 'E' to "ع", 'Y' to "ئ")

  fun compose(raw: String): String {
    val out = StringBuilder(); var i = 0
    while (i < raw.length) {
      val two = raw.substring(i, minOf(i + 2, raw.length))
      val first = i == 0
      val last = i + two.length == raw.length
      val vowel = when (two) {
        "aa" -> if (first) "آ" else "ا"
        "ee" -> if (first) "ای" else "ی"
        "oo", "au" -> if (first) "او" else "و"
        "ai" -> if (first) "ای" else if (last) "ے" else "ی"
        else -> null
      }
      val found = vowel ?: pairs[two]
      if (found != null) { out.append(found); i += 2; continue }
      val c = raw[i]; val end = i == raw.length - 1
      out.append(when (c) {
        'A' -> "آ"
        'a' -> if (first || end) "ا" else ""
        'e' -> if (first) "ای" else if (end) "ے" else "ی"
        'i' -> if (first) "ا" else if (end) "ی" else ""
        'o' -> if (first) "او" else "و"
        'u' -> if (first) "ا" else if (end) "و" else ""
        // A doubled consonant is written once in Urdu.
        else -> if (i > 0 && raw[i - 1] == c && c in singles) "" else singles[c] ?: singles[c.lowercaseChar()] ?: c.toString()
      })
      i++
    }
    return out.toString()
  }
}
