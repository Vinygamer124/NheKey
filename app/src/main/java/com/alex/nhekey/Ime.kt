package com.alex.nhekey
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.os.Build
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.*
import android.widget.OverScroller
import android.view.inputmethod.EditorInfo
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File

class Key(val id: String, val r: RectF)

private val PANELS = setOf("menu", "select", "clips")
private val ARROWS = setOf("s:left", "s:right", "s:up", "s:down")
/** Keys that act on touch and keep repeating while held. */
private fun repeats(id: String) = id == "del" || id in ARROWS
private const val IMAGE = '\u0002' // marks a history entry that is a saved image file
private const val MAX_CLIPS = 20
/** Keys drawn as one ligature glyph that type two letters. */
private val LIGATURES = mapOf("ﻻ" to "لا", "ﻷ" to "لأ", "ﻹ" to "لإ", "ﻵ" to "لآ")
/** Long-press on the number row gives the native digit. */
/** Built-in abbreviations plus the user's own; an empty value removes one. */
internal fun shortcuts(prefs: android.content.SharedPreferences): Map<String, String> =
  (SHORT + prefs.getString("short", "")!!.lines().filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') })
    .filterValues { it.isNotEmpty() }
private val SHORT = mapOf("ko" to "không", "k" to "không", "dc" to "được", "đc" to "được", "vs" to "với", "ntn" to "như thế nào",
  "bt" to "bình thường", "mn" to "mọi người", "ng" to "người", "tttm" to "trung tâm thương mại", "hs" to "học sinh", "gv" to "giáo viên", "sn" to "sinh nhật")
private fun digits(native: String) = native.indices.associate { '0' + it to native[it].toString() }
/** Long-press letters per language, most common first. */
private val ACCENTS = mapOf(
  "vi" to mapOf('a' to "ăâáàảãạ", 'e' to "êéèẻẽẹ", 'd' to "đ", 'o' to "ôơóòỏõọ", 'u' to "ưúùủũụ", 'i' to "íìỉĩị", 'y' to "ýỳỷỹỵ"),
  "ru" to mapOf('е' to "ё", 'ь' to "ъ"),
  "uk" to mapOf('г' to "ґ", 'ь' to "ʼ"),
  "bg" to mapOf('и' to "ѝ"),
  "el" to mapOf('α' to "ά", 'ε' to "έ", 'η' to "ή", 'ι' to "ίϊΐ", 'ο' to "ό", 'υ' to "ύϋΰ", 'ω' to "ώ"),
  "ar" to digits("٠١٢٣٤٥٦٧٨٩") + mapOf('ا' to "أإآٱ", 'ل' to "ﻷﻹﻵ", 'ي' to "ىئ", 'ه' to "ة", 'و' to "ؤ", 'ب' to "پ", 'ج' to "چ", 'ف' to "ڤ", 'ك' to "گ", 'ز' to "ژ", 'د' to "ذ"),
  "fa" to digits("۰۱۲۳۴۵۶۷۸۹") + mapOf('ا' to "آأإ", 'ی' to "ئ", 'ه' to "ةۀ", 'و' to "ؤ", 'ک' to "ك", 'ز' to "ژ", 'ت' to "ة"),
  "ur" to digits("۰۱۲۳۴۵۶۷۸۹") + mapOf('ر' to "ڑ", 'ت' to "ٹۃ", 'د' to "ڈذ", 'ہ' to "ۂ", 'س' to "صث", 'ز' to "ذژضظ", 'ک' to "خ", 'گ' to "غ", 'ج' to "حخ", 'ا' to "آأ", 'و' to "ؤ", 'ی' to "ئ", 'ن' to "ں", 'ے' to "ۓ"),
  "hi" to digits("०१२३४५६७८९") + mapOf('ो' to "ॉ", 'े' to "ॅ", 'ओ' to "ऑ", 'ए' to "ऍ"),
  "bn" to digits("০১২৩৪৫৬৭৮৯") + mapOf('ঢ' to "\u09DD", 'ত' to "ৎ"),
  "ta" to digits("௦௧௨௩௪௫௬௭௮௯"),
  "th" to digits("๐๑๒๓๔๕๖๗๘๙"),
  "he" to mapOf('כ' to "ך", 'מ' to "ם", 'נ' to "ן", 'פ' to "ף", 'צ' to "ץ", 'ג' to "׳", 'ד' to "״"),
  "af" to mapOf('e' to "êëé", 'i' to "îïí", 'o' to "ôöó", 'u' to "ûüú", 'a' to "áâ"),
  "ca" to mapOf('a' to "à", 'c' to "ç", 'e' to "èé", 'i' to "íï", 'o' to "òó", 'u' to "úü", 'l' to "·"),
  "cs" to mapOf('a' to "á", 'c' to "č", 'd' to "ď", 'e' to "éě", 'i' to "í", 'n' to "ň", 'o' to "ó", 'r' to "ř", 's' to "š", 't' to "ť", 'u' to "úů", 'y' to "ý", 'z' to "ž"),
  "da" to mapOf('a' to "åæ", 'o' to "ø", 'e' to "é"),
  "et" to mapOf('a' to "ä", 'o' to "öõ", 'u' to "ü", 's' to "š", 'z' to "ž"),
  "fi" to mapOf('a' to "äå", 'o' to "ö"),
  "hr" to mapOf('c' to "čć", 'd' to "đ", 's' to "š", 'z' to "ž"),
  "hu" to mapOf('a' to "á", 'e' to "é", 'i' to "í", 'o' to "óöő", 'u' to "úüű"),
  "is" to mapOf('a' to "áæ", 'd' to "ð", 'e' to "é", 'i' to "í", 'o' to "óö", 't' to "þ", 'u' to "ú", 'y' to "ý"),
  "lt" to mapOf('a' to "ą", 'c' to "č", 'e' to "ėę", 'i' to "į", 's' to "š", 'u' to "ūų", 'z' to "ž"),
  "lv" to mapOf('a' to "ā", 'c' to "č", 'e' to "ē", 'g' to "ģ", 'i' to "ī", 'k' to "ķ", 'l' to "ļ", 'n' to "ņ", 's' to "š", 'u' to "ū", 'z' to "ž"),
  "ms" to mapOf('e' to "é"),
  "no" to mapOf('a' to "åæ", 'o' to "ø", 'e' to "é"),
  "ro" to mapOf('a' to "ăâ", 'i' to "î", 's' to "ș", 't' to "ț"),
  "sk" to mapOf('a' to "áä", 'c' to "č", 'd' to "ď", 'e' to "é", 'i' to "í", 'l' to "ľĺ", 'n' to "ň", 'o' to "óô", 'r' to "ŕ", 's' to "š", 't' to "ť", 'u' to "ú", 'y' to "ý", 'z' to "ž"),
  "sl" to mapOf('c' to "č", 's' to "š", 'z' to "ž"),
  "sq" to mapOf('c' to "ç", 'e' to "ë"),
  "sv" to mapOf('a' to "åä", 'o' to "ö", 'e' to "é"),
  "fr" to mapOf('a' to "àâæ", 'c' to "ç", 'e' to "éèêë", 'i' to "îï", 'o' to "ôœ", 'u' to "ùûü", 'y' to "ÿ"),
  "de" to mapOf('a' to "ä", 'o' to "ö", 'u' to "ü", 's' to "ß"),
  "es" to mapOf('a' to "á", 'e' to "é", 'i' to "í", 'n' to "ñ", 'o' to "ó", 'u' to "úü"),
  "pt" to mapOf('a' to "ãáàâ", 'c' to "ç", 'e' to "éê", 'i' to "í", 'o' to "õóô", 'u' to "ú"),
  "it" to mapOf('a' to "à", 'e' to "èé", 'i' to "ì", 'o' to "ò", 'u' to "ù"),
  "nl" to mapOf('a' to "áä", 'e' to "éëè", 'i' to "ï", 'o' to "öó", 'u' to "ü"),
  "tl" to mapOf('n' to "ñ"),
  "pl" to mapOf('a' to "ą", 'c' to "ć", 'e' to "ę", 'l' to "ł", 'n' to "ń", 'o' to "ó", 's' to "ś", 'z' to "żź"),
  "tr" to mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü"))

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
  /** Handwriting has its own thread so loading and matching never wait behind dictionaries. */
  private val pen = java.util.concurrent.Executors.newSingleThreadExecutor()
  private var recognising: Runnable? = null
  private val main = android.os.Handler(android.os.Looper.getMainLooper())
  @Volatile private var ticket = 0
  private var selecting = false; private var secretField = false
  private val clipboard by lazy { getSystemService(ClipboardManager::class.java) }
  private var history = listOf<String>()
  private var hasSelection = false
  private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { remember() }
  private val clipDir by lazy { File(filesDir, "clips").apply { mkdirs() } }
  /** Keep the newest copied texts and images. Passwords and clips marked sensitive are skipped. */
  private fun remember() {
    // Only the field on screen counts: a password box left earlier must not block later copies.
    if (secretField && isInputViewShown) return
    val desc = clipboard.primaryClipDescription ?: return
    if (desc.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return
    val item = clipboard.primaryClip?.getItemAt(0) ?: return
    val uri = item.uri
    if (uri != null && contentResolver.getType(uri)?.startsWith("image/") == true) return rememberImage(uri)
    val t = item.coerceToText(this)?.toString()?.replace("\u0001", "")?.replace(IMAGE.toString(), "")?.take(50_000)
    if (!t.isNullOrBlank()) add(t)
  }
  private fun rememberImage(uri: android.net.Uri) {
    val type = contentResolver.getType(uri) ?: return
    val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: "png"
    worker.execute {
      runCatching {
        val bytes = contentResolver.openInputStream(uri)!!.use { input ->
          val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(65536)
          while (true) { val n = input.read(buf); if (n < 0) break
            out.write(buf, 0, n); check(out.size() <= 10_000_000) }
          out.toByteArray()
        }
        // Named by content, so copying the same picture twice keeps one file.
        val name = java.security.MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }
        val file = File(clipDir, "$name.$ext").apply { writeBytes(bytes) }
        main.post { add(IMAGE + file.name) }
      }
    }
  }
  private val pins get() = prefs.getStringSet("pins", emptySet())!!
  private fun add(entry: String) = save((listOf(entry) + history).distinct().filterIndexed { i, e -> i < MAX_CLIPS || e in pins })
  /** Pinned entries come first. */
  private fun clips() = history.sortedByDescending { it in pins }
  private fun togglePin(entry: String) { prefs.edit().putStringSet("pins", if (entry in pins) pins - entry else pins + entry).apply() }
  private fun save(list: List<String>) {
    history = list
    prefs.edit().putString("clips", list.joinToString("\u0001")).apply()
    val used = list.filter { it[0] == IMAGE }.map { it.substring(1) }.toSet()
    clipDir.listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    if (::board.isInitialized) board.invalidate()
  }
  private fun pasteClip(entry: String) {
    commit(); last = ""; prev = ""
    if (entry[0] != IMAGE) { currentInputConnection.commitText(entry, 1); return }
    val file = File(clipDir, entry.substring(1))
    val type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension) ?: "image/png"
    val info = currentInputEditorInfo
    val accepted = EditorInfoCompat.getContentMimeTypes(info).any { ClipDescription.compareMimeTypes(type, it) }
    val sent = accepted && file.exists() && InputConnectionCompat.commitContent(currentInputConnection, info,
      InputContentInfoCompat(FileProvider.getUriForFile(this, "$packageName.clips", file), ClipDescription("image", arrayOf(type)), null),
      InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
    if (!sent) android.widget.Toast.makeText(this, R.string.no_image, android.widget.Toast.LENGTH_SHORT).show()
  }
  private fun move(code: Int) {
    val t = android.os.SystemClock.uptimeMillis()
    val meta = if (selecting) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
    for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP))
      currentInputConnection?.sendKeyEvent(KeyEvent(t, t, action, code, 0, meta))
  }
  private fun currentLang(): String {
    val on = enabledLangs(this)
    return prefs.getString("lang", null)?.takeIf { it in on } ?: if ("vi" in on) "vi" else on.first()
  }
  private fun fetchDicts() {
    fun reload(l: String) { worker.execute { if (dict.refresh(l) && l == lang) dict.prefixes(l) } }
    val on = enabledLangs(this)
    on.forEach(::reload) // downloaded by Settings meanwhile
    Dicts.fetch(this, on, ::reload)
  }
  override fun onCreate() {
    super.onCreate(); history = prefs.getString("clips", "")!!.split('\u0001').filter { it.isNotEmpty() }; dict = Dict(this); Emoji.load(assets); lang = currentLang()
    val first = lang
    worker.execute { dict.prefixes(first) } // others load when first switched to
    clipboard.addPrimaryClipChangedListener(clipListener)
    prefs.registerOnSharedPreferenceChangeListener(sizeListener)
  }
  // Kept in a field: SharedPreferences only holds listeners weakly.
  private val sizeListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
    if (key == "float" || key == "glass") setInputView(onCreateInputView())
    else if ((key == "height" || key == "lift" || key == "resizing") && ::board.isInitialized) { board.requestLayout(); board.invalidate() }
  }
  override fun onDestroy() { glassOwner?.destroy(); prefs.unregisterOnSharedPreferenceChangeListener(sizeListener); clipboard.removePrimaryClipChangedListener(clipListener); worker.shutdown(); super.onDestroy() }
  private var panel: View? = null
  private val glassKeys = GlassKeys()
  private var glassOwner: GlassOwner? = null
  private val glass get() = prefs.getBoolean("glass", false)
  private var fills: View? = null
  private var fillRow: android.widget.LinearLayout? = null
  private fun hideFills() { fills?.visibility = View.GONE; fillRow?.removeAllViews() }

  @androidx.annotation.RequiresApi(30)
  override fun onCreateInlineSuggestionsRequest(extras: android.os.Bundle): android.view.inputmethod.InlineSuggestionsRequest {
    val styles = androidx.autofill.inline.UiVersions.newStylesBuilder()
      .addStyle(androidx.autofill.inline.v1.InlineSuggestionUi.newStyleBuilder().build()).build()
    val d = resources.displayMetrics.density
    val spec = android.widget.inline.InlinePresentationSpec.Builder(
      android.util.Size((64 * d).toInt(), (32 * d).toInt()), android.util.Size((240 * d).toInt(), (40 * d).toInt())).setStyle(styles).build()
    return android.view.inputmethod.InlineSuggestionsRequest.Builder(listOf(spec)).setMaxSuggestionCount(4).build()
  }

  @androidx.annotation.RequiresApi(30)
  override fun onInlineSuggestionsResponse(response: android.view.inputmethod.InlineSuggestionsResponse): Boolean {
    hideFills()
    val row = fillRow ?: return false
    val height = (40 * resources.displayMetrics.density).toInt()
    val found = response.inlineSuggestions
    // Views arrive one by one; keep the order the autofill service chose.
    val slots = found.map { android.widget.FrameLayout(this).also { slot -> row.addView(slot) } }
    found.forEachIndexed { i, s ->
      s.inflate(this, android.util.Size(-2, height), mainExecutor) { view -> if (view != null) slots[i].addView(view) }
    }
    if (found.isNotEmpty()) { fills?.setBackgroundColor(Look.board(this, prefs)); fills?.visibility = View.VISIBLE }
    return found.isNotEmpty()
  }
  private val floating get() = prefs.getBoolean("float", false)
  override fun onCreateInputView(): View {
    val letters = Board(this).also { board = it }
    val screenDp = resources.displayMetrics.density
    val row = android.widget.LinearLayout(this)
    val strip = android.widget.HorizontalScrollView(this).apply { addView(row); visibility = View.GONE; isHorizontalScrollBarEnabled = false }
    fills = strip; fillRow = row
    val keys = android.widget.FrameLayout(this).apply {
      if (glass) {
        val owner = glassOwner ?: GlassOwner().also { glassOwner = it }
        window.window!!.decorView.setViewTreeLifecycleOwner(owner)
        window.window!!.decorView.setViewTreeSavedStateRegistryOwner(owner)
        val behind = glassKeys.view(this@Ime)
        addView(behind, android.widget.FrameLayout.LayoutParams(-1, 0))
        letters.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
          if (behind.layoutParams.height != v.height) v.post { behind.layoutParams.height = v.height; behind.requestLayout() }
        }
      }
      addView(letters)
      addView(strip, android.widget.FrameLayout.LayoutParams(-1, (48 * screenDp).toInt()).apply {
        leftMargin = (48 * screenDp).toInt(); rightMargin = leftMargin })
    }
    panel = null
    if (!floating) return keys
    val screen = resources.displayMetrics
    val wide = (minOf(screen.widthPixels, screen.heightPixels) * .84f).toInt()
    val tall = (screen.heightPixels * .9f).toInt()
    // A drag handle under the keys; the cross at its right end docks the keyboard again.
    val handle = android.widget.TextView(this).apply {
      text = "━━━━          ✕"; gravity = android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL
      setPadding(0, 0, (16 * screen.density).toInt(), 0); setTextColor(Color.WHITE); setBackgroundColor(0xFF3A3B3F.toInt())
    }
    val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL
      addView(keys, android.widget.LinearLayout.LayoutParams(-1, -2))
      addView(handle, android.widget.LinearLayout.LayoutParams(-1, (34 * screen.density).toInt())) }
    fun place(x: Float, y: Float) {
      box.translationX = x.coerceIn(0f, maxOf(0f, (screen.widthPixels - wide).toFloat()))
      box.translationY = y.coerceIn(-maxOf(0f, (tall - box.height).toFloat()), 0f)
      box.requestLayout()
    }
    var fromX = 0f; var fromY = 0f
    handle.setOnTouchListener { v, e ->
      if (e.actionMasked == MotionEvent.ACTION_DOWN) { fromX = e.rawX - box.translationX; fromY = e.rawY - box.translationY }
      else if (e.actionMasked == MotionEvent.ACTION_MOVE) place(e.rawX - fromX, e.rawY - fromY)
      else if (e.actionMasked == MotionEvent.ACTION_UP) {
        if (e.x > v.width - 56 * screen.density) prefs.edit().putBoolean("float", false).apply()
        else prefs.edit().putFloat("fx", box.translationX).putFloat("fy", box.translationY).apply()
      }
      true
    }
    panel = box
    return object : android.widget.FrameLayout(this) {
      override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(tall, MeasureSpec.EXACTLY))
    }.apply {
      addView(box, android.widget.FrameLayout.LayoutParams(wide, -2, android.view.Gravity.BOTTOM or android.view.Gravity.START))
      box.post { place(prefs.getFloat("fx", screen.widthPixels * .08f), prefs.getFloat("fy", -80 * screen.density)) }
    }
  }
  // Never take over the whole screen with the extract editor, even in landscape.
  override fun onEvaluateFullscreenMode() = false
  override fun onWindowHidden() { super.onWindowHidden(); prefs.edit().putBoolean("resizing", false).apply() }
  /** While floating, the app keeps its full size and only the panel takes touches. */
  override fun onComputeInsets(out: android.inputmethodservice.InputMethodService.Insets) {
    super.onComputeInsets(out)
    val box = panel ?: return
    val at = IntArray(2); box.getLocationInWindow(at)
    val bottom = window.window!!.decorView.height
    out.contentTopInsets = bottom; out.visibleTopInsets = bottom
    out.touchableInsets = android.inputmethodservice.InputMethodService.Insets.TOUCHABLE_INSETS_REGION
    out.touchableRegion.set(at[0], at[1], at[0] + box.width, at[1] + box.height)
  }

  override fun onStartInputView(e: EditorInfo, restarting: Boolean) {
    raw = ""; prev = ""; last = ""; glide = false; ink.clear(); cands = emptyList()
    if (!restarting) hideFills()
    Telex.wToU = prefs.getBoolean("wu", true)
    val now = currentLang() // the enabled set may have changed in Settings
    if (now != lang) { lang = now; worker.execute { dict.prefixes(now) } }
    fetchDicts()
    val cls = e.inputType and InputType.TYPE_MASK_CLASS
    val v = e.inputType and InputType.TYPE_MASK_VARIATION
    val secret = (cls == InputType.TYPE_CLASS_TEXT && v in listOf(128, 144, 224)) ||
      (cls == InputType.TYPE_CLASS_NUMBER && v == 16) || e.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
    secretField = secret; selecting = false; hasSelection = e.initialSelStart != e.initialSelEnd
    // Email and URL fields are typed literally: no Telex, correction, suggestions or learning.
    private = secret || (cls == InputType.TYPE_CLASS_TEXT && v in listOf(16, 32, 208))
    page = if (cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_NUMBER) "pad" else "abc"
    shift = 0; autoCaps()
    val cm = getSystemService(ClipboardManager::class.java)
    val at = cm.primaryClipDescription?.timestamp ?: 0L
    val stale = at == prefs.getLong("pasted", -1) || System.currentTimeMillis() - at > 180_000
    val isImage = cm.primaryClipDescription?.hasMimeType("image/*") == true
    clip = if (secret || stale || isImage) null else cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.takeIf { it.isNotBlank() }
    if (!secret && at != 0L) remember()
    tintNavigationBar()
    if (::board.isInitialized) { board.loadBackground(); board.requestLayout() }
    refresh()
  }
  /** Follow the field's capitalisation rules. Caps lock (2) is left alone. */
  private fun autoCaps() {
    if (shift == 2) return
    if (lang in CASELESS) { shift = 0; return } // no automatic capitals in these scripts
    val type = currentInputEditorInfo?.inputType ?: return
    shift = if (type != InputType.TYPE_NULL && (currentInputConnection?.getCursorCapsMode(type) ?: 0) != 0) 1 else 0
  }
  private fun tintNavigationBar() {
    val w = window.window ?: return
    val dark = Look.dark(this, prefs)
    w.navigationBarColor = Look.board(this, prefs)
    if (Build.VERSION.SDK_INT >= 29) w.isNavigationBarContrastEnforced = false
    if (Build.VERSION.SDK_INT >= 30) {
      val light = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
      w.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
    }
  }
  // Cursor moved by the user: drop the composing word.
  override fun onUpdateSelection(a: Int, b: Int, s: Int, e: Int, cs: Int, ce: Int) {
    if (hasSelection != (s != e)) { hasSelection = s != e; if (::board.isInitialized) board.invalidate() }
    if (raw.isNotEmpty() && ce >= 0 && (s != ce || e != ce)) { raw = ""; currentInputConnection?.finishComposingText(); refresh() }
  }

  private fun layered() = Keys.shifted(lang, prefs.getString("layout_$lang", null))
  private fun letters() = (if (shift > 0) layered() else null) ?: Keys.rows(lang, prefs.getString("layout_$lang", null))

  private fun layoutName() = Keys.chosen(lang, prefs.getString("layout_$lang", null))
  /** Korean composes everywhere; Japanese and Chinese type the bare keys in password, email and URL fields. */
  private fun cjk() = lang in Cjk.LANGS && (lang == "ko" || !private)
  private fun handwriting() = lang in Cjk.LANGS && layoutName() == "Handwriting"
  private val ink = ArrayList<List<Pair<Float, Float>>>()
  @Volatile private var cands = listOf<Cand>()
  private var candPage = 0
  private fun choose(c: Cand) {
    val ic = currentInputConnection ?: return
    ic.commitText(c.text, 1)
    ink.clear(); raw = raw.drop(c.used); cands = emptyList(); candPage = 0
    if (raw.isNotEmpty()) ic.setComposingText(shown(), 1)
    refresh()
  }
  /** Keys that the CJK engines handle themselves. False lets the normal path run. */
  private fun pressCjk(id: String): Boolean {
    val ic = currentInputConnection ?: return false
    val name = layoutName()
    fun compose() { ic.setComposingText(shown(), 1); candPage = 0 }
    when {
      id == "del" && ink.isNotEmpty() -> ink.removeAt(ink.lastIndex)
      id == "del" && raw.isNotEmpty() -> { raw = raw.dropLast(1).trimEnd('|'); compose() }
      id == "space" && name == "천지인" && raw.isNotEmpty() && !raw.endsWith("|") -> raw += "|"
      id == "space" && (lang != "ko" && raw.isNotEmpty() || ink.isNotEmpty()) -> {
        // Handwriting is never matched on the UI thread: space takes what is already shown.
        val first = if (ink.isNotEmpty()) cands else Cjk.candidates(this, lang, name, raw)
        if (first.isNotEmpty()) { choose(first[0]); return true }
        if (ink.isEmpty()) commit()
      }
      id == "゛" -> { raw = Cjk.vary(raw); compose() }
      id.length == 1 && letters().any { id in it } -> {
        raw += if (shift > 0) up(id[0], lang).toString() else id
        if (shift == 1) shift = 0
        compose()
      }
      else -> return false
    }
    refresh(); return true
  }
  private fun translit() = !private && Keys.chosen(lang, prefs.getString("layout_$lang", null)).endsWith("Transliteration")
  private fun caseless() = lang in CASELESS && !translit()
  private fun shown() = when {
    cjk() -> Cjk.preedit(layoutName(), raw)
    lang == "vi" && !private -> Telex.compose(raw)
    translit() -> if (lang == "ur") Urdu.compose(raw) else Indic.compose(lang, raw)
    lang == "ta" && Keys.chosen(lang, prefs.getString("layout_ta", null)) == "Tamil" -> Indic.tamilKeys(raw)
    else -> raw }
  /** The end of the composed Thai text that begins some dictionary word, cut at a word boundary. */
  private fun thaiTail(): String {
    val text = shown()
    if (text.isEmpty() || !dict.ready("th")) return text
    val words = java.text.BreakIterator.getWordInstance(java.util.Locale("th")).apply { setText(text) }
    val cuts = generateSequence(words.first()) { words.next().takeIf { it != java.text.BreakIterator.DONE } }
      .filter { it < text.length }.toList()
    val starts = dict.prefixes("th")
    return text.substring(cuts.firstOrNull { text.substring(it) in starts } ?: cuts.last())
  }
  private fun refresh() {
    val id = ++ticket
    recognising?.let(main::removeCallbacks)
    if (handwriting()) {
      val l = lang; val drawn = ink.toList()
      bar = emptyList()
      if (drawn.isEmpty()) { cands = emptyList(); pen.execute { Cjk.prepare(this, l) } }
      else {
        // Wait for a short pause; the previous candidates stay up meanwhile.
        recognising = Runnable {
          pen.execute {
            if (id != ticket) return@execute
            val found = Cjk.recognise(this, l, drawn)
            main.post { if (id == ticket) { cands = found; if (::board.isInitialized) board.invalidate() } }
          }
        }.also { main.postDelayed(it, 220) }
      }
      if (::board.isInitialized) board.invalidate()
      return
    }
    if (lang in Cjk.LANGS && lang != "ko") {
      val l = lang; val name = layoutName(); val q = if (cjk()) raw else ""
      bar = emptyList(); cands = emptyList()
      worker.execute {
        if (id != ticket) return@execute
        val found = Cjk.candidates(this, l, name, q)
        main.post { if (id == ticket) { cands = found; if (::board.isInitialized) board.invalidate() } }
      }
      if (::board.isInitialized) board.invalidate()
      return
    }
    if (private || page == "pad") bar = emptyList() else {
      val l = lang; val p = prev; val typed = raw; val roman = translit()
      val q = if (l == "th") thaiTail() else shown()
      worker.execute {
        if (id != ticket) return@execute // a newer key press replaced this one
        var result = dict.suggest(l, p, q)
        if (roman && typed.isNotEmpty()) result = (dict.roman(l, typed, true) + q + result).distinct().take(3)
        if (l == "vi") shortcuts(prefs)[typed.lowercase()]?.let { result = (listOf(it) + result).distinct().take(3) }
        main.post { if (id == ticket) { bar = result; if (::board.isInitialized) board.invalidate() } }
      }
    }
    if (::board.isInitialized) board.invalidate()
  }
  private var keep = false // the user undid a correction: leave this word alone
  private fun commit(correct: Boolean = false) {
    if (raw.isEmpty()) return
    if (lang in Cjk.LANGS && lang != "ko") { currentInputConnection.finishComposingText(); raw = ""; last = ""; cands = emptyList(); return }
    var w = shown()
    val long = if (correct && !private && !keep && lang == "vi" && prefs.getBoolean("expand", true)) shortcuts(prefs).let { it[w.lowercase()] ?: it[raw.lowercase()] } else null
    if (long != null) {
      w = if (raw[0].isUpperCase()) cap(long, lang) else long; currentInputConnection.setComposingText(w, 1)
    } else if (translit()) { // "nahi" becomes the most common word typed that way
      if (correct && !keep) dict.roman(lang, raw).firstOrNull()?.let { w = it; currentInputConnection.setComposingText(w, 1) }
    } else if (correct && !private && !keep && !glide && lang !in CASELESS) { // no auto-correct in these scripts
      dict.fix(lang, letters(), prev, raw, w) { if (lang == "vi") Telex.compose(it) else it }?.let {
        w = it; currentInputConnection.setComposingText(w, 1) }
    }
    keep = false
    currentInputConnection.finishComposingText()
    if (!private) dict.learn(lang, prev, w)
    last = if (lang == "ko") "" else w; lastRaw = raw; prev = w; raw = ""
  }
  private fun glideWord(word: String) {
    val ic = currentInputConnection
    commit()
    val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
    gap = before.isNotEmpty() && !before[0].isWhitespace() && before[0] !in "([{\""
    if (gap) ic.commitText(" ", 1)
    val w = if (shift > 0) cap(word, lang) else word
    raw = if (lang == "vi") Telex.toRaw(w) else w
    ic.setComposingText(shown(), 1); glide = true
    autoCaps()
  }
  private fun pick(w: String) {
    glide = false
    if (lang == "th" && raw.isNotEmpty()) { // no spaces in Thai: replace only the word being typed
      val typed = shown()
      currentInputConnection.commitText(typed.dropLast(thaiTail().length) + w, 1)
      if (!private) dict.learn(lang, prev, w)
      prev = w; last = ""; raw = ""; shift = 0; refresh(); return
    }
    val s = if (shift > 0 || shown().firstOrNull()?.isUpperCase() == true) cap(w, lang) else w
    currentInputConnection.commitText("$s ", 1)
    if (!private) dict.learn(lang, prev, s)
    prev = s; last = ""; raw = ""; shift = 0; autoSpace = true; autoCaps(); refresh()
  }

  /**
   * The cursor sits at the end of a Vietnamese word that is no longer being composed (after deleting,
   * a comma that was removed, or tapping back into it): take it back so tone keys still apply.
   */
  private fun resumeWord() {
    if (lang != "vi" || private || page != "abc" || hasSelection) return
    val ic = currentInputConnection ?: return
    val before = ic.getTextBeforeCursor(16, 0)?.toString() ?: return
    val word = before.takeLastWhile { isWordChar(it) }
    if (word.isEmpty() || word.length > 10) return // 10 covers decomposed text too
    if (ic.getTextAfterCursor(1, 0)?.firstOrNull()?.let(::isWordChar) == true) return // inside a word
    val composed = java.text.Normalizer.normalize(word, java.text.Normalizer.Form.NFC)
    val keys = Telex.toRaw(composed)
    // Only words that Telex can rebuild letter for letter; "hoà" and "hòa" count as the same.
    fun letters(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).toList().sorted()
    if (letters(Telex.compose(keys)) != letters(composed)) return
    ic.deleteSurroundingText(word.length, 0)
    raw = keys; last = ""
  }

  private fun press(id: String) {
    val ic = currentInputConnection ?: return
    hideFills()
    if (autoSpace && (id == "," || id == ".") && ic.getTextBeforeCursor(1, 0)?.toString() == " ") ic.deleteSurroundingText(1, 0)
    autoSpace = false
    if (lang in Cjk.LANGS && page == "abc") {
      if (cjk() && pressCjk(id)) return
      if (id != "shift" && id != "del") ink.clear()
    }
    val letter = page == "abc" && id.length == 1 && isWordChar(id[0])
    val joins = id == "\u200C" && raw.isNotEmpty() // the Persian half-space stays inside the word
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
      "menu" -> { commit(); page = "menu"; selecting = false }
      "m:select", "m:clips" -> { commit(); if (::board.isInitialized) board.resetScroll(); page = if (id == "m:select") "select" else "clips" }
      "m:settings" -> { commit(); page = "abc"
        startActivity(Intent(this, Settings::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
      "s:mode" -> selecting = !selecting
      "s:left", "s:right", "s:up", "s:down", "s:home", "s:end" -> { commit(); last = ""; prev = ""
        move(when (id) { "s:left" -> KeyEvent.KEYCODE_DPAD_LEFT; "s:right" -> KeyEvent.KEYCODE_DPAD_RIGHT
          "s:up" -> KeyEvent.KEYCODE_DPAD_UP; "s:down" -> KeyEvent.KEYCODE_DPAD_DOWN
          "s:home" -> KeyEvent.KEYCODE_MOVE_HOME; else -> KeyEvent.KEYCODE_MOVE_END }) }
      "s:all", "s:copy", "s:cut", "s:paste" -> { commit(); last = ""; prev = ""; selecting = false
        ic.performContextMenuAction(when (id) { "s:all" -> android.R.id.selectAll; "s:copy" -> android.R.id.copy
          "s:cut" -> android.R.id.cut; else -> android.R.id.paste }) }
      "clipclear" -> save(history.filter { it in pins })
      "m:resize" -> { commit(); page = "abc"; prefs.edit().putBoolean("resizing", true).apply() }
      "\uE000" -> { commit(); page = "emoji" }
      "\uE001" -> press("m:settings")
      "\uE003" -> { commit(); val on = !floating; board.post { prefs.edit().putBoolean("float", on).apply() } }
      "\uE002" -> prefs.edit().putInt("onehand", if (prefs.getInt("onehand", 0) == 0) 2 else 0).apply()
      "123", "#+=", "abc", "emoji", "pad" -> { commit(); if (id == "emoji" && ::board.isInitialized) board.resetScroll(); page = id }
      "oh:swap" -> prefs.edit().putInt("onehand", if (prefs.getInt("onehand", 0) == 1) 2 else 1).apply()
      "oh:off" -> prefs.edit().putInt("onehand", 0).apply()
      "globe" -> { commit(); ink.clear(); cands = emptyList()
        val on = enabledLangs(this)
        lang = on[(on.indexOf(lang) + 1) % on.size]; prev = ""; prefs.edit().putString("lang", lang).apply()
        val next = lang; worker.execute { dict.prefixes(next) }
        if (::board.isInitialized) board.requestLayout() } // four-row layouts may be taller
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
      else -> if (letter || joins) {
        ic.beginBatchEdit()
        if (letter && raw.isEmpty()) resumeWord()
        raw += LIGATURES[id] ?: if (shift > 0) up(id[0], lang).toString() else id // keeps ß as one letter
        ic.setComposingText(shown(), 1); if (shift == 1) shift = 0
        ic.endBatchEdit()
      } else { commit()
        val native = !private && (page == "abc" || page == "123" && (id == "?" || id == ";"))
        ic.commitText(LIGATURES[id] ?: if (native) punct(lang, id) else id, 1); prev = "" }
    }
    if (id != "shift") autoCaps()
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
    private val dark get() = Look.dark(context, prefs)
    private var wallpaper: Bitmap? = null; private var wallpaperAt = -1L
    fun loadBackground() {
      val file = File(filesDir, "background.jpg")
      val at = if (file.exists()) file.lastModified() else 0L
      if (at != wallpaperAt) { wallpaperAt = at; wallpaper = if (at == 0L) null else BitmapFactory.decodeFile(file.path) }
      invalidate()
    }
    init { loadBackground() }
    private val longPad = Runnable { down = null; press("pad"); invalidate() }
    private val h get() = minOf(prefs.getInt("height", 80), maxHeight) / 100f
    /** In landscape the keys may use at most 55% of the screen. */
    private val maxHeight: Int get() {
      val m = resources.displayMetrics
      return if (m.widthPixels <= m.heightPixels) 130 else (55 * m.heightPixels / m.density / (266 + numbers)).toInt().coerceIn(40, 130)
    }
    private val resizing get() = prefs.getBoolean("resizing", false)
    private var grip = 0; private var gripY = 0f; private var gripFrom = 0 // 1 = top handle, 2 = bottom handle
    private val resizeBottom get() = height - inset - lift
    private fun resetButton() = RectF(width * .09f, resizeBottom / 2 - 28 * d, width * .43f, resizeBottom / 2 + 28 * d)
    private fun doneButton() = RectF(width * .57f, resizeBottom / 2 - 28 * d, width * .91f, resizeBottom / 2 + 28 * d)

    private fun drawResize(c: Canvas, accent: Int) {
      val bottom = resizeBottom
      p.color = 0x99202124.toInt(); c.drawRect(0f, 0f, width.toFloat(), bottom, p)
      p.color = accent; p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d
      c.drawRoundRect(2 * d, 2 * d, width - 2 * d, bottom - 2 * d, 28 * d, 28 * d, p); p.style = Paint.Style.FILL
      for (y in listOf(14 * d, bottom - 14 * d)) c.drawRoundRect(width / 2f - 24 * d, y - 3 * d, width / 2f + 24 * d, y + 3 * d, 3 * d, 3 * d, p)
      val vi = lang == "vi"
      for ((r, label) in listOf(resetButton() to if (vi) "↺  Đặt lại" else "↺  Reset", doneButton() to if (vi) "✓  Xong" else "✓  Done")) {
        p.color = 0xFF454A5E.toInt(); c.drawRoundRect(r, 28 * d, 28 * d, p)
        p.color = Color.WHITE; p.textSize = 16f * d * fs
        c.drawText(label, r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2, p)
      }
    }

    /** The top handle sets the key height; the bottom one raises the keyboard. */
    private fun resizeTouch(e: MotionEvent) {
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          grip = if (e.y < 48 * d) 1 else if (e.y > resizeBottom - 48 * d) 2 else 0
          // rawY, because the view itself grows and shrinks while dragging.
          gripY = e.rawY; gripFrom = if (grip == 1) minOf(prefs.getInt("height", 80), maxHeight) else prefs.getInt("lift", 0)
        }
        MotionEvent.ACTION_MOVE -> if (grip != 0) {
          val up = (gripY - e.rawY) / d
          val key = if (grip == 1) "height" else "lift"
          val value = if (grip == 1) (gripFrom + up * 100 / (266 + numbers)).toInt().coerceIn(minOf(60, maxHeight), maxHeight)
            else (gripFrom + up).toInt().coerceIn(0, 120)
          if (value != prefs.getInt(key, if (grip == 1) 80 else 0)) prefs.edit().putInt(key, value).apply()
        }
        MotionEvent.ACTION_UP -> {
          if (grip == 0 && resetButton().contains(e.x, e.y)) prefs.edit().remove("height").remove("lift").apply()
          else if (grip == 0 && doneButton().contains(e.x, e.y)) prefs.edit().putBoolean("resizing", false).apply()
          grip = 0
        }
        MotionEvent.ACTION_CANCEL -> grip = 0
      }
    }
    private val fs get() = prefs.getInt("font", 100) / 100f
    private val lift get() = prefs.getInt("lift", 0) * d
    // Four-row layouts use the number row's space, so it is always there for them.
    private val numbers get() = if (letters().size == 4 || prefs.getBoolean("numbers", true)) 46 else 0
    private var repeatId = "del"
    private val repeat = object : Runnable { override fun run() { press(repeatId); postDelayed(this, 60) } }
    private val thumbs = HashMap<String, Bitmap?>()
    private val clipRow get() = 88 * d * h
    private var held: String? = null
    private val longClip = Runnable {
      if (inGrid && !scrolled) clipAt(pressX, pressY)?.let { held = it; scrolled = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); invalidate() }
    }
    private fun tapClip(x: Float, y: Float) {
      val entry = clipAt(x, y); val open = held; held = null
      if (open == null) entry?.let(::pasteClip)
      else if (entry == open) { // upper half pins, lower half deletes
        if ((y - gridTop + scroll) % clipRow < clipRow / 2) togglePin(open)
        else { if (open in pins) togglePin(open); save(history - open) }
      }
      invalidate()
    }
    private fun thumb(name: String) = thumbs.getOrPut(name) {
      BitmapFactory.decodeFile(File(clipDir, name).path, BitmapFactory.Options().apply { inSampleSize = 8 }) }
    private fun clipAt(x: Float, y: Float) = clips().getOrNull(((y - gridTop + scroll) / clipRow).toInt() * 2 + if (x > width / 2) 1 else 0)
    private val longComma = Runnable {
      down?.let { k ->
        alts = "\uE000\uE001\uE002\uE003"; alt = 0; altLeft = k.r.left.coerceIn(0f, maxOf(0f, width - altWidth * 4)); altTop = k.r.top - 50 * d
        down = null; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); invalidate()
      }
    }
    private var dragged = false; private var dragX = 0f; private var dragY = 0f
    private var alts = ""; private var alt = 0; private var altLeft = 0f; private var altTop = 0f
    private val altWidth get() = 40 * d
    private val longLetter = Runnable {
      val k = down
      val found = k?.let { ACCENTS[lang]?.get(it.id.single()) }
      if (k != null && found != null && !swiping) {
        alts = found; alt = 0
        // The first choice sits over the key; the popup never leaves the screen.
        altLeft = (k.r.centerX() - altWidth / 2).coerceIn(0f, maxOf(0f, width - altWidth * found.length))
        altTop = maxOf(0f, k.r.top - 50 * d)
        alt = ((k.r.centerX() - altLeft) / altWidth).toInt().coerceIn(0, found.length - 1)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); invalidate()
      }
    }
    private var tones = listOf<String>(); private var tone = 0; private var toneLeft = 0f; private var toneTop = 0f
    private val toneWidth get() = minOf(46 * d, width / 6f)
    private var pressX = 0f; private var pressY = 0f
    private val longEmoji = Runnable {
      val found = emojiAt(pressX, pressY)?.let { Emoji.tones(it) }
      if (inGrid && !scrolled && found != null) {
        tones = found; tone = 0
        toneLeft = (pressX - toneWidth / 2).coerceIn(0f, maxOf(0f, width - toneWidth * found.size))
        toneTop = maxOf(0f, pressY - 70 * d)
        tone = ((pressX - toneLeft) / toneWidth).toInt().coerceIn(0, found.size - 1)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); invalidate()
      }
    }
    private var writing = false
    private val trace = Path()
    /** Ink may start anywhere above the bottom row except on delete, the candidate bar included. */
    private fun inPad(x: Float, y: Float): Boolean {
      if (page != "abc" || !handwriting() || y >= (210 + numbers) * d * h) return false
      if (y < 48 * d * h) return x >= 48 * d && x <= width - 48 * d // menu and mic stay buttons
      return keys.firstOrNull { it.id == "del" }?.r?.contains(x, y) != true
    }
    /** A tap on the middle of the top bar: a candidate, the clipboard or a suggestion. */
    private fun barTap(x: Float) {
      val paste = clip
      if (cands.isNotEmpty()) {
        val slot = ((x - 48 * d) * 6 / (width - 96 * d)).toInt()
        val from = if (candPage * 5 < cands.size) candPage * 5 else 0
        if (slot >= 5 && cands.size > 5) candPage = if ((candPage + 1) * 5 < cands.size) candPage + 1 else 0
        else cands.getOrNull(from + slot)?.let(::choose)
      }
      else if (paste != null && raw.isEmpty()) { commit(); currentInputConnection.commitText(paste, 1); clip = null
        prefs.edit().putLong("pasted", getSystemService(ClipboardManager::class.java).primaryClipDescription?.timestamp ?: 0L).apply(); refresh() }
      else bar.getOrNull(((x - 48 * d) * 3 / (width - 96 * d)).toInt())?.let(::pick)
    }
    private var shownPage = "abc"; private var anim = 1f; private var fromPanel = false
    private var flashId = ""; private var flashAt = 0L
    private val animator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
      duration = 200; interpolator = android.view.animation.DecelerateInterpolator()
      addUpdateListener { anim = it.animatedValue as Float; invalidate() }
    }
    /** The three lines fold into a back arrow as a panel opens. [m] runs from 0 to 1. */
    private fun menuButton(c: Canvas, m: Float, color: Int) {
      val x = 26 * d; val y = 25 * d * h
      fun mix(a: Float, b: Float) = (a + (b - a) * m - 12) * d
      p.color = color; p.strokeWidth = 1.9f * d; p.strokeCap = Paint.Cap.ROUND
      c.drawLine(x + mix(4f, 5f), y + mix(7f, 12f), x + mix(20f, 12f), y + mix(7f, 5f), p)
      c.drawLine(x + mix(4f, 5f), y + mix(12f, 12f), x + mix(20f, 20f), y + mix(12f, 12f), p)
      c.drawLine(x + mix(4f, 5f), y + mix(17f, 12f), x + mix(20f, 12f), y + mix(17f, 19f), p)
    }
    /** A lone vowel sign is shown on a dotted circle. */
    private val groups = mapOf("ㄱ" to "ㄱㅋ", "ㄴ" to "ㄴㄹ", "ㄷ" to "ㄷㅌ", "ㅂ" to "ㅂㅍ", "ㅅ" to "ㅅㅎ", "ㅈ" to "ㅈㅊ", "ㅇ" to "ㅇㅁ")
    private fun label(s: String) = if (lang == "ko" && layoutName() == "천지인" && s in groups) groups.getValue(s)
      else if (lang == "zh-hant" && layoutName() == "Cangjie" && s.length == 1 && s[0] in 'a'..'z') Cjk.preedit("Cangjie", s)
      else if (s.length == 1 && !s[0].isLetter() && isWordChar(s[0])) "◌$s" else s
    private fun cased(ch: Char) = (if (shift > 0) up(ch, lang) else ch).toString()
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

    fun resetScroll() { scroll = 0f; scroller.forceFinished(true) }
    private fun maxScroll() = maxOf(0f, (if (page == "clips") (history.size + 1) / 2 * clipRow
      else (Emoji.list(tab, recent).size + 7) / 8 * 46 * d * h) - (gridBottom - gridTop))
    override fun computeScroll() { if (scroller.computeScrollOffset()) { scroll = scroller.currY.toFloat(); invalidate() } }

    private var oneSide = 0; private var shownSide = 2; private var open = 0f
    private val slide = android.animation.ValueAnimator().apply {
      duration = 220; interpolator = android.view.animation.DecelerateInterpolator()
      addUpdateListener { open = it.animatedValue as Float; invalidate() }
    }
    private fun layout() {
      val full = width / d; val out = ArrayList<Key>(); val n = numbers
      val typing = page !in PANELS && page != "emoji"
      val side = if (typing) prefs.getInt("onehand", 0) else 0 // 1 = left hand, 2 = right hand
      if (side != oneSide) {
        oneSide = side
        if (side != 0) shownSide = side
        slide.cancel(); slide.setFloatValues(open, if (side != 0) 1f else 0f); slide.start()
      }
      if (!typing) { slide.cancel(); open = 0f; oneSide = 0 }
      val w = full * (1f - .18f * open)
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
        "pad" -> {
          val c = (w - 24) / 4.4f; val step = 52 + n / 4f
          fun cell(id: String, x: Float, row: Int, kw: Float) = add(id, x, 52f + row * step, kw, step - 6)
          listOf("+", "-", "*", "/").forEachIndexed { r, s -> cell(s, 4f, r, c * .7f) }
          listOf("123", "456", "789").forEachIndexed { r, digits ->
            digits.forEachIndexed { i, ch -> cell(ch.toString(), 8 + c * .7f + i * (c * 1.0f + 4), r, c) } }
          listOf("abc", "0", "#").forEachIndexed { i, s -> cell(s, 8 + c * .7f + i * (c + 4), 3, c) }
          listOf("del", "space", ".", "enter").forEachIndexed { r, s -> cell(s, 20 + c * 3.7f, r, w - 24 - c * 3.7f) } }
        "emoji" -> {
          add("abc", 6f, 218f + n, 52f); add("del", w - 58, 218f + n, 52f)
          Emoji.tabs.forEachIndexed { i, t -> add("tab$i:$t", 62 + i * (w - 124) / 10, 222f + n, (w - 124) / 10, 34f) } }
        "menu" -> listOf("m:select", "m:clips", "m:resize", "m:settings").forEachIndexed { i, id ->
          add(id, 8f + i % 2 * (w - 8) / 2, 58f + i / 2 * (64 + n / 4f), (w - 24) / 2, 56f) }
        "select" -> {
          val c = (w - 20) / 4; val step = 52 + n / 4f
          fun cell(id: String, col: Int, row: Int, tall: Int = 1) =
            add(id, 4 + col * (c + 4), 52 + row * step, c, tall * step - 6)
          cell("s:left", 0, 0, 3); cell("s:up", 1, 0); cell("s:mode", 1, 1); cell("s:down", 1, 2); cell("s:right", 2, 0, 3)
          cell("s:home", 0, 3); cell("s:cut", 1, 3); cell("s:end", 2, 3)
          cell("s:all", 3, 0); cell("s:copy", 3, 1); cell("s:paste", 3, 2); cell("del", 3, 3) }
        "clips" -> add("clipclear", w / 2 - 120, 230f + n, 240f, 32f)
        "abc" -> {
          val rows = letters()
          val (top, mid, low) = rows.takeLast(3)
          // Rows with 11 or 12 letters get narrower keys so they fit the screen.
          // 천지인 and Stroke have few keys, so theirs are wide.
          val wide = lang in Cjk.LANGS && (layoutName() == "천지인" || layoutName() == "Stroke")
          fun fit(s: String) = if (wide) (w - 2 * u * 1.3f - 24) / 4.4f else minOf(u, (w - 8 - 4 * (s.length - 1)) / maxOf(1, s.length))
          if (handwriting()) { add("del", w - 54, 52f + n, 50f, 156f); bottom("123") } else {
          if (rows.size == 4) row(rows[0], 50f, fit(rows[0]), 42f) else if (n > 0) row("1234567890", 50f, u, 42f)
          row(top, 52f + n, fit(top)); row(mid, 106f + n, fit(mid))
          // A long third row (Dvorak) gets narrower keys so it clears shift and delete.
          val edge = if (low.length > 7) u * 1.1f else u * 1.3f
          row(low, 160f + n, if (wide) fit(low) else minOf(u, (w - 2 * edge - 16 - 4 * (low.length - 1)) / maxOf(1, low.length)))
          if (!caseless() || layered() != null) add("shift", 4f, 160f + n, edge)
          add("del", w - 4 - edge, 160f + n, edge); bottom("123") } }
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
      // Split: squeeze each half and open a gap in the middle. Space is cut in two.
      if (typing && page != "pad" && side == 0 && prefs.getBoolean("split", false) && resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
        val gap = width * .16f; val scale = (width - gap) / width; val middle = width / 2f
        val halves = ArrayList<Key>()
        for (k in out) {
          val r = k.r
          fun put(a: Float, b: Float, shift: Float) = halves.add(Key(k.id, RectF(a * scale + shift, r.top, b * scale + shift, r.bottom)))
          if (k.id == "space") { put(r.left, middle - 2 * d, 0f); put(middle + 2 * d, r.right, gap) }
          else put(r.left, r.right, if (r.centerX() > middle + d) gap else 0f)
        }
        keys = halves; return
      }
      if (open > 0f) {
        val strip = full - w
        if (shownSide == 2) out.forEach { it.r.offset(strip * d, 0f) }
        val x = if (shownSide == 1) w + 4 else strip - full * .18f + 4
        val bw = full * .18f - 8; add("oh:swap", x, 80f, bw, 56f); add("oh:off", x, 150f, bw, 56f)
      }
      keys = out
    }

    override fun onDraw(c: Canvas) {
      layout()
      if (shownPage != page) {
        fromPanel = shownPage in PANELS
        val animate = fromPanel || page in PANELS
        shownPage = page; animator.cancel()
        if (animate) { anim = 0f; animator.start() } else anim = 1f
      }
      val strings = Strings.of(lang)
      val morph = if (page in PANELS) (if (fromPanel) 1f else anim) else (if (fromPanel) 1f - anim else 0f)
      val picture = wallpaper
      // Over a picture the keys are see-through so the picture shows.
      val face = Look.face(context, prefs).let { if (picture == null) it else (it and 0x00FFFFFF) or (0xB0 shl 24) }
      val accent = Look.accent(prefs); val borders = prefs.getBoolean("borders", true)
      val ink = if (dark) Color.WHITE else Color.BLACK
      p.color = Look.board(context, prefs)
      if (glass) {
        glassKeys.picture = picture; glassKeys.dark = dark
        val rects = keys.filter { !it.id.startsWith("tab") }.map { RectF(it.r) }
        if (rects != glassKeys.keys) post { glassKeys.keys = rects }
      } else c.drawRoundRect(0f, 0f, width.toFloat(), height + 40 * d, 26 * d, 26 * d, p)
      if (picture != null && !glass) { // centre-crop, clipped to the rounded top
        val scale = maxOf(width.toFloat() / picture.width, height.toFloat() / picture.height)
        val bw = picture.width * scale; val bh = picture.height * scale
        c.save()
        c.clipPath(Path().apply { addRoundRect(0f, 0f, width.toFloat(), height + 40 * d, 26 * d, 26 * d, Path.Direction.CW) })
        c.drawBitmap(picture, null, RectF((width - bw) / 2, (height - bh) / 2, (width + bw) / 2, (height + bh) / 2), p)
        p.color = if (dark) 0x66000000 else 0x40FFFFFF; c.drawPaint(p); c.restore()
      }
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
        text(if (list.isEmpty()) strings.noEmoji else "Emoji", width / 2f, 24 * d * h, 14f, Color.GRAY)
      } else if (page in PANELS) {
        menuButton(c, morph, ink)
        text(when (page) { "select" -> strings.select; "clips" -> strings.clips; else -> strings.menu }, width / 2f, 25 * d * h, 16f)
        if (page == "clips") {
          if (history.isEmpty()) text(strings.noClips, width / 2f, 120 * d * h, 14f, Color.GRAY)
          scroll = scroll.coerceIn(0f, maxScroll())
          c.save(); c.clipRect(0f, gridTop, width.toFloat(), gridBottom)
          clips().forEachIndexed { i, entry ->
            val top = gridTop + i / 2 * clipRow - scroll
            if (top < gridBottom && top + clipRow > gridTop) {
              val card = RectF(i % 2 * width / 2f + 4 * d, top + 3 * d, (i % 2 + 1) * width / 2f - 4 * d, top + clipRow - 3 * d)
              p.color = face; c.drawRoundRect(card, 14 * d, 14 * d, p)
              c.save(); c.clipPath(Path().apply { addRoundRect(card, 14 * d, 14 * d, Path.Direction.CW) })
              if (entry == held) {
                text(if (entry in pins) (if (lang == "vi") "Bỏ ghim" else "Unpin") else (if (lang == "vi") "Ghim" else "Pin"), card.centerX(), top + clipRow * .28f, 15f, accent)
                text(if (lang == "vi") "Xóa" else "Delete", card.centerX(), top + clipRow * .72f, 15f, 0xFFFF6B6B.toInt())
              } else if (entry[0] == IMAGE) thumb(entry.substring(1))?.let {
                val scale = maxOf(card.width() / it.width, card.height() / it.height)
                val bw = it.width * scale / 2; val bh = it.height * scale / 2
                c.drawBitmap(it, null, RectF(card.centerX() - bw, card.centerY() - bh, card.centerX() + bw, card.centerY() + bh), p)
              } else {
                p.textAlign = Paint.Align.LEFT; p.textSize = 13 * d * fs; p.color = ink
                var rest = entry.take(200).replace('\n', ' ')
                var line = 0
                while (rest.isNotEmpty() && line < 3) {
                  val n = maxOf(1, p.breakText(rest, true, card.width() - 20 * d, null))
                  val cut = if (n < rest.length) rest.lastIndexOf(' ', n).takeIf { it > 0 } ?: n else n
                  val part = rest.take(cut); rest = rest.drop(cut).trimStart()
                  c.drawText(if (line == 2 && rest.isNotEmpty()) part.dropLast(1) + "…" else part, card.left + 10 * d, card.top + 20 * d * h + line * 19 * d * h, p)
                  line++
                }
                p.textAlign = Paint.Align.CENTER
              }
              if (entry in pins) { p.color = accent; c.drawCircle(card.right - 9 * d, card.top + 9 * d, 3.5f * d, p) }
              c.restore()
            }
          }
          c.restore()
        }
      } else {
        menuButton(c, morph, ink)
        val paste = clip; val barWidth = width - 96 * d
        if (cands.isNotEmpty()) {
          val from = if (candPage * 5 < cands.size) candPage * 5 else 0
          cands.drop(from).take(5).forEachIndexed { i, t ->
            text(t.text, 48 * d + barWidth * (i * 2 + 1) / 12, 25 * d * h, if (t.text.length > 3) 13f else 19f) }
          if (cands.size > 5) text("›", 48 * d + barWidth * 11 / 12, 25 * d * h, 24f)
        } else if (paste != null && raw.isEmpty() && this@Ime.ink.isEmpty()) {
          text(strings.paste, width / 2f, 15 * d * h, 15f)
          text(paste.replace('\n', ' ').take(28), width / 2f, 34 * d * h, 12f, Color.GRAY)
        } else bar.forEachIndexed { i, t ->
          text(t, 48 * d + barWidth * (i * 2 + 1) / 6, 25 * d * h, 17f)
          if (i > 0) c.drawRect(48 * d + barWidth * i / 3, 12 * d * h, 48 * d + barWidth * i / 3 + d, 38 * d * h, p.apply { color = 0x33888888 }) }
        icon(c, "mic", width - 26 * d, 25 * d * h, ink)
      }
      val layer = c.saveLayerAlpha(0f, 46 * d * h, width.toFloat(), height.toFloat(), (anim * 255).toInt())
      c.translate(0f, (1f - anim) * 18 * d)
      val flash = 1f - (android.os.SystemClock.uptimeMillis() - flashAt) / 220f
      for (k in keys) {
        val r = k.r; val x = r.centerX(); val y = r.centerY()
        if (k.id.startsWith("tab")) {
          val active = k.id.substring(3).substringBefore(':').toInt() == tab
          c.save(); c.scale(.75f, .75f, x, y); icon(c, k.id.substringAfter(':'), x, y, if (active) 0xFF4C8DFF.toInt() else Color.GRAY); c.restore()
          continue
        }
        val pressed = k == down || (k.id == "s:mode" && selecting)
        p.color = if (pressed) Color.GRAY else if (k.id == "enter") accent else face
        val shrink = if (page in PANELS && k == down) 2 * d else 0f
        if (!glass && (borders || page in PANELS || k.id == "space") || pressed || k.id == "enter") c.drawRoundRect(r.left + shrink, r.top + shrink, r.right - shrink, r.bottom - shrink, 9 * d, 9 * d, p)
        if (flash > 0f && k.id == flashId) { p.color = (accent and 0x00FFFFFF) or ((flash * 110).toInt() shl 24); c.drawRoundRect(r, 9 * d, 9 * d, p) }
        /** Icon on the left, label in the middle. */
        fun wide(label: String) { icon(c, k.id, r.left + 30 * d, y, ink); text(label, x, y, 15f) }
        when (k.id) {
          "m:select" -> wide(strings.select)
          "m:clips" -> wide(strings.clips)
          "m:settings" -> wide(strings.settings)
          "m:resize" -> wide(if (lang == "vi") "Kích thước" else "Resize")
          "clipclear" -> wide(strings.clear)
          "s:mode" -> text(strings.mode, x, y, 14f)
          "s:all" -> text(strings.all, x, y, 14f)
          "s:copy" -> text(strings.copy, x, y, 14f, if (hasSelection) ink else Color.GRAY)
          "s:cut" -> text(strings.cut, x, y, 14f, if (hasSelection) ink else Color.GRAY)
          "s:paste" -> text(strings.paste, x, y, 14f)
          "s:left", "s:right", "s:up", "s:down", "s:home", "s:end" -> icon(c, k.id, x, y, ink)
          "globe", "shift", "del" -> icon(c, k.id, x, y, ink)
          "enter" -> icon(c, k.id, x, y, Color.WHITE)
          "oh:swap" -> icon(c, if (prefs.getInt("onehand", 0) == 1) "s:right" else "s:left", x, y, ink)
          "oh:off" -> icon(c, "s:all", x, y, ink)
          "space" -> text(LANGS.getValue(lang), x, y, 14f, Color.GRAY)
          "\u200C" -> text("¦", x, y, 22f)
          "," -> { c.save(); c.scale(.5f, .5f, x, r.top + 10 * d * h); icon(c, "emoji", x, r.top + 10 * d * h, ink); c.restore(); text(punct(lang, ","), x, y + 3 * d * h, 20f) }
          "abc" -> text("ABC", x, y, 15f)
          "123" -> text("?123", x, y, 15f)
          "#+=" -> text("#+=", x, y, 15f)
          else -> text(if (page == "abc" && shift > 0) k.id.uppercase(loc(lang)) else if (page == "abc") label(punct(lang, k.id)) else k.id, x, y, 22f)
        }
      }
      c.restoreToCount(layer)
      if (page == "abc" && handwriting()) {
        p.color = if (dark) Color.WHITE else Color.BLACK; p.strokeWidth = 4 * d; p.strokeCap = Paint.Cap.ROUND
        p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND
        for (stroke in this@Ime.ink + listOf(if (writing) path else emptyList())) {
          if (stroke.isEmpty()) continue
          trace.rewind(); trace.moveTo(stroke[0].first, stroke[0].second)
          for ((x, y) in stroke) trace.lineTo(x, y)
          c.drawPath(trace, p)
        }
        p.style = Paint.Style.FILL
      }
      if (flash > 0f) postInvalidateOnAnimation()
      down?.takeIf { alts.isEmpty() && !swiping && !dragged && page !in PANELS && page != "emoji" && it.id.length == 1 }?.let {
        p.color = face; p.setShadowLayer(8 * d, 0f, 2 * d, 0x55000000)
        c.drawRoundRect(it.r.left - 8 * d, it.r.top - 50 * d, it.r.right + 8 * d, it.r.top, 12 * d, 12 * d, p); p.clearShadowLayer()
        text(if (page != "abc") it.id else if (shift > 0) label(it.id).uppercase(loc(lang)) else label(punct(lang, it.id)), it.r.centerX(), it.r.top - 25 * d, 34f) }
      if (alts.isNotEmpty()) {
        p.color = face; p.setShadowLayer(8 * d, 0f, 2 * d, 0x55000000)
        c.drawRoundRect(altLeft, altTop, altLeft + altWidth * alts.length, altTop + 48 * d, 12 * d, 12 * d, p); p.clearShadowLayer()
        alts.forEachIndexed { i, ch ->
          val x = altLeft + altWidth * i
          if (i == alt) { p.color = accent; c.drawRoundRect(x + 2 * d, altTop + 3 * d, x + altWidth - 2 * d, altTop + 45 * d, 9 * d, 9 * d, p) }
          if (ch >= '\uE000' && ch <= '\uE003') icon(c, listOf("emoji", "m:settings", "s:right", "s:all")[ch - '\uE000'], x + altWidth / 2, altTop + 24 * d, if (i == alt) Color.WHITE else ink)
          else text(cased(ch), x + altWidth / 2, altTop + 24 * d, 24f, if (i == alt) Color.WHITE else ink) }
      }
      if (tones.isNotEmpty()) {
        p.color = face; p.setShadowLayer(8 * d, 0f, 2 * d, 0x55000000)
        c.drawRoundRect(toneLeft, toneTop, toneLeft + toneWidth * tones.size, toneTop + 48 * d, 12 * d, 12 * d, p); p.clearShadowLayer()
        ep.textSize = 29 * d
        tones.forEachIndexed { i, e ->
          val x = toneLeft + toneWidth * i
          if (i == tone) { p.color = (accent and 0x00FFFFFF) or (0x55 shl 24); c.drawRoundRect(x + 2 * d, toneTop + 3 * d, x + toneWidth - 2 * d, toneTop + 45 * d, 9 * d, 9 * d, p) }
          c.drawText(e, x + toneWidth / 2, toneTop + 34 * d, ep) }
      }
      if (swiping) { p.color = (accent and 0x00FFFFFF) or (0x99 shl 24); p.strokeWidth = 5 * d; p.strokeCap = Paint.Cap.ROUND
        path.zipWithNext { a, b -> c.drawLine(a.first, a.second, b.first, b.second, p) } }
      if (resizing) drawResize(c, accent)
    }

    /** Line icons drawn on a 24x24 grid. */
    private fun icon(c: Canvas, id: String, x: Float, y: Float, color: Int) {
      val q = Path()
      fun line(vararg v: Float) { q.moveTo(v[0], v[1]); for (i in 2 until v.size step 2) q.lineTo(v[i], v[i + 1]) }
      p.color = color; p.style = Paint.Style.STROKE; p.strokeWidth = 1.7f
      p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
      c.save(); c.translate(x - 12 * d, y - 12 * d); c.scale(d, d)
      when (id) {
        "s:left" -> { line(20f, 12f, 4f, 12f); line(10f, 6f, 4f, 12f, 10f, 18f) }
        "s:right" -> { line(4f, 12f, 20f, 12f); line(14f, 6f, 20f, 12f, 14f, 18f) }
        "s:up" -> { line(12f, 20f, 12f, 4f); line(6f, 10f, 12f, 4f, 18f, 10f) }
        "s:down" -> { line(12f, 4f, 12f, 20f); line(6f, 14f, 12f, 20f, 18f, 14f) }
        "s:home" -> { line(4f, 5f, 4f, 19f); line(21f, 12f, 8f, 12f); line(13f, 7f, 8f, 12f, 13f, 17f) }
        "s:end" -> { line(20f, 5f, 20f, 19f); line(3f, 12f, 16f, 12f); line(11f, 7f, 16f, 12f, 11f, 17f) }
        "s:mode", "m:select" -> { line(9f, 4f, 15f, 4f); line(12f, 4f, 12f, 20f); line(9f, 20f, 15f, 20f); line(7f, 8f, 3f, 12f, 7f, 16f); line(17f, 8f, 21f, 12f, 17f, 16f) }
        "s:all" -> {
          for ((a, b) in listOf(3f to 3f, 21f to 3f, 3f to 21f, 21f to 21f)) { val dx = if (a < 12) 5f else -5f; line(a + dx, b, a, b, a, b + dx * if ((a < 12) == (b < 12)) 1f else -1f) }
          q.addRect(8f, 8f, 16f, 16f, Path.Direction.CW) }
        "s:copy" -> { q.addRoundRect(9f, 9f, 21f, 21f, 2f, 2f, Path.Direction.CW); line(5f, 15f, 3f, 15f, 3f, 3f, 15f, 3f, 15f, 5f) }
        "s:cut" -> { q.addCircle(6f, 6f, 3f, Path.Direction.CW); q.addCircle(6f, 18f, 3f, Path.Direction.CW); line(8.5f, 8f, 20f, 18f); line(8.5f, 16f, 20f, 6f) }
        "s:paste", "m:clips" -> { line(8f, 5f, 5f, 5f, 5f, 22f, 19f, 22f, 19f, 5f, 16f, 5f); q.addRoundRect(8f, 2.5f, 16f, 7.5f, 1.5f, 1.5f, Path.Direction.CW); line(9f, 12f, 15f, 12f); line(9f, 16f, 15f, 16f) }
        "m:settings" -> {
          q.addCircle(12f, 12f, 3f, Path.Direction.CW); q.addCircle(12f, 12f, 7f, Path.Direction.CW)
          for (n in 0 until 8) { val a = n * Math.PI / 4; val cx = kotlin.math.cos(a).toFloat(); val cy = kotlin.math.sin(a).toFloat()
            line(12f + 7f * cx, 12f + 7f * cy, 12f + 10f * cx, 12f + 10f * cy) } }
        "m:resize" -> { line(12f, 3f, 12f, 21f); line(8f, 7f, 12f, 3f, 16f, 7f); line(8f, 17f, 12f, 21f, 16f, 17f) }
        "clipclear" -> { line(4f, 7f, 20f, 7f); line(9f, 7f, 9f, 4f, 15f, 4f, 15f, 7f); line(6f, 7f, 7f, 21f, 17f, 21f, 18f, 7f) }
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
      if (private || lang == "ko" || !dict.ready(lang) || page != "abc" || k.id.length != 1 || !k.id[0].isLetter()) return k
      if (kotlin.math.abs(x - k.r.centerX()) < k.r.width() * .25f && kotlin.math.abs(y - k.r.centerY()) < k.r.height() * .25f) return k
      val starts = dict.prefixes(lang)
      fun weight(c: String): Int {
        val typed = raw + if (shift > 0) c.uppercase(loc(lang)) else c
        return starts[Telex.bare((if (lang == "vi") Telex.compose(typed) else typed).lowercase(loc(lang)))] ?: 0
      }
      val own = weight(k.id)
      val other = keys.filter { it.id.length == 1 && it.id[0].isLetter() && it != k }
        .filter { kotlin.math.hypot(maxOf(it.r.left - x, x - it.r.right, 0f), maxOf(it.r.top - y, y - it.r.bottom, 0f)) < 12 * d }
        .maxByOrNull { weight(it.id) } ?: return k
      val w = weight(other.id)
      return if (w >= 500 && w / 15 > own) other else k
    }

    private fun emojiAt(x: Float, y: Float) =
      Emoji.list(tab, recent).getOrNull(((y - gridTop + scroll) / (46 * d * h)).toInt() * 8 + (x * 8 / width).toInt().coerceIn(0, 7))

    private fun typeEmoji(e: String) {
      commit(); currentInputConnection?.commitText(e, 1); prev = ""
      prefs.edit().putString("recent", (listOf(e) + recent).distinct().take(32).joinToString(" ")).apply()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
      if (resizing) {
        for (r in listOf(longComma, longPad, longLetter, longEmoji, longClip, repeat)) removeCallbacks(r)
        down = null; alts = ""; tones = emptyList(); swiping = false; inGrid = false; writing = false; micArmed = false
        resizeTouch(e); invalidate(); return true
      }
      val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
          removeCallbacks(longComma); removeCallbacks(longPad); removeCallbacks(longLetter); removeCallbacks(longEmoji); removeCallbacks(longClip); removeCallbacks(repeat); tones = emptyList()
          down?.let { if (!repeats(it.id) && !dragged) press(if (alts.isEmpty()) it.id else alts[alt].toString()) }
          alts = ""; dragged = false; dragX = x; dragY = y // fast two-thumb typing
          down = null; swiping = false; inGrid = false; micArmed = false; path.clear(); path.add(x to y)
          if (writing) { writing = false }
          if (inPad(x, y)) { writing = true; owner = e.getPointerId(i)
            recognising?.let(main::removeCallbacks); ticket++
          } else if ((page == "emoji" || page == "clips") && y > gridTop && y < gridBottom) {
            scroller.forceFinished(true); inGrid = true; scrolled = false; startY = y; lastY = y
            velocity = VelocityTracker.obtain().apply { addMovement(e) }
            pressX = x; pressY = y; if (page == "emoji") postDelayed(longEmoji, 350) else postDelayed(longClip, 400)
          } else if (page != "emoji" && y < 48 * d * h) {
            if (x < 48 * d) press(if (page in PANELS) "abc" else "menu")
            else if (page in PANELS) Unit
            else if (x > width - 48 * d) { micArmed = true; owner = e.getPointerId(i) } // opens on release
            else barTap(x)
          } else {
            // Fingers land below the spot the eye aims at, so read letter rows a little higher.
            val ty = if (page == "abc" && y < (214 + numbers) * d * h) y - 5 * d * h else y
            down = hit(x, ty)?.let { guess(it, x, ty) }; owner = e.getPointerId(i)
            if (down != null && prefs.getBoolean("vibrate", true)) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            down?.id?.takeIf(::repeats)?.let { repeatId = it; press(it); postDelayed(repeat, 400) }
            if (down?.id == ",") postDelayed(longComma, 350)
            if (down?.id == "123") postDelayed(longPad, 350)
            if (page == "abc" && down?.id?.singleOrNull()?.let { ACCENTS[lang]?.containsKey(it) } == true) postDelayed(longLetter, 350)
          }
        }
        MotionEvent.ACTION_MOVE -> {
          // A finger that travels is not a tap on the mic.
          val at = e.findPointerIndex(owner)
          if (micArmed && at >= 0 && kotlin.math.hypot(e.getX(at) - path[0].first, e.getY(at) - path[0].second) > 10 * d) micArmed = false
          val k = down
          if (writing) {
            if (at >= 0) { // keep every sample the screen reported, not just the latest per frame
              for (k in 0 until e.historySize) path.add(e.getHistoricalX(at, k) to e.getHistoricalY(at, k))
              path.add(e.getX(at) to e.getY(at))
            }
          }
          else if (k?.id == "space" && at >= 0) {
            val dx = e.getX(at) - dragX; val dy = e.getY(at) - dragY
            val across = kotlin.math.abs(dx) > kotlin.math.abs(dy)
            if (kotlin.math.abs(if (across) dx else dy) > (if (across) 12 else 24) * d) {
              if (!dragged) { commit(); dragged = true; last = ""; prev = ""; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
              move(if (across) { if (dx < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT }
                else if (dy < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN)
              dragX = e.getX(at); dragY = e.getY(at); invalidate()
            }
          }
          else if (alts.isNotEmpty()) {
            if (at >= 0) alt = ((e.getX(at) - altLeft) / altWidth).toInt().coerceIn(0, alts.length - 1)
          } else if (tones.isNotEmpty()) {
            tone = ((e.x - toneLeft) / toneWidth).toInt().coerceIn(0, tones.size - 1)
          } else if (inGrid) {
            velocity?.addMovement(e)
            if (kotlin.math.abs(e.y - startY) > 8 * d) { scrolled = true; removeCallbacks(longEmoji); removeCallbacks(longClip) }
            if (scrolled) scroll = (scroll + lastY - e.y).coerceIn(0f, maxScroll())
            lastY = e.y
          } else if (e.findPointerIndex(owner) >= 0 && k != null && page == "abc" && !private && k.id.length == 1 && k.id[0].isLetter() && lang !in CASELESS && prefs.getBoolean("swipe", true)) {
            val at = e.findPointerIndex(owner); val mx = e.getX(at); val my = e.getY(at)
            path.add(mx to my)
            if (!k.r.contains(mx, my)) removeCallbacks(longLetter)
            if (!k.r.contains(mx, my) && kotlin.math.hypot(mx - path[0].first, my - path[0].second) > width * .13f) swiping = true
          }
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
          if (!inGrid && e.getPointerId(i) != owner) return true // an earlier finger, already typed
          removeCallbacks(repeat); removeCallbacks(longComma); removeCallbacks(longPad); removeCallbacks(longLetter); removeCallbacks(longEmoji); removeCallbacks(longClip)
          val k = down; down = null
          if (k != null && page in PANELS) { flashId = k.id; flashAt = android.os.SystemClock.uptimeMillis() }
          if (writing) {
            writing = false
            val (sx, sy) = path[0]
            // Started on the bar and never travelled: that was a tap, not a stroke.
            if (sy < 48 * d * h && path.all { kotlin.math.hypot(it.first - sx, it.second - sy) < 10 * d }) {
              path.clear(); barTap(sx); if (this@Ime.ink.isNotEmpty()) refresh()
            } else { this@Ime.ink.add(path.toList()); path.clear(); candPage = 0; refresh() }
          } else if (tones.isNotEmpty()) {
            val chosen = tones[tone]; tones = emptyList(); inGrid = false
            velocity?.recycle(); velocity = null; typeEmoji(chosen)
          } else if (alts.isNotEmpty()) {
            val chosen = alts[alt].toString(); alts = ""; press(chosen)
          } else if (micArmed) {
            micArmed = false; if (x > width - 48 * d && y < 48 * d * h) press("mic")
          } else if (inGrid) {
            inGrid = false
            if (!scrolled) { if (page == "clips") tapClip(x, y) else emojiAt(x, y)?.let(::typeEmoji) } else velocity?.let {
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
          } else if (dragged) { dragged = false; refresh() }
          else if (k != null && !repeats(k.id)) press(k.id)
        }
        MotionEvent.ACTION_CANCEL -> { writing = false; removeCallbacks(repeat); removeCallbacks(longComma); removeCallbacks(longPad); removeCallbacks(longLetter); removeCallbacks(longEmoji); removeCallbacks(longClip); tones = emptyList(); alts = ""; down = null; swiping = false; inGrid = false; micArmed = false }
      }
      invalidate(); return true
    }
  }
}
