package com.alex.nhekey
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch

class Settings : AppCompatActivity() {
  override fun onCreate(s: Bundle?) {
    super.onCreate(s)
    val pad = (20 * resources.displayMetrics.density).toInt()
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
    val prefs = getSharedPreferences("set", 0)
    fun label(t: String, size: Float): Unit = col.addView(TextView(this).apply { text = t; textSize = size; setPadding(0, pad / 2, 0, pad / 2) })
    fun button(t: String, run: () -> Unit) = col.addView(MaterialButton(this).apply { text = t; setOnClickListener { run() } })
    fun toggle(t: String, key: String) = col.addView(MaterialSwitch(this).apply {
      text = t; isChecked = prefs.getBoolean(key, true)
      setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean(key, v).apply() } })
    label("NheKey", 28f)
    button("1. Bật bàn phím") { startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)) }
    button("2. Chọn NheKey") { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
    toggle("Vuốt để nhập từ", "swipe")
    toggle("Hiện hàng phím số", "numbers")
    toggle("Phím w đơn gõ thành ư", "wu")
    toggle("Rung khi gõ", "vibrate")
    fun slider(t: String, key: String, def: Int, from: Int, to: Int) {
      label(t, 14f)
      col.addView(com.google.android.material.slider.Slider(this).apply {
        valueFrom = from.toFloat(); valueTo = to.toFloat(); stepSize = 1f
        value = prefs.getInt(key, def).coerceIn(from, to).toFloat()
        addOnChangeListener { _, v, _ -> prefs.edit().putInt(key, v.toInt()).apply() } })
    }
    slider("Chiều cao bàn phím (%)", "height", 80, 65, 110)
    slider("Cỡ chữ trên phím (%)", "font", 100, 80, 130)
    slider("Khoảng trống phía dưới (dp)", "lift", 0, 0, 48)
    col.addView(EditText(this).apply { hint = "Gõ thử ở đây" })
    button("Xoá dữ liệu đã học") { getSharedPreferences("habit", 0).edit().clear().apply() }
    label("Từ điển tiếng Việt và tiếng Anh được tạo từ Wikipedia tiếng Việt (vi.wikipedia.org) và English Wikipedia (en.wikipedia.org), dữ liệu 01/12/2026, giấy phép CC BY-SA 4.0.", 13f)
    setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(col) })
  }
}
