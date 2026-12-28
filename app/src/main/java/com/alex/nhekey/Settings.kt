package com.alex.nhekey
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.R as M
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class Settings : AppCompatActivity() {
  private val prefs by lazy { getSharedPreferences("set", 0) }
  private lateinit var status: TextView
  private lateinit var enable: MaterialButton
  private lateinit var choose: MaterialButton
  private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

  private fun LinearLayout.text(t: String, style: Int, alpha: Float = 1f) = TextView(context).also {
    it.text = t; it.setTextAppearance(style); it.alpha = alpha; it.setPadding(0, dp(4), 0, dp(4)); addView(it) }

  private fun LinearLayout.card(title: String, fill: LinearLayout.() -> Unit) {
    val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(16), dp(20), dp(16)) }
    box.text(title, M.style.TextAppearance_Material3_TitleMedium)
    box.fill()
    val card = MaterialCardView(context, null, M.attr.materialCardViewFilledStyle).apply { radius = dp(24).toFloat(); addView(box) }
    addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
  }

  private fun LinearLayout.button(t: String, outlined: Boolean = false, run: () -> Unit) =
    (if (outlined) MaterialButton(context, null, M.attr.materialButtonOutlinedStyle) else MaterialButton(context)).also {
      it.text = t; it.setOnClickListener { run() }; addView(it, LinearLayout.LayoutParams(-1, -2)) }

  private fun LinearLayout.toggle(t: Int, key: String, def: Boolean = true) = MaterialSwitch(context).also {
    it.setText(t); it.setTextAppearance(M.style.TextAppearance_Material3_BodyLarge)
    it.isChecked = prefs.getBoolean(key, def)
    it.setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean(key, v).apply() }
    addView(it, LinearLayout.LayoutParams(-1, dp(52)))
  }

  private fun LinearLayout.slider(t: String, key: String, def: Int, from: Int, to: Int, unit: String) {
    val start = prefs.getInt(key, def).coerceIn(from, to)
    val label = text("$t: $start$unit", M.style.TextAppearance_Material3_BodyLarge)
    addView(Slider(context).apply {
      valueFrom = from.toFloat(); valueTo = to.toFloat(); stepSize = 1f; isTickVisible = false; value = start.toFloat()
      addOnChangeListener { _, v, _ -> label.text = "$t: ${v.toInt()}$unit"; prefs.edit().putInt(key, v.toInt()).apply() } })
  }

  private fun LinearLayout.choice(title: Int, key: String, names: List<String>) {
    fun label() = "${getString(title)}  ·  ${names[prefs.getInt(key, 0).coerceIn(0, names.size - 1)]}"
    lateinit var b: MaterialButton
    b = button(label(), true) {
      MaterialAlertDialogBuilder(this@Settings).setTitle(title)
        .setSingleChoiceItems(names.toTypedArray(), prefs.getInt(key, 0)) { dialog, i ->
          prefs.edit().putInt(key, i).apply(); b.text = label(); dialog.dismiss() }
        .show()
    }
  }

  private val background by lazy { java.io.File(filesDir, "background.jpg") }
  private val pickImage = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
    if (uri == null) return@registerForActivityResult
    runCatching {
      fun open() = contentResolver.openInputStream(uri)!!
      val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
      open().use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
      var sample = 1
      while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
      val picture = open().use { android.graphics.BitmapFactory.decodeStream(it, null,
        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) }!!
      background.outputStream().use { picture.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
    }
  }

  /** Shows the real keyboard (NheKey must be the chosen one) with a handle that resizes it live. */
  private fun showResize() {
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
    val field = android.widget.EditText(this).apply { hint = "Gõ thử ở đây" }
    fun label() = "⇕  Kéo lên hoặc xuống  ·  ${prefs.getInt("height", 80)}%"
    val handle = TextView(this).apply { text = label(); gravity = android.view.Gravity.CENTER; textSize = 16f }
    var startY = 0f; var start = 80
    handle.setOnTouchListener { v, e ->
      if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
        startY = e.rawY; start = prefs.getInt("height", 80); v.parent.requestDisallowInterceptTouchEvent(true)
      } else if (e.actionMasked == android.view.MotionEvent.ACTION_MOVE) {
        // The keyboard is about 310 dp tall at 100 %, so the top edge follows the finger.
        val value = (start + (startY - e.rawY) / resources.displayMetrics.density / 3.1f).toInt().coerceIn(65, 110)
        if (value != prefs.getInt("height", 80)) { prefs.edit().putInt("height", value).apply(); handle.text = label() }
      }
      true
    }
    box.addView(handle, LinearLayout.LayoutParams(-1, dp(56))); box.addView(field)
    val dialog = MaterialAlertDialogBuilder(this).setView(box).setPositiveButton("Xong", null)
      .setOnDismissListener { recreate() }.create()
    dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
      android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    dialog.show(); field.requestFocus()
  }

  private fun setShortcut(short: String, long: String) {
    val kept = prefs.getString("short", "")!!.lines().filter { '=' in it && it.substringBefore('=') != short }
    prefs.edit().putString("short", (kept + "$short=$long").joinToString("\n")).apply()
  }

  private fun showShortcuts() {
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(8)) }
    fun field(hint: String) = android.widget.EditText(this).also { it.hint = hint; it.isSingleLine = true; box.addView(it) }
    val short = field("Viết tắt (vd: sv)"); val long = field("Thay bằng (vd: sinh viên)")
    val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    fun fill() {
      list.removeAllViews()
      shortcuts(prefs).toSortedMap().forEach { (k, v) -> list.button("$k → $v  ✕", true) { setShortcut(k, ""); fill() } }
    }
    box.button("Thêm") {
      val k = short.text.toString().trim().lowercase(); val v = long.text.toString().trim()
      if (k.isNotEmpty() && v.isNotEmpty() && '=' !in k && ' ' !in k) { setShortcut(k, v); short.setText(""); long.setText(""); fill() }
    }
    box.addView(list); fill()
    MaterialAlertDialogBuilder(this).setTitle("Từ viết tắt").setView(android.widget.ScrollView(this).apply { addView(box) })
      .setPositiveButton("Xong", null).show()
  }

  /** One row per enabled language only; tap it to change that language's layout. */
  private fun showLanguages(list: LinearLayout, vietnamese: View) {
    val on = enabledLangs(this)
    vietnamese.visibility = if ("vi" in on) View.VISIBLE else View.GONE
    list.removeAllViews()
    on.forEach { code ->
      val name = LANGS.getValue(code)
      val chosen = Keys.chosen(code, prefs.getString("layout_$code", null))
      list.button("$name  ·  $chosen", true) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(8)) }
        val dialog = MaterialAlertDialogBuilder(this).setTitle(getString(R.string.layout, name))
          .setView(android.widget.ScrollView(this).apply { addView(box) }).create()
        Keys.of(code).forEach { (layout, rows) ->
          val pick = { prefs.edit().putString("layout_$code", layout).apply(); dialog.dismiss(); showLanguages(list, vietnamese) }
          box.button(if (layout == chosen) "✓ $layout" else layout, layout != chosen, pick)
          box.addView(Preview(this, rows).apply { setOnClickListener { pick() } },
            LinearLayout.LayoutParams(-1, dp(if (rows.size == 4) 148 else 118)).apply { bottomMargin = dp(16) })
        }
        dialog.show()
      }
    }
  }

  private fun pickLanguages(list: LinearLayout, vietnamese: View) {
    val codes = LANGS.keys.toList()
    val on = enabledLangs(this)
    val checked = BooleanArray(codes.size) { codes[it] in on }
    MaterialAlertDialogBuilder(this).setTitle(R.string.languages)
      .setMultiChoiceItems(LANGS.values.toTypedArray(), checked) { _, i, v -> checked[i] = v }
      .setNegativeButton(R.string.cancel, null)
      .setPositiveButton(R.string.ok) { _, _ ->
        val picked = codes.filterIndexed { i, _ -> checked[i] }.toSet()
        if (picked.isNotEmpty()) prefs.edit().putStringSet("langs", picked).apply()
        showLanguages(list, vietnamese) }
      .show()
  }

  override fun onCreate(s: Bundle?) {
    DynamicColors.applyToActivityIfAvailable(this)
    super.onCreate(s)
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(24), dp(16), dp(24)) }
    col.text("NheKey", M.style.TextAppearance_Material3_DisplaySmall)
    col.card(getString(R.string.setup)) {
      status = text("", M.style.TextAppearance_Material3_BodyMedium)
      enable = button(getString(R.string.enable)) { startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)) }
      choose = button(getString(R.string.choose)) { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
    }
    col.card(getString(R.string.try_title)) {
      val field = TextInputLayout(context, null, M.attr.textInputOutlinedStyle).apply { hint = getString(R.string.try_hint) }
      field.addView(TextInputEditText(field.context))
      addView(field, LinearLayout.LayoutParams(-1, -2))
    }
    val vietnamese = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    vietnamese.toggle(R.string.wu, "wu")
    vietnamese.text(getString(R.string.wu_about), M.style.TextAppearance_Material3_BodySmall, .7f)
    col.card(getString(R.string.languages)) {
      val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
      addView(list)
      button(getString(R.string.manage)) { pickLanguages(list, vietnamese) }
      showLanguages(list, vietnamese)
    }
    col.card(getString(R.string.typing)) {
      toggle(R.string.swipe, "swipe")
      toggle(R.string.expand, "expand")
      toggle(R.string.numbers, "numbers")
      toggle(R.string.vibrate, "vibrate")
      addView(vietnamese)
    }
    col.card(getString(R.string.appearance)) {
      choice(R.string.theme, "theme", listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark, R.string.theme_black).map(::getString))
      choice(R.string.accent, "accent", listOf(R.string.blue, R.string.green, R.string.purple, R.string.orange, R.string.pink).map(::getString))
      toggle(R.string.borders, "borders")
      button(getString(R.string.pick_image)) { pickImage.launch("image/*") }
      button(getString(R.string.remove_image), true) { this@Settings.background.delete() }
    }
    col.card(getString(R.string.arrangement)) {
      choice(R.string.one_hand, "onehand", listOf(R.string.off, R.string.left, R.string.right).map(::getString))
      toggle(R.string.split, "split", false)
      text(getString(R.string.pad_hint), M.style.TextAppearance_Material3_BodySmall, .7f)
    }
    col.card(getString(R.string.size)) {
      slider(getString(R.string.height), "height", 80, 65, 110, "%")
      button("Kéo để chỉnh trên bàn phím thật", true) { showResize() }
      slider(getString(R.string.font), "font", 100, 80, 130, "%")
      slider(getString(R.string.lift), "lift", 0, 0, 48, " dp")
    }
    col.card("Từ viết tắt") {
      text("Gõ từ viết tắt rồi nhấn cách. Chạm một mục để xóa.", M.style.TextAppearance_Material3_BodyMedium, .7f)
      button("Thêm và xem danh sách") { showShortcuts() }
    }
    col.text(getString(R.string.sources) + ": Wikipedia (CC BY-SA 4.0), OpenSubtitles (opensubtitles.org) / OPUS, Tatoeba (CC BY 2.0 FR).",
      M.style.TextAppearance_Material3_BodySmall, .6f)
    setContentView(ScrollView(this).apply { fitsSystemWindows = true; clipToPadding = false; addView(col) })
  }

  // The keyboard picker is a dialog, so refresh when focus returns.
  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    val on = getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.packageName == packageName }
    val used = android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)
      ?.startsWith("$packageName/") == true
    status.setText(if (used) R.string.ready else if (on) R.string.step2 else R.string.step1)
    enable.visibility = if (on) View.GONE else View.VISIBLE
    choose.visibility = if (on && !used) View.VISIBLE else View.GONE
  }
}
