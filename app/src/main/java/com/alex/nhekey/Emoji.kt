package com.alex.nhekey
import android.content.res.AssetManager
import android.graphics.Paint

/** Emoji 17.0 from Unicode's emoji-test.txt, one line of assets/emoji.txt per tab, without skin tones. */
object Emoji {
  val tabs = listOf("clock", "emoji", "person", "paw", "food", "ball", "car", "bulb", "heart", "flag")
  private var lines = listOf<String>()
  private var skin = mapOf<String, List<String>>()
  /** The plain emoji followed by its five skin tones, or null if it has none this device can draw. */
  fun tones(e: String) = skin[e]?.filter(paint::hasGlyph)?.takeIf { it.size > 1 }
  private val cache = HashMap<Int, List<String>>()
  private val paint = Paint()
  fun load(assets: AssetManager) {
    if (lines.isNotEmpty()) return
    lines = assets.open("emoji.txt").bufferedReader().readLines()
    skin = assets.open("tones.txt").bufferedReader().readLines().map { it.split(' ') }.associateBy { it[0] }
  }
  /** Emoji this device's font cannot draw are left out. Checked once per tab. */
  fun list(tab: Int, recent: List<String>): List<String> = if (tab == 0) recent else
    cache.getOrPut(tab) { lines[tab - 1].split(' ').filter(paint::hasGlyph) }
}
