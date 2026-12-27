package com.alex.nhekey
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color

/** Theme choice: colours of the board, keys and highlights. */
object Look {
  val ACCENTS = listOf("#007AFF", "#2E9E5B", "#8B5CF6", "#F57C00", "#E0457B")
  fun dark(c: Context, p: SharedPreferences) = when (p.getInt("theme", 0)) {
    1 -> false; 2, 3 -> true
    else -> c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES }
  private fun black(p: SharedPreferences) = p.getInt("theme", 0) == 3
  fun board(c: Context, p: SharedPreferences) = Color.parseColor(if (black(p)) "#000000" else if (dark(c, p)) "#2B2B2D" else "#D1D3D9")
  fun face(c: Context, p: SharedPreferences) = Color.parseColor(if (black(p)) "#1F1F21" else if (dark(c, p)) "#525255" else "#FFFFFF")
  fun accent(p: SharedPreferences) = Color.parseColor(ACCENTS[p.getInt("accent", 0).coerceIn(0, ACCENTS.size - 1)])
}
