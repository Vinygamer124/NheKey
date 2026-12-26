package com.alex.nhekey
import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.*
import android.view.inputmethod.EditorInfo

class Key(val id: String, val r: RectF)

class Ime : InputMethodService() {
  private lateinit var dict: Dict
  private lateinit var board: Board
  private val prefs by lazy { getSharedPreferences("set", 0) }
  private var lang = "vi"; private var page = "abc"; private var shift = 0
  private var raw = ""; private var prev = ""; private var last = ""; private var private = false
  private var bar = listOf<String>(); private var clip: String? = null

  override fun onCreate() { super.onCreate(); dict = Dict(this); lang = prefs.getString("lang", "vi")!! }
  override fun onCreateInputView(): View = Board(this).also { board = it }

  override fun onStartInputView(e: EditorInfo, restarting: Boolean) {
    raw = ""; prev = ""; last = ""
    val cls = e.inputType and InputType.TYPE_MASK_CLASS
    val v = e.inputType and InputType.TYPE_MASK_VARIATION
    private = (cls == InputType.TYPE_CLASS_TEXT && v in listOf(128, 144, 224)) ||
      (cls == InputType.TYPE_CLASS_NUMBER && v == 16) || e.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
    page = if (cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_NUMBER) "pad" else "abc"
    shift = if (currentInputConnection?.getCursorCapsMode(e.inputType) != 0) 1 else 0
    val cm = getSystemService(ClipboardManager::class.java)
    clip = if (private) null else cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.takeIf { it.isNotBlank() }
    refresh()
  }
  // Cursor moved by the user: drop the composing word.
  override fun onUpdateSelection(a: Int, b: Int, s: Int, e: Int, cs: Int, ce: Int) {
    if (raw.isNotEmpty() && ce >= 0 && (s != ce || e != ce)) { raw = ""; currentInputConnection?.finishComposingText(); refresh() }
  }

  private fun shown() = if (lang == "vi" && !private) Telex.compose(raw) else raw
  private fun refresh() {
    bar = if (private || page == "pad") emptyList() else dict.suggest(lang, prev, shown())
    if (::board.isInitialized) board.invalidate()
  }
  private fun commit() {
    if (raw.isEmpty()) return
    val w = shown(); currentInputConnection.finishComposingText()
    if (!private) dict.learn(lang, prev, w)
    last = w; prev = w; raw = ""
  }
  private fun pick(w: String) {
    val s = if (shift > 0 || shown().firstOrNull()?.isUpperCase() == true) w.replaceFirstChar { it.uppercase() } else w
    currentInputConnection.commitText("$s ", 1)
    if (!private) dict.learn(lang, prev, s)
    prev = s; last = ""; raw = ""; shift = 0; refresh()
  }

  private fun press(id: String) {
    val ic = currentInputConnection ?: return
    when (id) {
      "shift" -> shift = (shift + 1) % 3
      "123", "#+=", "abc", "emoji" -> { commit(); page = id }
      "globe" -> { commit(); lang = if (lang == "vi") "en" else "vi"; prev = ""; prefs.edit().putString("lang", lang).apply() }
      "mic" -> getSystemService(android.view.inputmethod.InputMethodManager::class.java).enabledInputMethodList
        .firstOrNull { "voice" in it.id.lowercase() }?.let { switchInputMethod(it.id) }
      "del" -> if (raw.isNotEmpty()) { raw = raw.dropLast(1); ic.setComposingText(shown(), 1) } else {
        // Deleting a just-committed word takes back what was learned from it.
        if (last.isNotEmpty() && !private) { dict.learn(lang, "", last, -1); last = "" }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }
      "space" -> { commit(); ic.commitText(" ", 1) }
      "enter" -> { commit(); if (!sendDefaultEditorAction(true)) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) }
      else -> if (page == "abc" && id.length == 1 && id[0].isLetter()) {
        raw += if (shift > 0) id.uppercase() else id
        ic.setComposingText(shown(), 1); if (shift == 1) shift = 0
      } else { commit(); ic.commitText(id, 1); prev = "" }
    }
    refresh()
  }

  inner class Board(c: Context) : View(c) {
    private val d = resources.displayMetrics.density
    private val font = Typeface.createFromAsset(assets, "sf.ttf")
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textAlign = Paint.Align.CENTER }
    private var keys = listOf<Key>()
    private val path = ArrayList<Pair<Float, Float>>()
    private var down: Key? = null; private var swiping = false
    private val dark get() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val repeat = object : Runnable { override fun run() { press("del"); postDelayed(this, 60) } }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (324 * d).toInt())

    private fun layout() {
      val w = width / d; val out = ArrayList<Key>()
      fun add(id: String, x: Float, y: Float, kw: Float, kh: Float = 43f) =
        out.add(Key(id, RectF(x * d, y * d, (x + kw) * d, (y + kh) * d)))
      fun row(ids: List<String>, y: Float, kw: Float, x0: Float = (w - ids.size * (kw + 6) + 6) / 2) =
        ids.forEachIndexed { i, s -> add(s, x0 + i * (kw + 6), y, kw) }
      fun chars(s: String) = s.map { it.toString() }
      val u = (w - 12 - 54) / 10
      when (page) {
        "pad" -> "1 2 3 4 5 6 7 8 9 +*# 0 del".split(" ").forEachIndexed { i, s ->
          add(if (s == "+*#") "+" else s, 4 + i % 3 * (w - 2) / 3, 52f + i / 3 * 54, (w - 2) / 3 - 6, 48f) }
        "emoji" -> {
          "😂 👌 😭 😏 ✌️ 🙈 😑 ❤️ ☺️ 😩 😁 😉 😎 😴 😍 😊 💕 😳 😌 🎶 😄 😒 😘 😔 👍 💁 👀 😜".split(" ")
            .forEachIndexed { i, s -> add(s, 4 + i % 7 * (w - 8) / 7, 56f + i / 7 * 48, (w - 8) / 7) }
          add("abc", 6f, 254f, 60f); add("del", w - 56, 254f, 50f) }
        else -> {
          val rows = when (page) { "123" -> listOf("1234567890", "-/:;()₫&@\"")
            "#+=" -> listOf("[]{}#%^*+=", "_\\|~<>$¥€•")
            else -> listOf("qwertyuiop", "asdfghjkl", "zxcvbnm") }
          row(chars(rows[0]), 52f, u); row(chars(rows[1]), 106f, u)
          if (page == "abc") row(chars(rows[2]), 160f, u) else row(chars(".,?!'"), 160f, u * 1.35f)
          add(if (page == "abc") "shift" else if (page == "123") "#+=" else "123", 6f, 160f, u * 1.3f)
          add("del", w - 6 - u * 1.3f, 160f, u * 1.3f)
          val s = (w - 30) / 4
          add(if (page == "abc") "123" else "abc", 6f, 214f, s / 2); add("emoji", 12 + s / 2, 214f, s / 2)
          add("space", 18 + s, 214f, s * 2); add("enter", 24 + s * 3, 214f, s)
        }
      }
      if (page != "pad") { add("globe", 16f, 268f, 40f); add("mic", w - 56, 268f, 40f) }
      keys = out
    }

    override fun onDraw(c: Canvas) {
      layout()
      val bg = Color.parseColor(if (dark) "#2B2B2D" else "#D1D3D9")
      val face = Color.parseColor(if (dark) "#525255" else "#FFFFFF")
      val ink = if (dark) Color.WHITE else Color.BLACK
      p.color = bg; c.drawRoundRect(0f, 0f, width.toFloat(), height + 40 * d, 26 * d, 26 * d, p)
      fun text(s: String, x: Float, y: Float, size: Float, color: Int = ink) {
        p.color = color; p.textSize = size * d; c.drawText(s, x, y - (p.ascent() + p.descent()) / 2, p) }
      val paste = clip
      if (paste != null && raw.isEmpty()) {
        text("Dán", width / 2f, 15 * d, 16f)
        text(paste.replace('\n', ' ').take(36), width / 2f, 34 * d, 12f, Color.GRAY)
      } else bar.forEachIndexed { i, s ->
        text(s, width * (i * 2 + 1) / 6f, 25 * d, 17f)
        if (i > 0) c.drawRect(width * i / 3f, 12 * d, width * i / 3f + d, 38 * d, p.apply { color = 0x33888888 }) }
      for (k in keys) {
        val r = k.r; val x = r.centerX(); val y = r.centerY()
        val flat = k.id == "globe" || k.id == "mic" || page == "emoji" || (page == "pad" && k.id in listOf("+", "del"))
        if (!flat) { p.color = if (k == down) Color.GRAY else face; c.drawRoundRect(r, 9 * d, 9 * d, p) }
        when (k.id) {
          "globe", "mic" -> {
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f * d; p.color = Color.GRAY
            if (k.id == "globe") { c.drawCircle(x, y, 13 * d, p); c.drawOval(x - 6 * d, y - 13 * d, x + 6 * d, y + 13 * d, p); c.drawLine(x - 13 * d, y, x + 13 * d, y, p) }
            else { c.drawRoundRect(x - 5 * d, y - 14 * d, x + 5 * d, y + 3 * d, 5 * d, 5 * d, p); c.drawArc(x - 9 * d, y - 9 * d, x + 9 * d, y + 8 * d, 0f, 180f, false, p); c.drawLine(x, y + 8 * d, x, y + 13 * d, p) }
            p.style = Paint.Style.FILL }
          "shift" -> text(if (shift == 2) "⇪" else if (shift == 1) "⬆" else "⇧", x, y, 22f)
          "del" -> text("⌫", x, y, 22f)
          "enter" -> text("↵", x, y, 24f)
          "space" -> text(lang.uppercase(), r.right - 18 * d, r.bottom - 10 * d, 11f, Color.GRAY)
          "emoji" -> text("☺", x, y, 26f)
          "abc" -> text("ABC", x, y, 16f)
          "123", "#+=" -> text(k.id, x, y, 16f)
          else -> text(if (page == "abc" && shift > 0) k.id.uppercase() else k.id, x, y, if (page == "emoji") 30f else 23f)
        }
      }
      down?.takeIf { !swiping && it.id.length == 1 && page == "abc" }?.let {
        p.color = face; p.setShadowLayer(8 * d, 0f, 2 * d, 0x55000000)
        c.drawRoundRect(it.r.left - 8 * d, it.r.top - 50 * d, it.r.right + 8 * d, it.r.top, 12 * d, 12 * d, p); p.clearShadowLayer()
        text(if (shift > 0) it.id.uppercase() else it.id, it.r.centerX(), it.r.top - 25 * d, 34f) }
      if (swiping) { p.color = 0x99007AFF.toInt(); p.strokeWidth = 5 * d; p.strokeCap = Paint.Cap.ROUND
        path.zipWithNext { a, b -> c.drawLine(a.first, a.second, b.first, b.second, p) } }
    }

    private fun hit(x: Float, y: Float) = keys.firstOrNull { x >= it.r.left - 3 * d && x <= it.r.right + 3 * d && y >= it.r.top - 5 * d && y <= it.r.bottom + 5 * d }

    override fun onTouchEvent(e: MotionEvent): Boolean {
      val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
          down?.let { removeCallbacks(repeat); if (it.id != "del") press(it.id) } // fast two-thumb typing
          swiping = false; path.clear(); path.add(x to y)
          if (y < 50 * d) {
            down = null
            val paste = clip
            if (paste != null && raw.isEmpty()) { commit(); currentInputConnection.commitText(paste, 1); clip = null; refresh() }
            else bar.getOrNull((x * 3 / width).toInt())?.let(::pick)
          } else {
            down = hit(x, y)
            if (down != null && prefs.getBoolean("vibrate", true)) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            if (down?.id == "del") { press("del"); postDelayed(repeat, 400) }
          }
        }
        MotionEvent.ACTION_MOVE -> {
          val k = down
          if (e.pointerCount == 1 && k != null && page == "abc" && !private && k.id.length == 1 && prefs.getBoolean("swipe", true)) {
            path.add(e.x to e.y)
            if (!k.r.contains(e.x, e.y) && kotlin.math.hypot(e.x - path[0].first, e.y - path[0].second) > 40 * d) swiping = true
          }
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
          // Only the latest finger owns `down`.
          removeCallbacks(repeat)
          val k = down; down = null
          if (swiping) {
            swiping = false; commit()
            val at = keys.filter { it.id.length == 1 }.associate { it.id[0] to (it.r.centerX() to it.r.centerY()) }
            val found = dict.swipe(lang, prev, path, at, width / 10f)
            if (found.isNotEmpty()) { pick(found[0]); bar = found; prev = found[0] }
          } else if (k != null && k.id != "del") press(k.id)
        }
        MotionEvent.ACTION_CANCEL -> { removeCallbacks(repeat); down = null; swiping = false }
      }
      invalidate(); return true
    }
  }
}
