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

  private fun LinearLayout.toggle(t: String, about: String, key: String) {
    addView(MaterialSwitch(context).apply {
      text = t; setTextAppearance(M.style.TextAppearance_Material3_BodyLarge); setPadding(0, dp(8), 0, 0)
      isChecked = prefs.getBoolean(key, true)
      setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean(key, v).apply() } }, LinearLayout.LayoutParams(-1, -2))
    text(about, M.style.TextAppearance_Material3_BodySmall, .7f)
  }

  private fun LinearLayout.slider(t: String, key: String, def: Int, from: Int, to: Int, unit: String) {
    val start = prefs.getInt(key, def).coerceIn(from, to)
    val label = text("$t: $start$unit", M.style.TextAppearance_Material3_BodyLarge)
    addView(Slider(context).apply {
      valueFrom = from.toFloat(); valueTo = to.toFloat(); stepSize = 1f; isTickVisible = false; value = start.toFloat()
      addOnChangeListener { _, v, _ -> label.text = "$t: ${v.toInt()}$unit"; prefs.edit().putInt(key, v.toInt()).apply() } })
  }

  private fun LinearLayout.layouts(title: String, lang: String, names: List<String>) {
    text(title, M.style.TextAppearance_Material3_BodyLarge)
    val group = RadioGroup(context)
    val chosen = prefs.getString("layout_$lang", "QWERTY")
    names.forEach { name ->
      group.addView(RadioButton(context).apply {
        id = View.generateViewId(); text = name; isChecked = name == chosen
        setOnClickListener { prefs.edit().putString("layout_$lang", name).apply() } }, LinearLayout.LayoutParams(-1, dp(48)))
    }
    addView(group)
  }

  override fun onCreate(s: Bundle?) {
    DynamicColors.applyToActivityIfAvailable(this)
    super.onCreate(s)
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(24), dp(16), dp(24)) }
    col.text("NheKey", M.style.TextAppearance_Material3_DisplaySmall)
    col.text("Bàn phím đa ngôn ngữ gọn nhẹ, không dùng mạng", M.style.TextAppearance_Material3_BodyMedium, .7f)
    col.card("Thiết lập") {
      status = text("", M.style.TextAppearance_Material3_BodyMedium)
      enable = button("Bật NheKey") { startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)) }
      choose = button("Chọn làm bàn phím") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
    }
    col.card("Gõ thử") {
      val field = TextInputLayout(context, null, M.attr.textInputOutlinedStyle).apply { hint = "Nhập ở đây để xem thay đổi" }
      field.addView(TextInputEditText(field.context))
      addView(field, LinearLayout.LayoutParams(-1, -2))
    }
    col.card("Cách gõ") {
      toggle("Vuốt để nhập từ", "Lướt ngón tay qua các chữ cái", "swipe")
      toggle("Phím w thành ư", "Tắt nếu muốn w đứng một mình vẫn là w", "wu")
      toggle("Hàng phím số", "Hiện dãy 0–9 phía trên chữ cái", "numbers")
      toggle("Rung khi gõ", "Phản hồi nhẹ mỗi lần chạm phím", "vibrate")
    }
    col.card("Ngôn ngữ") {
      val on = prefs.getStringSet("langs", setOf("vi", "en"))!!.toMutableSet()
      LANGS.forEach { (code, name) ->
        addView(CheckBox(context).apply {
          text = name; isChecked = code in on
          setOnCheckedChangeListener { _, checked ->
            if (checked) on.add(code) else on.remove(code)
            prefs.edit().putStringSet("langs", HashSet(on)).apply() } }, LinearLayout.LayoutParams(-1, dp(48)))
      }
    }
    col.card("Bố cục bàn phím") {
      LANGS.forEach { (code, name) ->
        val base = listOf("QWERTY", "AZERTY", "QWERTZ")
        layouts(name, code, if (code == "vi") base else base + "Dvorak")
      }
    }
    col.card("Kích thước") {
      slider("Chiều cao", "height", 80, 65, 110, "%")
      slider("Cỡ chữ", "font", 100, 80, 130, "%")
      slider("Khoảng trống dưới", "lift", 0, 0, 48, " dp")
    }
    col.card("Riêng tư") {
      text("Từ mới được học ngay trên máy, không học trong ô mật khẩu.", M.style.TextAppearance_Material3_BodyMedium, .7f)
      button("Xoá dữ liệu đã học", true) {
        MaterialAlertDialogBuilder(this@Settings).setTitle("Xoá dữ liệu đã học?").setMessage("Không thể hoàn tác.")
          .setNegativeButton("Huỷ", null)
          .setPositiveButton("Xoá") { _, _ -> getSharedPreferences("habit", 0).edit().clear().apply() }.show() }
    }
    col.card("Nguồn từ điển") {
      text("Từ điển: Wikipedia (CC BY-SA 4.0), OpenSubtitles (opensubtitles.org) qua OPUS, Tatoeba (CC BY 2.0 FR).", M.style.TextAppearance_Material3_BodySmall)
    }
    setContentView(ScrollView(this).apply { fitsSystemWindows = true; clipToPadding = false; addView(col) })
  }

  // The keyboard picker is a dialog, so refresh when focus returns.
  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    val on = getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.packageName == packageName }
    val used = android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)
      ?.startsWith("$packageName/") == true
    status.text = if (used) "Đã sẵn sàng. NheKey đang được dùng." else if (on) "Bước 2: chọn NheKey làm bàn phím." else "Bước 1: bật NheKey trong cài đặt."
    enable.visibility = if (on) View.GONE else View.VISIBLE
    choose.visibility = if (on && !used) View.VISIBLE else View.GONE
  }
}
