package com.alex.nhekey
import android.graphics.Paint

object Emoji {
  val tabs = listOf("clock", "emoji", "person", "paw", "food", "ball", "car", "bulb", "heart", "flag")
  private fun range(vararg r: Int) = (r.indices step 2).flatMap { i -> (r[i]..r[i + 1]).map { String(Character.toChars(it)) } }
  private val all: List<List<String>> by lazy {
    val paint = Paint()
    listOf(
      range(0x1F600, 0x1F644, 0x1F910, 0x1F917, 0x1F920, 0x1F92F, 0x1F970, 0x1F97A),
      range(0x1F446, 0x1F450, 0x1F918, 0x1F91F, 0x1F932, 0x1F93E, 0x1F466, 0x1F487, 0x1F645, 0x1F64F, 0x1F4AA, 0x1F4AA),
      range(0x1F400, 0x1F43E, 0x1F980, 0x1F9AE, 0x1F330, 0x1F344),
      range(0x1F345, 0x1F37F, 0x1F950, 0x1F96F),
      range(0x26BD, 0x26BE, 0x1F380, 0x1F3D3, 0x1F3AE, 0x1F3B2),
      range(0x1F680, 0x1F6C5, 0x1F3D4, 0x1F3F0, 0x1F30D, 0x1F320),
      range(0x1F4A1, 0x1F4A1, 0x1F4B0, 0x1F4FD, 0x1F507, 0x1F53D, 0x1F9F0, 0x1F9FF),
      "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 ✨ ⭐ 🌟 💯 ✅ ❌ ❗ ❓ ⚠️ 🔥 💢 💤 💬 ♻️ ➕ ➖ ✖️ ➗".split(" "),
      "VN US GB JP KR CN FR DE RU IT ES TH SG MY ID PH IN CA AU BR LA KH".split(" ")
        .map { c -> c.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("") }
    ).map { list -> list.filter(paint::hasGlyph) }
  }
  fun list(tab: Int, recent: List<String>) = if (tab == 0) recent else all[tab - 1]
}
