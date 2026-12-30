package com.gin.ginboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar

open class GinIME : InputMethodService(), KbListener {
    private lateinit var th: Theme
    internal var kb: KeyboardView? = null
    internal var bar: Smartbar? = null
    internal var content: FrameLayout? = null
    private var emoji: EmojiPanel? = null
    internal var clip: ClipPanel? = null
    internal var tools: ToolsPanel? = null
    internal var edit: EditPanel? = null
    private var kbBox: View? = null
    private var resizeBar: View? = null
    internal var panel = "kb"
    private var builtVer = -1

    internal val raw = StringBuilder()
    private var composing = ""
    private var page = Layouts.LETTERS
    private var shift = 0
    private var lastShiftTap = 0L
    internal var vi = true
    private var quietField = false
    private var direct = true
    private var shown = ""
    private val cursor = CursorTrack()
    private var fieldType = 0
    private var rawField = false

    internal open fun now() = SystemClock.uptimeMillis()

    internal fun track(delta: Int, span: Int = 0) = cursor.moved(delta, span, now())

    private fun finishSpan() {
        if (direct) return
        currentInputConnection?.finishComposingText()
        track(0)
    }

    private fun lost() = cursor.lost(now())

    private fun wordStart() = if (cursor.sure()) cursor.pos() - shown.length else -1

    private fun keepWord(selStart: Int, selEnd: Int, from: Int, busy: Boolean): Boolean {
        val before = textBefore(1)
        if (if (before.isEmpty()) from >= 0 else !before.endsWith(shown, true)) return false
        val t = currentInputConnection?.getExtractedText(ExtractedTextRequest(), 0)
        val a = if (t?.text == null) selStart else t.startOffset + t.selectionStart
        val b = if (t?.text == null) selEnd else t.startOffset + t.selectionEnd
        val end = minOf(a, b)
        if (end < shown.length || (!direct && a != b)) return false
        val moved = from >= 0 && end - shown.length != from
        if (moved && (!busy || (before.length > shown.length && before[0].isLetter()))) return false
        if (!direct && currentInputConnection?.setComposingRegion(end - shown.length, end) != true) return false
        cursor.start(a, b)
        if (!direct) track(0, shown.length)
        return true
    }

    private fun textBefore(more: Int = 0) = currentInputConnection?.getTextBeforeCursor(shown.length + more, 0)?.toString() ?: ""

    private var readCost = 0L

    private fun inSync(): Boolean {
        if (!direct || !cursor.waiting()) return true
        val t0 = now()
        if (readCost > 40 && !cursor.overdue(t0)) return true
        val t = textBefore()
        readCost = (readCost + now() - t0) / 2
        return t.isEmpty() || t.equals(shown, true)
    }

    private fun dropWord() {
        raw.setLength(0)
        composing = ""
        shown = ""
        bar?.showSuggestions(emptyList())
    }
    private var comma = ","
    private var lastSpaceTime = 0L
    private val clipPrefs get() = getSharedPreferences("ginboard", Context.MODE_PRIVATE)
    internal val lastClip: String
        get() = ClipStore.newest(this)?.takeIf { it.time >= lastClipTime - 5000 }?.text ?: ""
    internal var lastClipTime: Long
        get() = clipPrefs.getLong("lastClipTime", 0L)
        set(v) { clipPrefs.edit().putLong("lastClipTime", v).apply() }
    private var vibrator: Vibrator? = null
    internal val clipHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { readClip() }

    override fun onCreate() {
        super.onCreate()
        Dict.load(this)
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        getSystemService(ClipboardManager::class.java)?.addPrimaryClipChangedListener(clipListener)
        ClipStore.warm(this)
    }

    override fun onDestroy() {
        getSystemService(ClipboardManager::class.java)?.removePrimaryClipChangedListener(clipListener)
        clipHandler.removeCallbacksAndMessages(null)
        stopVoice(false)
        saveDict()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        th = Theme.of(this)
        builtVer = P.ver(this)
        vi = P.vi(this) && !rawField
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        val bgOn = KbBg.on(this)
        if (!bgOn) KbBg.release()
        if (bgOn) root.background = BgDrawable(this, th.bg) else root.setBackgroundColor(th.bg)
        val sb = Smartbar(this, th, { onBarAction(it) }, { onPick(it) })
        bar = sb
        if (bgOn) {
            sb.barBg = 0
            sb.setBackgroundColor(0)
        }
        root.addView(sb, lp(MATCH, dp(P.barH(this))))
        sb.toolsOff = !P.toolbar(this)
        if (!barOn()) sb.visibility = View.GONE
        val rb = buildResizeBar()
        resizeBar = rb
        rb.visibility = View.GONE
        root.addView(rb, lp(MATCH, dp(P.barH(this))))
        emojiQuery = null
        val esb = EmojiSearchBar(this, th, { e ->
            currentInputConnection?.commitText(e, 1)
            track(e.length)
            addRecentEmoji(this, e)
            searchBar?.update(emojiQuery?.toString() ?: "")
        }, { endEmojiSearch(true) })
        esb.visibility = View.GONE
        searchBar = esb
        root.addView(esb, lp(MATCH, dp(P.barH(this))))

        val k = KeyboardView(this, this)
        k.theme = th
        k.bgImage = bgOn
        k.keyHdp = P.keyH(this)
        k.preview = P.preview(this)
        k.spaceMode = P.spaceSwipe(this)
        k.spaceLongLang = P.spaceLong(this)
        k.delSwipe = P.b(this, "delSwipe", false)
        k.rowCount = if (P.numRow(this)) 5 else 4
        kb = k
        val f = FrameLayout(this)
        content = f
        val side = P.oneHand(this)
        if (side == "off") {
            f.addView(k, FrameLayout.LayoutParams(MATCH, WRAP))
            kbBox = k
        } else {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.gravity = Gravity.CENTER
            val swap = centerText("⇆", 22f, th.text)
            swap.background = roundBg(th.key, dpf(20))
            swap.setOnClickListener { setOneHand(if (side == "left") "right" else "left") }
            val full = centerText("⤢", 22f, th.text)
            full.background = roundBg(th.key, dpf(20))
            full.setOnClickListener { setOneHand("off") }
            col.addView(swap, lp(dp(44), dp(44)))
            col.addView(full, lp(dp(44), dp(44)).apply { topMargin = dp(16) })
            if (side == "left") {
                row.addView(k, lp(0, WRAP, 0.82f))
                row.addView(col, lp(0, MATCH, 0.18f))
            } else {
                row.addView(col, lp(0, MATCH, 0.18f))
                row.addView(k, lp(0, WRAP, 0.82f))
            }
            f.addView(row, FrameLayout.LayoutParams(MATCH, WRAP))
            kbBox = row
        }
        root.addView(f, lp(MATCH, WRAP))
        emoji = null
        clip = null
        tools = null
        edit = null
        panel = "kb"
        setPage(page)
        refreshLabels()
        return root
    }

    @Suppress("DEPRECATION")
    private fun colorNavBar() {
        val w = window?.window ?: return
        if (!::th.isInitialized) return
        w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        w.navigationBarColor = th.bg
        if (android.os.Build.VERSION.SDK_INT >= 28) w.navigationBarDividerColor = th.bg
        val d = w.decorView
        val f = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        d.systemUiVisibility = if (th.dark) d.systemUiVisibility and f.inv() else d.systemUiVisibility or f
    }

    override fun onWindowShown() {
        super.onWindowShown()
        colorNavBar()
    }

    private fun rebuild() {
        commitComposing()
        setInputView(onCreateInputView())
        colorNavBar()
        updateAutoCap()
    }

    private fun setOneHand(v: String) {
        P.put(this, "oneHand", v)
        rebuild()
    }

    private fun buildResizeBar(): View {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setBackgroundColor(th.bar)
        val reset = centerText(tr("Đặt lại", "Reset"), 13f, th.text)
        reset.background = roundBg(th.key, dpf(16))
        val done = centerText(tr("Hoàn tất", "Done"), 13f, if (Contrast.ratio(0xFFFFFFFF.toInt(), th.accent) >= 4.5) 0xFFFFFFFF.toInt() else 0xFF000000.toInt())
        done.background = roundBg(th.accent, dpf(16))
        val sk = SeekBar(this)
        sk.max = 80
        sk.progress = P.heightPct(this) - 70
        sk.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                val k = kb ?: return
                k.keyHdp = P.keyH(this@GinIME, p + 70)
                k.requestLayout()
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        reset.setOnClickListener { sk.progress = 30 }
        done.setOnClickListener {
            P.put(this, "heightPct", sk.progress + 70)
            rebuild()
        }
        bar.addView(reset, lp(dp(76), dp(32)).apply { setMargins(dp(8), 0, dp(4), 0) })
        bar.addView(sk, lp(0, WRAP, 1f))
        bar.addView(done, lp(dp(84), dp(32)).apply { setMargins(dp(4), 0, dp(8), 0) })
        return bar
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val same = restarting && info.inputType == fieldType
        fieldType = info.inputType
        direct = !P.underline(this)
        if (!same) {
            readCost = 0L
            endEmojiSearch(false)
            lastWord = null
            lastFix = null
            if (learned == 0) udict = null
        }
        val from = wordStart()
        val busy = cursor.waiting()
        cursor.start(info.initialSelStart, info.initialSelEnd)
        if (same) cursor.doubt()
        val keep = same && raw.isNotEmpty() && keepWord(info.initialSelStart, info.initialSelEnd, from, busy)
        if (!keep && (!same || raw.isNotEmpty())) dropWord()
        if (!::th.isInitialized || P.ver(this) != builtVer || Theme.of(this).dark != th.dark) {
            setInputView(onCreateInputView())
        }
        colorNavBar()
        readClip()
        if (same) {
            if (!keep) {
                if (page != Layouts.LETTERS && !numericField() && fieldEmpty()) setPage(Layouts.LETTERS)
                updateAutoCap()
            }
            refreshLabels()
            updateClipChip()
            return
        }
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val isText = cls == InputType.TYPE_CLASS_TEXT
        val numeric = numericField()
        rawField = info.inputType == InputType.TYPE_NULL || (isText && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            ))
        quietField = numeric || rawField
        vi = P.vi(this) && !rawField
        comma = when (variation) {
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> if (isText) "@" else ","
            InputType.TYPE_TEXT_VARIATION_URI -> if (isText) "/" else ","
            else -> ","
        }
        showKeyboard()
        if (resizeBar?.visibility == View.VISIBLE) kb?.let {
            it.keyHdp = P.keyH(this)
            it.requestLayout()
        }
        resizeBar?.visibility = View.GONE
        if (barOn()) bar?.visibility = View.VISIBLE
        setPage(if (numeric) Layouts.NUMPAD else Layouts.LETTERS)
        shift = 0
        kb?.shift = 0
        updateAutoCap()
        refreshLabels()
        updateClipChip()
    }

    private fun numericField(): Boolean {
        val cls = fieldType and InputType.TYPE_MASK_CLASS
        return cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        endEmojiSearch(false)
        stopVoice(false)
        commitComposing()
        saveDict()
        kb?.cancelAll()
        edit?.cancelAll()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        val span = if (candidatesStart < 0) 0 else candidatesEnd - candidatesStart
        val from = wordStart()
        val busy = cursor.waiting()
        val mine = cursor.own(newSelStart, newSelEnd, if (direct) 0 else span, now())
        if (raw.isNotEmpty() && !mine && !keepWord(newSelStart, newSelEnd, from, busy)) {
            finishSpan()
            dropWord()
        }
        if (!mine) lastFix = null
        if (!mine && raw.isEmpty() && lastWord != null) {
            lastWord = null
            bar?.showSuggestions(emptyList())
        }
        if (raw.isEmpty()) updateAutoCap()
        updateClipChip()
    }

    private fun setPage(p: Int) {
        page = p
        kb?.rows = Layouts.build(p, P.numRow(this), comma, P.style(this) == "samsung" || P.emojiKey(this), P.style(this), P.hints(this))
        kb?.shift = if (p == Layouts.LETTERS) shift else 0
    }

    private fun refreshLabels() {
        val k = kb ?: return
        k.spaceLabel = if (th.samsung) (if (vi) "Tiếng Việt" else "English")
        else (if (vi) "Tiếng Việt (Việt Nam)" else "English (US)")
        val info = currentInputEditorInfo
        val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val noEnter = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        k.enterLabel = if (noEnter || !th.samsung) null else when (action) {
            EditorInfo.IME_ACTION_DONE -> tr("H.tất", "Done")
            EditorInfo.IME_ACTION_NEXT -> tr("Tiếp", "Next")
            EditorInfo.IME_ACTION_GO -> tr("Đi", "Go")
            else -> null
        }
        k.enterIcon = if (noEnter) Icon.ENTER else when (action) {
            EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> Icon.NEXT
            EditorInfo.IME_ACTION_SEARCH -> Icon.SEARCH
            EditorInfo.IME_ACTION_SEND -> Icon.SEND
            EditorInfo.IME_ACTION_DONE -> Icon.DONE
            else -> Icon.ENTER
        }
    }

    private fun showKeyboard() = showPanel("kb")

    private fun panelHeight() = kb?.totalHeight() ?: dp(260)

    private fun showEmoji() = showPanel("emoji")

    private fun showClip() = showPanel("clip")

    internal fun showPanel(name: String) {
        val f = content ?: return
        if (emojiQuery != null && name != "kb") closeSearchViews()
        if (name != "kb") commitComposing()
        val h = panelHeight()
        when (name) {
            "emoji" -> if (emoji == null) {
                val v = EmojiPanel(this, th, { s -> currentInputConnection?.commitText(s, 1); track(s.length) }, { sendDel() }, { showPanel("kb") },
                    if (P.b(this, "emojiSearch", false)) ({ startEmojiSearch() }) else null)
                emoji = v
                f.addView(v, FrameLayout.LayoutParams(MATCH, h))
            } else emoji?.onShown()
            "clip" -> {
                if (clip == null) {
                    val v = ClipPanel(this, th, { s ->
                        if (ClipStore.isImg(s)) pasteImage(s) else {
                            currentInputConnection?.commitText(s, 1)
                            track(s.length)
                        }
                        showPanel("kb")
                    }, { showPanel("kb") })
                    clip = v
                    f.addView(v, FrameLayout.LayoutParams(MATCH, h))
                }
                clip?.refresh()
            }
            "tools" -> {
                tools?.let { f.removeView(it) }
                val v = ToolsPanel(this, th, vi) { onBarAction(it) }
                tools = v
                f.addView(v, FrameLayout.LayoutParams(MATCH, h))
            }
            "edit" -> if (edit == null) {
                val v = EditPanel(this, th) { doEdit(it) }
                edit = v
                f.addView(v, FrameLayout.LayoutParams(MATCH, h))
            }
        }
        panel = name
        bar?.editMode = name == "tools"
        updateClipChip()
        kbBox?.visibility = if (name == "kb") View.VISIBLE else View.INVISIBLE
        emoji?.visibility = if (name == "emoji") View.VISIBLE else View.GONE
        clip?.visibility = if (name == "clip") View.VISIBLE else View.GONE
        tools?.visibility = if (name == "tools") View.VISIBLE else View.GONE
        edit?.visibility = if (name == "edit") View.VISIBLE else View.GONE
    }

    internal fun barOn() = P.toolbar(this)

    private var emojiQuery: StringBuilder? = null
    private var searchBar: EmojiSearchBar? = null

    private fun startEmojiSearch() {
        val sbv = searchBar ?: return
        commitComposing()
        emojiQuery = StringBuilder()
        showPanel("kb")
        if (page != Layouts.LETTERS) setPage(Layouts.LETTERS)
        bar?.visibility = View.GONE
        resizeBar?.visibility = View.GONE
        sbv.visibility = View.VISIBLE
        sbv.update("")
    }

    private fun closeSearchViews() {
        emojiQuery = null
        searchBar?.visibility = View.GONE
        bar?.visibility = if (barOn()) View.VISIBLE else View.GONE
    }

    private fun endEmojiSearch(toEmoji: Boolean) {
        if (emojiQuery == null) return
        closeSearchViews()
        if (toEmoji) showPanel("emoji")
    }

    private fun searchType(s: String?) {
        val q = emojiQuery ?: return
        if (s == null) {
            if (q.isNotEmpty()) q.setLength(q.offsetByCodePoints(q.length, -1))
        } else q.append(s)
        searchBar?.update(q.toString())
    }

    private fun togglePanel(name: String) = showPanel(if (panel == name) "kb" else name)

    private fun onBarAction(a: String) {
        when (a) {
            "clip" -> togglePanel("clip")
            "emoji" -> togglePanel("emoji")
            "edit" -> togglePanel("edit")
            "more" -> togglePanel("tools")
            "abc" -> showPanel("kb")
            "lang" -> {
                toggleLang()
                showPanel("kb")
            }
            "onehand" -> setOneHand(if (P.oneHand(this) == "off") "right" else "off")
            "resize" -> {
                showPanel("kb")
                bar?.visibility = View.GONE
                resizeBar?.visibility = View.VISIBLE
            }
            "theme" -> {
                P.put(this, "colorMode", if (th.dark) "light" else "dark")
                rebuild()
            }
            "style" -> {
                P.put(this, "style", if (th.samsung) "floris" else "samsung")
                rebuild()
                toast(if (th.samsung) tr("Phong cách 1", "Style 1") else tr("Phong cách 2", "Style 2"))
            }
            "settings" -> {
                commitComposing()
                val i = Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
            }
            "hide" -> requestHideSelf(0)
            "undo" -> {
                commitComposing()
                lost()
                sendCtrl(KeyEvent.KEYCODE_Z, false)
            }
            "redo" -> {
                commitComposing()
                lost()
                sendCtrl(KeyEvent.KEYCODE_Z, true)
            }
            "picker" -> getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
            "mic" -> startVoice()
            "micstop" -> stopVoice(true)
            "tbchanged" -> {
                rebuild()
                showPanel("tools")
            }
            "customize" -> {
                commitComposing()
                val i = Intent(this, ToolbarActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
            }
            "clipdismiss" -> {
                lastClipTime = 0L
                updateClipChip()
            }
        }
    }

    internal var recognizer: android.speech.SpeechRecognizer? = null

    private fun sendCtrl(code: Int, shiftOn: Boolean) {
        val ic = currentInputConnection ?: return
        var meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        if (shiftOn) meta = meta or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        val t = SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, meta))
    }

    private fun sendKey(code: Int, shiftOn: Boolean = false) {
        val ic = currentInputConnection ?: return
        val meta = if (shiftOn) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
        val t = SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, meta))
    }

    private fun doEdit(a: String) {
        val ic = currentInputConnection ?: return
        commitComposing()
        lost()
        val sel = a.startsWith("sel_")
        when (a.removePrefix("sel_")) {
            "left" -> sendKey(KeyEvent.KEYCODE_DPAD_LEFT, sel)
            "right" -> sendKey(KeyEvent.KEYCODE_DPAD_RIGHT, sel)
            "up" -> sendKey(KeyEvent.KEYCODE_DPAD_UP, sel)
            "down" -> sendKey(KeyEvent.KEYCODE_DPAD_DOWN, sel)
            "home" -> sendKey(KeyEvent.KEYCODE_MOVE_HOME, sel)
            "end" -> sendKey(KeyEvent.KEYCODE_MOVE_END, sel)
            "selectall" -> ic.performContextMenuAction(android.R.id.selectAll)
            "copy" -> ic.performContextMenuAction(android.R.id.copy)
            "cut" -> ic.performContextMenuAction(android.R.id.cut)
            "paste" -> ic.performContextMenuAction(android.R.id.paste)
            "delete" -> sendDel()
            "abc" -> showPanel("kb")
        }
    }

    private fun onPick(w: String) {
        lastFix = null
        val ic = currentInputConnection ?: return
        val es = emojiSugg
        if (es != null && w == es) {
            emojiSugg = null
            commitComposing()
            ic.commitText(" $es ", 1)
            track(es.length + 2)
            addRecentEmoji(this, es)
            updateAutoCap()
            return
        }
        if (w.startsWith("\u0000clip:")) {
            commitComposing()
            val cv = w.removePrefix("\u0000clip:")
            if (ClipStore.isImg(cv)) pasteImage(cv) else {
                ic.commitText(cv, 1)
                track(cv.length)
            }
            lastClipTime = 0L
            updateClipChip()
            return
        }
        putWord(w)
        ic.commitText(" ", 1)
        track(1)
        learnWord(w)
        showNext()
        updateAutoCap()
    }

    private var udict: UserDict? = null
    private var lastWord: String? = null
    private var learned = 0

    private fun learnOn() = P.b(this, "learnWords", false) || P.b(this, "nextWord", false)

    private var dictGen = -1

    private fun canLearn(): Boolean {
        if (!learnOn() || quietField) return false
        val opt = currentInputEditorInfo?.imeOptions ?: 0
        return (opt and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
    }

    private fun dict(): UserDict {
        val g = LearnStore.gen(this)
        if (g != dictGen) {
            udict = null
            learned = 0
        }
        return udict ?: UserDict.parse(LearnStore.load(this)).also {
            udict = it
            dictGen = g
        }
    }

    private fun learnWord(w: String) {
        if (!canLearn()) {
            lastWord = null
            return
        }
        dict().learn(lastWord, w)
        lastWord = w
        if (++learned % 15 == 0) saveDict()
    }

    private fun saveDict() {
        val d = udict ?: return
        if (learned == 0) return
        learned = 0
        if (LearnStore.gen(this) != dictGen) {
            udict = null
            return
        }
        LearnStore.save(this, d.serialize())
    }

    private fun showNext() {
        val w = lastWord ?: return
        if (!P.b(this, "nextWord", false) || quietField || emojiQuery != null) return
        val n = dict().next(w, 3)
        if (n.isNotEmpty()) bar?.showSuggestions(n)
    }

    private fun toggleLang() {
        commitComposing()
        vi = !vi
        if (!rawField) P.putRaw(this, "vi", vi)
        refreshLabels()
    }

    private fun convert() =
        if (vi) VietEngine.processPlus(raw.toString(), P.typeMode(this), P.modern(this), P.strict(this), P.b(this, "telexPlus", false)) else raw.toString()

    private fun updateComposing() {
        composing = convert()
        if (!composing.startsWith(shown) && !inSync()) {
            val last = raw.last()
            dropWord()
            raw.append(last)
            composing = convert()
        }
        showWord(composing)
        val dictS = if (P.suggest(this) && !quietField) Dict.suggest(composing, vi) else emptyList()
        val mine = if (P.b(this, "learnWords", false) && !quietField) dict().prefix(composing, 2) else emptyList()
        val base = (mine + dictS).distinctBy { it.lowercase() }.take(3)
        val sc = shortcutFor(false)
        var list = if (sc != null) listOf(sc) + base.filter { it != sc } else base
        emojiSugg = if (vi && !quietField && P.b(this, "emojiSuggest", false)) EmojiSearch.exact(composing, EmojiAll.list) else null
        emojiSugg?.let { e -> if (e in list) emojiSugg = null else list = list.take(2).ifEmpty { listOf(composing) } + e }
        bar?.showSuggestions(list)
    }

    private var emojiSugg: String? = null
    private var lastFix: Pair<String, String>? = null

    private fun autoFixFor(): String? {
        if (!vi || raw.isEmpty() || !P.b(this, "autoFix", false) || quietField) return null
        val t = currentInputEditorInfo?.inputType ?: 0
        val v = t and InputType.TYPE_MASK_VARIATION
        if ((t and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0 || v == InputType.TYPE_TEXT_VARIATION_URI ||
            v == InputType.TYPE_TEXT_VARIATION_PERSON_NAME || v == InputType.TYPE_TEXT_VARIATION_FILTER
        ) return null
        if (P.b(this, "shortcut", false) && shortcutAny() != null) return null
        if (learnOn() && dict().knows(composing)) return null
        return Dict.fixer()?.fix(composing)
    }

    private fun undoFix(f: Pair<String, String>): Boolean {
        val ic = currentInputConnection ?: return false
        val want = f.first + " "
        val before = ic.getTextBeforeCursor(want.length, 0)?.toString() ?: return false
        if (before != want) return false
        ic.deleteSurroundingText(want.length, 0)
        track(-want.length)
        ic.commitText(f.second, 1)
        track(f.second.length)
        if (canLearn()) {
            dict().learn(null, f.second)
            dict().learn(null, f.second)
            learned++
        }
        Dict.fixer()?.addKnown(f.second)
        lastWord = null
        bar?.showSuggestions(emptyList())
        updateAutoCap()
        return true
    }
    private var scSrc: String? = null
    private var scMap: Map<String, String> = emptyMap()

    private fun shortcutFor(onSpace: Boolean): String? {
        if (!P.b(this, "shortcut", false) || quietField || raw.isEmpty()) return null
        val mode = P.s(this, "shortcutMode", "both")
        if (onSpace && mode == "suggest") return null
        if (!onSpace && mode == "space") return null
        return shortcutAny()
    }

    private fun shortcutAny(): String? {
        val src = P.s(this, "shortcuts", "")
        if (src != scSrc) {
            scSrc = src
            scMap = Shortcuts.parse(src)
        }
        return Shortcuts.find(scMap, composing, raw.toString())
    }

    private fun replaceWord(w: String) {
        putWord(w)
        lastWord = null
    }

    private fun putWord(w: String) {
        if (!inSync()) dropWord()
        showWord(w)
        finishSpan()
        dropWord()
    }

    private fun showWord(t: String) {
        val ic = currentInputConnection ?: return
        if (direct) {
            var p = 0
            while (p < shown.length && p < t.length && shown[p] == t[p]) p++
            ic.beginBatchEdit()
            if (shown.length > p) ic.deleteSurroundingText(shown.length - p, 0)
            if (t.length > p) ic.commitText(t.substring(p), 1)
            ic.endBatchEdit()
        } else ic.setComposingText(t, 1)
        track(t.length - shown.length, if (direct) 0 else t.length)
        shown = t
    }

    internal fun commitComposing() {
        if (raw.isEmpty()) return
        learnWord(composing)
        finishSpan()
        dropWord()
    }

    internal fun updateAutoCap() {
        if (page != Layouts.LETTERS || shift == 2) return
        if (!P.autoCap(this) || quietField) {
            if (shift == 1) {
                shift = 0
                kb?.shift = 0
            }
            return
        }
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo ?: return
        val caps = ic.getCursorCapsMode(info.inputType)
        val ns = if (caps != 0) 1 else 0
        if (ns != shift) {
            shift = ns
            kb?.shift = ns
        }
    }

    override fun onChar(k: Key, text: String) {
        lastFix = null
        if (emojiQuery != null) {
            searchType(text)
            if (page == Layouts.LETTERS && shift == 1) {
                shift = 0
                kb?.shift = 0
            }
            return
        }
        val ic = currentInputConnection ?: return
        val isLetter = text.length == 1 && text[0].isLetter()
        val vniDigit = vi && P.typeMode(this) == VietEngine.VNI && raw.isNotEmpty() && text.length == 1 && text[0].isDigit()
        if ((isLetter || vniDigit) && (vi || !rawField)) {
            raw.append(text)
            updateComposing()
        } else {
            commitComposing()
            lastWord = null
            ic.commitText(text, 1)
            track(text.length)
        }
        if (page == Layouts.LETTERS && shift == 1) {
            shift = 0
            kb?.shift = 0
        }
        if (!isLetter) updateAutoCap()
    }

    override fun onSpecial(k: Key) {
        if (emojiQuery != null) when (k.code) {
            Key.DEL -> return searchType(null)
            Key.SPACE -> return searchType(" ")
            Key.ENTER -> return endEmojiSearch(true)
        }
        val ic = currentInputConnection
        val undo = lastFix
        lastFix = null
        if (k.code == Key.DEL && undo != null && raw.isEmpty() && P.b(this, "autoFixUndo", true) && undoFix(undo)) return
        if (k.code != Key.SPACE && k.code != Key.SHIFT && raw.isEmpty()) bar?.showSuggestions(emptyList())
        if (k.code == Key.DEL && raw.isEmpty()) lastWord = null
        when (k.code) {
            Key.SHIFT -> {
                val now = now()
                shift = when {
                    shift == 2 -> 0
                    now - lastShiftTap < 320 -> 2
                    shift == 1 -> 0
                    else -> 1
                }
                lastShiftTap = now
                kb?.shift = shift
            }
            Key.DEL -> sendDel()
            Key.SPACE -> {
                val sc = shortcutFor(true)
                var fixed: Pair<String, String>? = null
                if (sc != null) replaceWord(sc) else autoFixFor()?.let {
                    fixed = it to composing
                    val prev = lastWord
                    replaceWord(it)
                    lastWord = prev
                    learnWord(it)
                }
                commitComposing()
                val now = now()
                val before = ic?.getTextBeforeCursor(2, 0)?.toString() ?: ""
                if (P.dblSpace(this) && !quietField && now - lastSpaceTime < 700 && before.length == 2 &&
                    before[1] == ' ' && before[0].isLetterOrDigit()
                ) {
                    ic?.deleteSurroundingText(1, 0)
                    ic?.commitText(". ", 1)
                    track(1)
                    lastSpaceTime = 0L
                    lastWord = null
                    bar?.showSuggestions(emptyList())
                } else {
                    ic?.commitText(" ", 1)
                    track(1)
                    lastSpaceTime = now
                    lastFix = fixed
                    showNext()
                }
                updateAutoCap()
            }
            Key.ENTER -> {
                commitComposing()
                lastWord = null
                val info = currentInputEditorInfo
                val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
                val noEnter = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
                if (!noEnter && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    lost()
                    ic?.performEditorAction(action)
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                    track(1)
                }
                updateAutoCap()
            }
            Key.SYM -> {
                commitComposing()
                setPage(Layouts.SYM1)
            }
            Key.SYM2 -> setPage(Layouts.SYM2)
            Key.ABC -> {
                setPage(Layouts.LETTERS)
                updateAutoCap()
            }
            Key.LANG -> toggleLang()
            Key.EMOJI -> showEmoji()
            Key.NUM -> {
                commitComposing()
                setPage(Layouts.NUMPAD)
            }
        }
    }

    private fun sendDel() {
        if (currentInputConnection == null) return
        if (cursor.ranged()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            cursor.collapse()
            updateAutoCap()
            return
        }
        if (raw.isNotEmpty() && !inSync()) dropWord()
        if (raw.isNotEmpty()) {
            val mode = if (vi) P.typeMode(this) else VietEngine.OFF
            val d = VietEngine.deleteStep(raw.toString(), composing, mode, P.modern(this), P.strict(this), P.b(this, "telexPlus", false))
            when (d.kind) {
                VietEngine.DEL_REPROCESS -> {
                    raw.setLength(0)
                    raw.append(d.raw)
                    updateComposing()
                }
                VietEngine.DEL_CLEAR -> {
                    putWord("")
                    updateAutoCap()
                }
                else -> putWord(d.text)
            }
            return
        }
        val before = currentInputConnection?.getTextBeforeCursor(1, 0)
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        if (before == null) track(-1)
        else if (before.all { it.code < 0x300 || it.code in 0x1E00..0x1EFF }) track(-before.length) else lost()
        updateAutoCap()
    }

    override fun onDeleteWord() {
        lastFix = null
        if (emojiQuery != null) return
        commitComposing()
        val ic = currentInputConnection ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) {
            lost()
            ic.commitText("", 1)
            updateAutoCap()
            return
        }
        val before = ic.getTextBeforeCursor(64, 0)?.toString() ?: return
        var i = before.length
        while (i > 0 && before[i - 1].isWhitespace()) i--
        while (i > 0 && !before[i - 1].isWhitespace()) i--
        if (i == 0 && before.isNotEmpty() && Character.isLowSurrogate(before[0])) i = 1
        val n = before.length - i
        if (n > 0) {
            ic.deleteSurroundingText(n, 0)
            track(-n)
        }
        updateAutoCap()
    }

    override fun onDeleteRepeat() = if (emojiQuery != null) searchType(null) else sendDel()

    private var lastSwipe = 0L

    override fun onCursor(steps: Int) {
        lastFix = null
        if (emojiQuery != null) return
        commitComposing()
        lastWord = null
        bar?.showSuggestions(emptyList())
        val ic = currentInputConnection ?: return
        val at = cursor.pos()
        val n = kotlin.math.abs(steps)
        val swiping = now() - lastSwipe < 500
        lastSwipe = now()
        val near = if (!swiping || !cursor.sure()) null else if (steps > 0) ic.getTextAfterCursor(n + 1, 0) else ic.getTextBeforeCursor(n + 1, 0)
        if (near != null) {
            var d = minOf(n, near.length)
            if (d in 1 until near.length && Character.isLowSurrogate(near[if (steps > 0) d else near.length - d])) d++
            if (d == 0) return
            val to = if (steps > 0) at + d else at - d
            ic.setSelection(to, to)
            track(to - at)
            return
        }
        val et = ic.getExtractedText(ExtractedTextRequest(), 0)
        if (et?.text != null && et.selectionStart >= 0) {
            val len = et.text.length
            val cur = if (steps > 0) maxOf(et.selectionStart, et.selectionEnd) else minOf(et.selectionStart, et.selectionEnd)
            var p = (cur + steps).coerceIn(0, len)
            if (p in 1 until len && Character.isLowSurrogate(et.text[p])) p += if (steps > 0) 1 else -1
            val abs = et.startOffset + p
            ic.setSelection(abs, abs)
            cursor.start(abs, abs)
            return
        }
        lost()
        val code = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(n) { sendDownUpKeyEvents(code) }
    }

    override fun onSpaceSwipe() {
        if (emojiQuery != null) return
        commitComposing()
        toggleLang()
        toast(if (vi) "Tiếng Việt" else "English")
    }

    override fun onSpaceLong() {
        if (emojiQuery != null) return
        toggleLang()
        toast(if (vi) "Tiếng Việt" else "English")
    }

    override fun feedback(k: Key) {
        when (P.vibrate(this)) {
            "light" -> vib(VibrationEffect.EFFECT_TICK, 20)
            "medium" -> vib(VibrationEffect.EFFECT_CLICK, 35)
            "strong" -> vib(VibrationEffect.EFFECT_HEAVY_CLICK, 55)
        }
        if (P.sound(this)) {
            val am = getSystemService(AudioManager::class.java)
            val fx = when (k.code) {
                Key.DEL -> AudioManager.FX_KEYPRESS_DELETE
                Key.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                Key.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            am?.playSoundEffect(fx, -1f)
        }
    }

    private fun vib(effect: Int, fallbackMs: Long) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            v.vibrate(
                if (Build.VERSION.SDK_INT >= 29) VibrationEffect.createPredefined(effect)
                else VibrationEffect.createOneShot(fallbackMs, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } catch (e: RuntimeException) {
            warn("vibrate", e)
            vibrator = null
        }
    }

    internal val clipExpire = Runnable { updateClipChip() }

}
