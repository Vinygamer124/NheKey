package com.alex.nhekey

/**
 * Roman to Devanagari, Bengali and Tamil. A consonant carries "a"; consonants typed together are joined.
 * A final "a" is read as long ("mera"), capitals give retroflex letters, M and H the nasal and breath marks.
 */
object Indic {
  private class Script(consonants: String, vowels: String, val virama: String) {
    val cons = table(consonants)
    /** Latin to (independent vowel, vowel sign). */
    val vow = vowels.split(' ').associate { val p = it.split(':'); p[0] to (p[1] to p[2]) }
    private fun table(s: String) = s.split(' ').associate { val p = it.split(':'); p[0] to p[1] }
  }

  private val hi = Script(
    "k:क kh:ख g:ग gh:घ ng:ङ ch:च chh:छ j:ज jh:झ ny:ञ T:ट Th:ठ D:ड Dh:ढ N:ण t:त th:थ d:द dh:ध n:न " +
    "p:प ph:फ f:फ़ b:ब bh:भ m:म y:य r:र l:ल v:व w:व sh:श Sh:ष s:स h:ह z:ज़ q:क़ R:ड़",
    "a:अ: aa:आ:ा A:आ:ा i:इ:ि ee:ई:ी I:ई:ी u:उ:ु oo:ऊ:ू U:ऊ:ू RRi:ऋ:ृ e:ए:े ai:ऐ:ै o:ओ:ो au:औ:ौ", "्")
  private val bn = Script(
    "k:ক kh:খ g:গ gh:ঘ ng:ঙ ch:চ chh:ছ j:জ jh:ঝ ny:ঞ T:ট Th:ঠ D:ড Dh:ঢ N:ণ t:ত th:থ d:দ dh:ধ n:ন " +
    "p:প ph:ফ f:ফ b:ব bh:ভ v:ভ m:ম y:\u09DF r:র l:ল w:ব sh:শ Sh:ষ s:স h:হ z:য q:ক R:\u09DC",
    "a:আ: aa:আ:া A:আ:া i:ই:ি ee:ঈ:ী I:ঈ:ী u:উ:ু oo:ঊ:ূ U:ঊ:ূ RRi:ঋ:ৃ e:এ:ে oi:ঐ:ৈ ai:ঐ:ৈ o:ও:ো ou:ঔ:ৌ au:ঔ:ৌ", "্")
  private val ta = Script(
    "k:க kh:க g:க gh:க q:க ng:ங ch:ச c:ச s:ச S:ஸ j:ஜ ny:ஞ T:ட t:ட d:ட D:ட N:ண th:த dh:த nh:ந n:ன " +
    "p:ப ph:ப b:ப bh:ப f:ப m:ம y:ய r:ர R:ற l:ல L:ள zh:ழ v:வ w:வ sh:ஷ h:ஹ z:ஜ",
    "a:அ: aa:ஆ:ா A:ஆ:ா i:இ:ி ee:ஈ:ீ I:ஈ:ீ u:உ:ு oo:ஊ:ூ U:ஊ:ூ e:எ:ெ E:ஏ:ே ae:ஏ:ே ai:ஐ:ை o:ஒ:ொ O:ஓ:ோ oa:ஓ:ோ au:ஔ:ௌ", "்")

  /** Longest key of [map] found at [i], allowing a capital with no meaning of its own. */
  private fun <V> match(map: Map<String, V>, s: String, i: Int): Pair<String, V>? {
    for (n in 3 downTo 1) if (i + n <= s.length) {
      val part = s.substring(i, i + n)
      (map[part] ?: map[part.lowercase()])?.let { return part to it }
    }
    return null
  }

  fun compose(lang: String, raw: String): String {
    val t = when (lang) { "hi" -> hi; "bn" -> bn; else -> ta }
    val out = StringBuilder(); var i = 0
    var open = false // the last thing written is a consonant still waiting for its vowel
    while (i < raw.length) {
      if (raw[i] == 'M' || raw[i] == 'H') {
        if (lang == "ta") out.append(if (raw[i] == 'M') "ம்" else "ஃ")
        else out.append(if (lang == "hi") (if (raw[i] == 'M') "ं" else "ः") else if (raw[i] == 'M') "ং" else "ঃ")
        open = false; i++; continue
      }
      val v = match(t.vow, raw, i)
      if (v != null) {
        val end = i + v.first.length == raw.length
        out.append(if (!open) v.second.first else if (v.first == "a" && end) t.vow.getValue("aa").second else v.second.second)
        open = false; i += v.first.length; continue
      }
      val c = match(t.cons, raw, i)
      if (c == null) { out.append(raw[i]); open = false; i++; continue }
      if (open) out.append(t.virama)
      // Tamil writes a dental n at the start of a word and before "th".
      val dental = lang == "ta" && c.first == "n" && (i == 0 || raw.startsWith("th", i + 1) || raw.startsWith("dh", i + 1))
      out.append(if (dental) "ந" else c.second)
      open = true; i += c.first.length
    }
    // A Tamil word ending in a consonant takes the dot.
    if (open && lang == "ta") out.append(t.virama)
    return out.toString()
  }

  /** Tamil layout: a vowel key pressed after a consonant writes its vowel sign. */
  fun tamilKeys(raw: String): String {
    val vowels = "அஆஇஈஉஊஎஏஐஒஓஔ"; val signs = listOf("", "ா", "ி", "ீ", "ு", "ூ", "ெ", "ே", "ை", "ொ", "ோ", "ௌ")
    val out = StringBuilder()
    for (c in raw) {
      val i = vowels.indexOf(c)
      if (i >= 0 && out.isNotEmpty() && out.last() in 'க'..'ஹ') out.append(signs[i]) else out.append(c)
    }
    return out.toString()
  }
}
