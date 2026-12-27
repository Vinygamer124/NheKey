package com.alex.nhekey
import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.os.Build
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.*
import android.widget.OverScroller
import android.view.inputmethod.EditorInfo

class Key(val id: String, val r: RectF)

class Ime : InputMethodService() {
  private lateinit var dict: Dict
  private lateinit var board: Board
  private val prefs by lazy { getSharedPreferences("set", 0) }
  private var lang = "vi"; private var page = "abc"; private var shift = 0
  private var raw = ""; private var prev = ""
    set(v) { dict.before = if (v.isEmpty()) "" else field; field = v }
   private var last = ""; private var private = false
  private var autoSpace = false; private var glide = false; private var gap = false; private var lastRaw = ""; private var bar = listOf<String>(); private var clip: String? = null

  private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
  private val main = android.os.Handler(android.os.Looper.getMainLooper())
  @Volatile private var ticket = 0
  override fun onCreate() {
    super.onCreate(); dict = Dict(this); lang = prefs.getString("lang", "vi")!!.takeIf { it in LANGS } ?: "vi"
    val first = lang
    worker.execute { dict.prefixes(first) } // others load when first switched to
  }
  override fun onDestroy() { worker.shutdown(); super.onDestroy() }
  override fun onCreateInputView(): View = Board(this).also { board = it }

  override fun onStartInputView(e: EditorInfo, restarting: Boolean) {
    raw = ""; prev = ""; last = ""; glide = false
    Telex.wToU = prefs.getBoolean("wu", true)
    val cls = e.inputType and InputType.TYPE_MASK_CLASS
    val v = e.inputType and InputType.TYPE_MASK_VARIATION
    private = (cls == InputType.TYPE_CLASS_TEXT && v in listOf(128, 144, 224)) ||
      (cls == InputType.TYPE_CLASS_NUMBER && v == 16) || e.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
    page = if (cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_NUMBER) "pad" else "abc"
    shift = if (currentInputConnection?.getCursorCapsMode(e.inputType) != 0) 1 else 0
    val cm = getSystemService(ClipboardManager::class.java)
    val at = cm.primaryClipDescription?.timestamp ?: 0L
    val stale = at == prefs.getLong("pasted", -1) || System.currentTimeMillis() - at > 180_000
    clip = if (private || stale) null else cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.takeIf { it.isNotBlank() }
    tintNavigationBar()
    if (::board.isInitialized) board.requestLayout()
    refresh()
  }
  private fun tintNavigationBar() {
    val w = window.window ?: return
    val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    w.navigationBarColor = Color.parseColor(if (dark) "#2B2B2D" else "#D1D3D9")
    if (Build.VERSION.SDK_INT >= 29) w.isNavigationBarContrastEnforced = false
    if (Build.VERSION.SDK_INT >= 30) {
      val light = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
      w.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
    }
  }
  // Cursor moved by the user: drop the composing word.
  override fun onUpdateSelection(a: Int, b: Int, s: Int, e: Int, cs: Int, ce: Int) {
    if (raw.isNotEmpty() && ce >= 0 && (s != ce || e != ce)) { raw = ""; currentInputConnection?.finishComposingText(); refresh() }
  }

  private fun letters() = Keys.rows(prefs.getString("layout_$lang", "QWERTY"))

  private fun shown() = if (lang == "vi" && !private) Telex.compose(raw) else raw
  private fun refresh() {
    val id = ++ticket
    if (private || page == "pad") bar = emptyList() else {
      val l = lang; val p = prev; val q = shown()
      worker.execute {
        if (id != ticket) return@execute // a newer key press replaced this one
        val result = dict.suggest(l, p, q)
        main.post { if (id == ticket) { bar = result; if (::board.isInitialized) board.invalidate() } }
      }
    }
    if (::board.isInitialized) board.invalidate()
  }
  private var keep = false // the user undid a correction: leave this word alone
  private fun commit(correct: Boolean = false) {
    if (raw.isEmpty()) return
    var w = shown()
    if (correct && !private && !keep && !glide) {
      dict.fix(lang, letters(), prev, raw, w) { if (lang == "vi") Telex.compose(it) else it }?.let {
        w = it; currentInputConnection.setComposingText(w, 1) }
    }
    keep = false
    currentInputConnection.finishComposingText()
    if (!private) dict.learn(lang, prev, w)
    last = w; lastRaw = raw; prev = w; raw = ""
  }
  private fun glideWord(word: String) {
    val ic = currentInputConnection
    commit()
    val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
    gap = before.isNotEmpty() && !before[0].isWhitespace() && before[0] !in "([{\""
    if (gap) ic.commitText(" ", 1)
    val w = if (shift > 0) word.replaceFirstChar { it.uppercase() } else word
    raw = if (lang == "vi") Telex.toRaw(w) else w
    ic.setComposingText(shown(), 1); glide = true
    if (shift == 1) shift = 0
  }
  private fun pick(w: String) {
    glide = false
    val s = if (shift > 0 || shown().firstOrNull()?.isUpperCase() == true) w.replaceFirstChar { it.uppercase() } else w
    currentInputConnection.commitText("$s ", 1)
    if (!private) dict.learn(lang, prev, s)
    prev = s; last = ""; raw = ""; shift = 0; autoSpace = true; refresh()
  }

  private fun press(id: String) {
    val ic = currentInputConnection ?: return
    if (autoSpace && (id == "," || id == ".") && ic.getTextBeforeCursor(1, 0)?.toString() == " ") ic.deleteSurroundingText(1, 0)
    autoSpace = false
    val letter = page == "abc" && id.length == 1 && id[0].isLetter()
    if (glide && raw.isNotEmpty()) {
      if (id == "del") { // remove the whole swiped word
        raw = ""; ic.commitText("", 1); if (gap) ic.deleteSurroundingText(1, 0)
        glide = false; refresh(); return }
      if (letter && lang != "vi") { commit(); ic.commitText(" ", 1) }
    }
    val wasGlide = glide
    if (id != "shift") glide = false
    when (id) {
      "shift" -> shift = (shift + 1) % 3
      "123", "#+=", "abc", "emoji" -> { commit(); page = id }
      "globe" -> { commit()
        val on = LANGS.keys.filter { it in prefs.getStringSet("langs", setOf("vi", "en"))!! }.ifEmpty { listOf("vi") }
        lang = on[(on.indexOf(lang) + 1) % on.size]; prev = ""; prefs.edit().putString("lang", lang).apply()
        val next = lang; worker.execute { dict.prefixes(next) } }
      "mic" -> getSystemService(android.view.inputmethod.InputMethodManager::class.java).enabledInputMethodList
        .firstOrNull { "voice" in it.id.lowercase() }?.let { switchInputMethod(it.id) }
      "del" -> if (raw.isNotEmpty()) { raw = if (lang == "vi" && !private) Telex.toRaw(shown().dropLast(1)) else raw.dropLast(1); ic.setComposingText(shown(), 1) } else {
        // Deleting the space after a typed word reopens it for editing.
        val word = last
        if (word.isNotEmpty() && ic.getTextBeforeCursor(word.length + 1, 0)?.toString() == "$word ") {
          if (!private) dict.learn(lang, "", word, -1)
          ic.deleteSurroundingText(word.length + 1, 0); raw = lastRaw; keep = shown() != word; ic.setComposingText(shown(), 1)
        } else sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        last = "" }
      "space" -> { commit(correct = !wasGlide); ic.commitText(" ", 1) }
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
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.createFromAsset(c.assets, "sf.ttf"); textAlign = Paint.Align.CENTER }
    private val ep = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var keys = listOf<Key>()
    private val path = ArrayList<Pair<Float, Float>>()
    private var down: Key? = null; private var swiping = false
    private var tab = 1; private var scroll = 0f; private var startY = 0f; private var lastY = 0f
    private var owner = -1; private var micArmed = false; private var inGrid = false; private var scrolled = false
    private val scroller = OverScroller(c); private var velocity: VelocityTracker? = null
    private val dark get() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val h get() = prefs.getInt("height", 80) / 100f
    private val fs get() = prefs.getInt("font", 100) / 100f
    private val lift get() = prefs.getInt("lift", 0) * d
    private val numbers get() = if (prefs.getBoolean("numbers", true)) 46 else 0
    private val repeat = object : Runnable { override fun run() { press("del"); postDelayed(this, 60) } }
    private val longComma = Runnable { down = null; press("emoji"); invalidate() }
    private val recent get() = prefs.getString("recent", "")!!.split(' ').filter { it.isNotEmpty() }
    private val gridTop get() = 44 * d * h
    private val gridBottom get() = (214 + numbers) * d * h

    private var inset = 0
    // Android 15+ draws the keyboard behind the navigation bar.
    override fun onApplyWindowInsets(i: WindowInsets): WindowInsets {
      if (Build.VERSION.SDK_INT >= 35) { inset = i.getInsets(WindowInsets.Type.navigationBars()).bottom; requestLayout() }
      return super.onApplyWindowInsets(i)
    }
    override fun onMeasure(wSpec: Int, hSpec: Int) = setMeasuredDimension(MeasureSpec.getSize(wSpec), ((266 + numbers) * d * h + lift).toInt() + inset)

    private fun maxScroll() = maxOf(0f, (Emoji.list(tab, recent).size + 7) / 8 * 46 * d * h - (gridBottom - gridTop))
    override fun computeScroll() { if (scroller.computeScrollOffset()) { scroll = scroller.currY.toFloat(); invalidate() } }

    private fun layout() {
      val w = width / d; val out = ArrayList<Key>(); val n = numbers
      fun add(id: String, x: Float, y: Float, kw: Float, kh: Float = 48f) =
        out.add(Key(id, RectF(x * d, y * d * h, (x + kw) * d, (y + kh) * d * h)))
      fun row(s: String, y: Float, kw: Float, kh: Float = 48f) {
        val x0 = (w - s.length * (kw + 4) + 4) / 2
        s.forEachIndexed { i, ch -> add(ch.toString(), x0 + i * (kw + 4), y, kw, kh) }
      }
      val u = (w - 44) / 10
      fun bottom(first: String) {
        val s = (w - 28) / 10; var x = 4f
        listOf(first to 1.4f, "," to 1f, "globe" to 1f, "space" to 4.2f, "." to 1f, "enter" to 1.4f)
          .forEach { (id, m) -> add(id, x, 214f + n, s * m); x += s * m + 4 }
      }
      when (page) {
        "pad" -> "1 2 3 4 5 6 7 8 9 + 0 del".split(" ").forEachIndexed { i, s ->
          add(s, 4 + i % 3 * (w - 2) / 3, 52f + i / 3 * (52 + n / 4f), (w - 2) / 3 - 6, 46f) }
        "emoji" -> {
          add("abc", 6f, 218f + n, 52f); add("del", w - 58, 218f + n, 52f)
          Emoji.tabs.forEachIndexed { i, t -> add("tab$i:$t", 62 + i * (w - 124) / 10, 222f + n, (w - 124) / 10, 34f) } }
        "abc" -> {
          if (n > 0) row("1234567890", 50f, u, 42f)
          val (top, mid, low) = letters()
          row(top, 52f + n, u); row(mid, 106f + n, u)
          // A long third row (Dvorak) gets narrower keys so it clears shift and delete.
          val side = if (low.length > 7) u * 1.1f else u * 1.3f
          row(low, 160f + n, minOf(u, (w - 2 * side - 16 - 4 * (low.length - 1)) / low.length))
          add("shift", 4f, 160f + n, side); add("del", w - 4 - side, 160f + n, side); bottom("123") }
        else -> {
          val ys = if (n > 0) listOf(50f, 52f + n, 106f + n, 160f + n) else listOf(52f, 106f, 160f)
          val rows = if (page == "123") listOf("1234567890", "@#₫_&-+()/", "*\"':;!?%=~")
            else listOf("1234567890", "[]{}<>^|\\•", "$€¥£°©®×÷§")
          val shown = if (n > 0) rows else rows.drop(if (page == "123") 0 else 1).take(2)
          shown.forEachIndexed { i, r -> row(r, ys[i], u, if (n > 0 && i == 0) 42f else 48f) }
          add(if (page == "123") "#+=" else "123", 4f, ys.last(), u * 1.3f); add("del", w - 4 - u * 1.3f, ys.last(), u * 1.3f)
          row(if (page != "123") "«»“”±√" else if (n > 0) "…`–·¿¡" else "\"':;!?", ys.last(), u)
          bottom("abc") }
      }
      keys = out
    }

    override fun onDraw(c: Canvas) {
      layout()
      val face = Color.parseColor(if (dark) "#525255" else "#FFFFFF")
      val ink = if (dark) Color.WHITE else Color.BLACK
      p.color = Color.parseColor(if (dark) "#2B2B2D" else "#D1D3D9")
      c.drawRoundRect(0f, 0f, width.toFloat(), height + 40 * d, 26 * d, 26 * d, p)
      fun text(t: String, x: Float, y: Float, size: Float, color: Int = ink) {
        p.color = color; p.textSize = size * d * fs; c.drawText(t, x, y - (p.ascent() + p.descent()) / 2, p) }
      if (page == "emoji") {
        val list = Emoji.list(tab, recent); val cw = width / 8f; val ch = 46 * d * h
        ep.textSize = 29 * d * minOf(1f, h * 1.1f)
        c.save(); c.clipRect(0f, gridTop, width.toFloat(), gridBottom)
        list.forEachIndexed { i, e ->
          val y = gridTop + i / 8 * ch - scroll
          if (y > gridTop - ch && y < gridBottom) c.drawText(e, i % 8 * cw + cw / 2, y + 34 * d * h, ep) }
        c.restore()
        text(if (list.isEmpty()) "Chưa có emoji gần đây" else "Emoji", width / 2f, 24 * d * h, 14f, Color.GRAY)
      } else {
        val paste = clip; val barWidth = width - 48 * d
        if (paste != null && raw.isEmpty()) {
          text("Dán", barWidth / 2, 15 * d * h, 15f)
          text(paste.replace('\n', ' ').take(32), barWidth / 2, 34 * d * h, 12f, Color.GRAY)
        } else bar.forEachIndexed { i, t ->
          text(t, barWidth * (i * 2 + 1) / 6, 25 * d * h, 17f)
          if (i > 0) c.drawRect(barWidth * i / 3, 12 * d * h, barWidth * i / 3 + d, 38 * d * h, p.apply { color = 0x33888888 }) }
        icon(c, "mic", width - 26 * d, 25 * d * h, ink)
      }
      for (k in keys) {
        val r = k.r; val x = r.centerX(); val y = r.centerY()
        if (k.id.startsWith("tab")) {
          val active = k.id.substring(3).substringBefore(':').toInt() == tab
          c.save(); c.scale(.75f, .75f, x, y); icon(c, k.id.substringAfter(':'), x, y, if (active) 0xFF4C8DFF.toInt() else Color.GRAY); c.restore()
          continue
        }
        p.color = if (k == down) Color.GRAY else face; c.drawRoundRect(r, 9 * d, 9 * d, p)
        when (k.id) {
          "globe", "shift", "del", "enter" -> icon(c, k.id, x, y, ink)
          "space" -> text(LANGS.getValue(lang), x, y, 14f, Color.GRAY)
          "," -> { c.save(); c.scale(.5f, .5f, x, r.top + 10 * d * h); icon(c, "emoji", x, r.top + 10 * d * h, ink); c.restore(); text(",", x, y + 3 * d * h, 20f) }
          "abc" -> text("ABC", x, y, 15f)
          "123" -> text("?123", x, y, 15f)
          "#+=" -> text("#+=", x, y, 15f)
          else -> text(if (page == "abc" && shift > 0) k.id.uppercase() else k.id, x, y, 22f)
        }
      }
      down?.takeIf { !swiping && page == "abc" && it.id.length == 1 && it.id[0].isLetter() }?.let {
        p.color = face; p.setShadowLayer(8 * d, 0f, 2 * d, 0x55000000)
        c.drawRoundRect(it.r.left - 8 * d, it.r.top - 50 * d, it.r.right + 8 * d, it.r.top, 12 * d, 12 * d, p); p.clearShadowLayer()
        text(if (shift > 0) it.id.uppercase() else it.id, it.r.centerX(), it.r.top - 25 * d, 34f) }
      if (swiping) { p.color = 0x99007AFF.toInt(); p.strokeWidth = 5 * d; p.strokeCap = Paint.Cap.ROUND
        path.zipWithNext { a, b -> c.drawLine(a.first, a.second, b.first, b.second, p) } }
    }

    /** Line icons drawn on a 24x24 grid. */
    private fun icon(c: Canvas, id: String, x: Float, y: Float, color: Int) {
      val q = Path()
      fun line(vararg v: Float) { q.moveTo(v[0], v[1]); for (i in 2 until v.size step 2) q.lineTo(v[i], v[i + 1]) }
      p.color = color; p.style = Paint.Style.STROKE; p.strokeWidth = 1.7f
      p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
      c.save(); c.translate(x - 12 * d, y - 12 * d); c.scale(d, d)
      when (id) {
        "shift" -> {
          line(12f, 3f, 21f, 12f, 16.5f, 12f, 16.5f, 18f, 7.5f, 18f, 7.5f, 12f, 3f, 12f); q.close()
          if (shift > 0) p.style = Paint.Style.FILL_AND_STROKE
          if (shift == 2) c.drawLine(7.5f, 22f, 16.5f, 22f, p) }
        "del" -> { line(8f, 5f, 22f, 5f, 22f, 19f, 8f, 19f, 1f, 12f); q.close(); line(11f, 9f, 17f, 15f); line(17f, 9f, 11f, 15f) }
        "enter" -> { line(20f, 6f, 20f, 13f, 5f, 13f); line(10f, 8f, 5f, 13f, 10f, 18f) }
        "emoji" -> {
          q.addCircle(12f, 12f, 10f, Path.Direction.CW); q.addCircle(8.5f, 9.5f, .5f, Path.Direction.CW)
          q.addCircle(15.5f, 9.5f, .5f, Path.Direction.CW); q.addArc(7f, 7f, 17f, 17f, 30f, 120f) }
        "globe" -> { q.addCircle(12f, 12f, 10f, Path.Direction.CW); q.addOval(7.5f, 2f, 16.5f, 22f, Path.Direction.CW); line(2f, 12f, 22f, 12f) }
        "mic" -> { q.addRoundRect(8.5f, 2f, 15.5f, 14f, 3.5f, 3.5f, Path.Direction.CW); q.addArc(5f, 4f, 19f, 18f, 0f, 180f); line(12f, 18f, 12f, 22f) }
        "clock" -> { q.addCircle(12f, 12f, 10f, Path.Direction.CW); line(12f, 6f, 12f, 12f, 16f, 14f) }
        "person" -> { q.addCircle(12f, 7f, 4f, Path.Direction.CW); q.addArc(4f, 13f, 20f, 29f, 180f, 180f) }
        "paw" -> { q.addOval(7f, 12f, 17f, 21f, Path.Direction.CW); for ((a, b) in listOf(5f to 10f, 9f to 5f, 15f to 5f, 19f to 10f)) q.addCircle(a, b, 2f, Path.Direction.CW) }
        "food" -> { line(5f, 8f, 17f, 8f, 16f, 20f, 6f, 20f); q.close(); q.addArc(14f, 10f, 21f, 16f, 270f, 180f); line(9f, 2f, 9f, 5f); line(13f, 2f, 13f, 5f) }
        "ball" -> { q.addCircle(12f, 12f, 10f, Path.Direction.CW); line(2f, 12f, 22f, 12f); line(12f, 2f, 12f, 22f) }
        "car" -> { line(3f, 17f, 3f, 12f, 6f, 6f, 18f, 6f, 21f, 12f, 21f, 17f); q.close(); line(3f, 12f, 21f, 12f); line(6f, 17f, 6f, 20f); line(18f, 17f, 18f, 20f) }
        "bulb" -> { q.addCircle(12f, 9f, 7f, Path.Direction.CW); line(9f, 19f, 15f, 19f); line(10f, 22f, 14f, 22f) }
        "heart" -> { q.moveTo(12f, 21f); q.cubicTo(-6f, 9f, 6f, -2f, 12f, 7f); q.cubicTo(18f, -2f, 30f, 9f, 12f, 21f) }
        "flag" -> { line(5f, 22f, 5f, 3f, 19f, 3f, 15f, 8f, 19f, 13f, 5f, 13f) }
      }
      c.drawPath(q, p); c.restore(); p.style = Paint.Style.FILL
    }

    private fun hit(x: Float, y: Float) = keys.firstOrNull { it.r.contains(x, y) }
      ?: keys.filter { y >= it.r.top - 5 * d * h && y <= it.r.bottom + 5 * d * h }
        .minByOrNull { maxOf(it.r.left - x, x - it.r.right, 0f) }

    /** Near a key edge, pick the neighbour if only it can still form a word. */
    private fun guess(k: Key, x: Float, y: Float): Key {
      if (private || !dict.ready(lang) || page != "abc" || k.id.length != 1 || !k.id[0].isLetter()) return k
      if (kotlin.math.abs(x - k.r.centerX()) < k.r.width() * .25f && kotlin.math.abs(y - k.r.centerY()) < k.r.height() * .25f) return k
      val starts = dict.prefixes(lang)
      fun weight(c: String): Int {
        val typed = raw + if (shift > 0) c.uppercase() else c
        return starts[Telex.bare((if (lang == "vi") Telex.compose(typed) else typed).lowercase())] ?: 0
      }
      val own = weight(k.id)
      val other = keys.filter { it.id.length == 1 && it.id[0].isLetter() && it != k }
        .filter { kotlin.math.hypot(maxOf(it.r.left - x, x - it.r.right, 0f), maxOf(it.r.top - y, y - it.r.bottom, 0f)) < 12 * d }
        .maxByOrNull { weight(it.id) } ?: return k
      val w = weight(other.id)
      return if (w >= 500 && w / 15 > own) other else k
    }

    private fun typeEmoji(x: Float, y: Float) {
      val e = Emoji.list(tab, recent).getOrNull(((y - gridTop + scroll) / (46 * d * h)).toInt() * 8 + (x * 8 / width).toInt().coerceIn(0, 7)) ?: return
      commit(); currentInputConnection?.commitText(e, 1); prev = ""
      prefs.edit().putString("recent", (listOf(e) + recent).distinct().take(32).joinToString(" ")).apply()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
      val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
          removeCallbacks(longComma); removeCallbacks(repeat)
          down?.let { if (it.id != "del") press(it.id) } // fast two-thumb typing
          down = null; swiping = false; inGrid = false; micArmed = false; path.clear(); path.add(x to y)
          if (page == "emoji" && y > gridTop && y < gridBottom) {
            scroller.forceFinished(true); inGrid = true; scrolled = false; startY = y; lastY = y
            velocity = VelocityTracker.obtain().apply { addMovement(e) }
          } else if (page != "emoji" && y < 48 * d * h) {
            val paste = clip
            if (x > width - 48 * d) { micArmed = true; owner = e.getPointerId(i) } // opens on release
            else if (paste != null && raw.isEmpty()) { commit(); currentInputConnection.commitText(paste, 1); clip = null
              prefs.edit().putLong("pasted", getSystemService(ClipboardManager::class.java).primaryClipDescription?.timestamp ?: 0L).apply(); refresh() }
            else bar.getOrNull((x * 3 / (width - 48 * d)).toInt())?.let(::pick)
          } else {
            // Fingers land below the spot the eye aims at, so read letter rows a little higher.
            val ty = if (page == "abc" && y < (214 + numbers) * d * h) y - 5 * d * h else y
            down = hit(x, ty)?.let { guess(it, x, ty) }; owner = e.getPointerId(i)
            if (down != null && prefs.getBoolean("vibrate", true)) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            if (down?.id == "del") { press("del"); postDelayed(repeat, 400) }
            if (down?.id == ",") postDelayed(longComma, 350)
          }
        }
        MotionEvent.ACTION_MOVE -> {
          // A finger that travels is not a tap on the mic.
          val at = e.findPointerIndex(owner)
          if (micArmed && at >= 0 && kotlin.math.hypot(e.getX(at) - path[0].first, e.getY(at) - path[0].second) > 10 * d) micArmed = false
          val k = down
          if (inGrid) {
            velocity?.addMovement(e)
            if (kotlin.math.abs(e.y - startY) > 8 * d) scrolled = true
            if (scrolled) scroll = (scroll + lastY - e.y).coerceIn(0f, maxScroll())
            lastY = e.y
          } else if (e.findPointerIndex(owner) >= 0 && k != null && page == "abc" && !private && k.id.length == 1 && k.id[0].isLetter() && prefs.getBoolean("swipe", true)) {
            val at = e.findPointerIndex(owner); val mx = e.getX(at); val my = e.getY(at)
            path.add(mx to my)
            if (!k.r.contains(mx, my) && kotlin.math.hypot(mx - path[0].first, my - path[0].second) > width * .13f) swiping = true
          }
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
          if (!inGrid && e.getPointerId(i) != owner) return true // an earlier finger, already typed
          removeCallbacks(repeat); removeCallbacks(longComma)
          val k = down; down = null
          if (micArmed) {
            micArmed = false; if (x > width - 48 * d && y < 48 * d * h) press("mic")
          } else if (inGrid) {
            inGrid = false
            if (!scrolled) typeEmoji(x, y) else velocity?.let {
              it.computeCurrentVelocity(1000)
              scroller.fling(0, scroll.toInt(), 0, -it.yVelocity.toInt(), 0, 0, 0, maxScroll().toInt()) }
            velocity?.recycle(); velocity = null
          } else if (swiping) {
            swiping = false; commit()
            val at = keys.filter { it.id.length == 1 && it.id[0].isLetter() }.associate { it.id[0] to (it.r.centerX() to it.r.centerY()) }
            val found = if (dict.ready(lang)) dict.swipe(lang, prev, path, at, width / 10f) else emptyList()
            if (found.isNotEmpty()) { glideWord(found[0]); ticket++; bar = found }
          } else if (k != null && k.id.startsWith("tab")) {
            tab = k.id.substring(3).substringBefore(':').toInt(); scroll = 0f; scroller.forceFinished(true)
          } else if (k != null && k.id != "del") press(k.id)
        }
        MotionEvent.ACTION_CANCEL -> { removeCallbacks(repeat); removeCallbacks(longComma); down = null; swiping = false; inGrid = false; micArmed = false }
      }
      invalidate(); return true
    }
  }
}
