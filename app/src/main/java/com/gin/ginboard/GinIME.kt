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
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar

class GinIME : InputMethodService(), KbListener {
    private lateinit var th: Theme
    private var kb: KeyboardView? = null
    private var bar: Smartbar? = null
    private var content: FrameLayout? = null
    private var emoji: EmojiPanel? = null
    private var clip: ClipPanel? = null
    private var tools: ToolsPanel? = null
    private var edit: EditPanel? = null
    private var kbBox: View? = null
    private var resizeBar: View? = null
    private var panel = "kb"
    private var builtVer = -1

    private val raw = StringBuilder()
    private var composing = ""
    private var page = Layouts.LETTERS
    private var shift = 0
    private var lastShiftTap = 0L
    private var vi = true
    private var noCompose = false
    private var direct = true
    private var shown = ""
    private var curPos = -1
    private val expect = ArrayDeque<Int>()

    private fun looksLikePassword(info: EditorInfo): Boolean {
        val h = ((info.hintText?.toString() ?: "") + " " + (info.label?.toString() ?: "")).lowercase()
        return listOf("pass", "mật khẩu", "mat khau", "mã pin", "pin", "otp", "mã xác", "code").any { h.contains(it) }
    }

    private fun track(delta: Int) {
        if (curPos < 0) return
        curPos = maxOf(0, curPos + delta)
        expect.addLast(curPos)
        while (expect.size > 60) expect.removeFirst()
    }
    private var comma = ","
    private var lastSpaceTime = 0L
    private val clipPrefs get() = getSharedPreferences("ginboard", Context.MODE_PRIVATE)
    private var lastClip: String
        get() = clipPrefs.getString("lastClip", "") ?: ""
        set(v) { clipPrefs.edit().putString("lastClip", v).apply() }
    private var lastClipTime: Long
        get() = clipPrefs.getLong("lastClipTime", 0L)
        set(v) { clipPrefs.edit().putLong("lastClipTime", v).apply() }
    private var vibrator: Vibrator? = null
    private val clipHandler = android.os.Handler(android.os.Looper.getMainLooper())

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
        try {
            getSystemService(ClipboardManager::class.java)?.addPrimaryClipChangedListener(clipListener)
        } catch (e: Exception) {
        }
    }

    override fun onDestroy() {
        try {
            getSystemService(ClipboardManager::class.java)?.removePrimaryClipChangedListener(clipListener)
        } catch (e: Exception) {
        }
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        th = Theme.of(this)
        builtVer = P.ver(this)
        vi = P.vi(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(th.bg)
        val sb = Smartbar(this, th, { onBarAction(it) }, { onPick(it) })
        bar = sb
        root.addView(sb, lp(MATCH, dp(P.barH(this))))
        if (!P.toolbar(this)) sb.visibility = View.GONE
        val rb = buildResizeBar()
        resizeBar = rb
        rb.visibility = View.GONE
        root.addView(rb, lp(MATCH, dp(P.barH(this))))

        val k = KeyboardView(this, this)
        k.theme = th
        k.keyHdp = P.keyH(this)
        k.preview = P.preview(this)
        k.spaceMode = P.spaceSwipe(this)
        k.spaceLongLang = P.spaceLong(this)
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
        try {
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            w.navigationBarColor = th.bg
            if (android.os.Build.VERSION.SDK_INT >= 28) w.navigationBarDividerColor = th.bg
            val d = w.decorView
            val f = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            d.systemUiVisibility = if (th.dark) d.systemUiVisibility and f.inv() else d.systemUiVisibility or f
        } catch (e: Exception) {
        }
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
        val done = centerText(tr("Hoàn tất", "Done"), 13f, 0xFFFFFFFF.toInt())
        done.background = roundBg(th.accent, dpf(16))
        val sk = SeekBar(this)
        sk.max = 80
        sk.progress = P.heightPct(this) - 70
        sk.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                val k = kb ?: return
                k.keyHdp = 52 * (p + 70) / 100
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
        if (P.ver(this) != builtVer || Theme.of(this).dark != th.dark) {
            setInputView(onCreateInputView())
        }
        colorNavBar()
        raw.setLength(0)
        composing = ""
        shown = ""
        direct = !P.underline(this)
        curPos = if (info.initialSelStart >= 0 && info.initialSelStart == info.initialSelEnd) info.initialSelStart else -1
        expect.clear()
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        noCompose = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME ||
            (cls == InputType.TYPE_CLASS_TEXT && (
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                    (variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD && looksLikePassword(info))
                ))
        val numeric = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME
        comma = when (variation) {
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> if (cls == InputType.TYPE_CLASS_TEXT) "@" else ","
            InputType.TYPE_TEXT_VARIATION_URI -> if (cls == InputType.TYPE_CLASS_TEXT) "/" else ","
            else -> ","
        }
        showKeyboard()
        resizeBar?.visibility = View.GONE
        if (P.toolbar(this)) bar?.visibility = View.VISIBLE
        setPage(if (numeric) Layouts.NUMPAD else Layouts.LETTERS)
        shift = 0
        updateAutoCap()
        refreshLabels()
        bar?.showSuggestions(emptyList())
        readClip()
        updateClipChip()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopVoice(false)
        commitComposing()
        kb?.cancelAll()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (direct) {
            val idx = expect.indexOf(newSelStart)
            if (idx >= 0) {
                repeat(idx + 1) { expect.removeFirst() }
            } else if (curPos < 0 || newSelStart != curPos) {
                val wasUnknown = curPos < 0
                curPos = newSelStart
                expect.clear()
                if (raw.isNotEmpty() && !wasUnknown) {
                    raw.setLength(0)
                    composing = ""
                    shown = ""
                    bar?.showSuggestions(emptyList())
                }
            }
        } else if (raw.isNotEmpty() && (candidatesStart < 0 || newSelStart != candidatesEnd || newSelEnd != candidatesEnd)) {
            raw.setLength(0)
            composing = ""
            currentInputConnection?.finishComposingText()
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
        bar?.setLang(vi)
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

    private fun showPanel(name: String) {
        val f = content ?: return
        if (name != "kb") commitComposing()
        val h = panelHeight()
        when (name) {
            "emoji" -> if (emoji == null) {
                val v = EmojiPanel(this, th, { s -> currentInputConnection?.commitText(s, 1); track(s.length) }, { sendDel() }, { showPanel("kb") })
                emoji = v
                f.addView(v, FrameLayout.LayoutParams(MATCH, h))
            }
            "clip" -> {
                if (clip == null) {
                    val v = ClipPanel(this, th, { s ->
                        if (ClipStore.isImg(s)) pasteImage(s) else currentInputConnection?.commitText(s, 1)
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
                sendCtrl(KeyEvent.KEYCODE_Z, false)
            }
            "redo" -> {
                commitComposing()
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

    private var recognizer: android.speech.SpeechRecognizer? = null

    private fun startVoice() {
        commitComposing()
        showPanel("kb")
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            toast(tr("Cho phép Ginboard dùng micro để nhập bằng giọng nói", "Allow Ginboard to use the microphone"))
            val i = Intent(this, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("askMic", true)
            startActivity(i)
            return
        }
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            toast(tr("Máy chưa có dịch vụ nhận giọng nói (cần ứng dụng Google)", "No speech recognition service (needs the Google app)"))
            return
        }
        stopVoice(false)
        val sr = android.speech.SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = sr
        bar?.showListening(tr("Đang nghe…", "Listening…"))
        sr.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                bar?.showListening(tr("Đang nghe… hãy nói", "Listening… speak now"))
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                bar?.showListening(tr("Đang xử lý…", "Processing…"))
            }
            override fun onError(error: Int) {
                val msg = when (error) {
                    android.speech.SpeechRecognizer.ERROR_NO_MATCH, android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        tr("Không nghe rõ, thử lại nhé", "Didn't catch that, try again")
                    android.speech.SpeechRecognizer.ERROR_NETWORK, android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        tr("Lỗi mạng khi nhận giọng nói", "Network error")
                    android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        tr("Chưa cho phép micro", "Microphone permission missing")
                    else -> tr("Không nhận được giọng nói", "Voice input failed")
                }
                toast(msg)
                stopVoice(false)
            }
            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) {
                    val ic = currentInputConnection
                    val before = ic?.getTextBeforeCursor(1, 0)?.toString() ?: ""
                    val pre = if (before.isNotEmpty() && !before.endsWith(" ") && !before.endsWith("\n")) " " else ""
                    ic?.commitText(pre + t, 1)
                }
                stopVoice(false)
                updateAutoCap()
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val t = partialResults?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) bar?.showListening(t)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (vi) "vi-VN" else "en-US")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(android.speech.RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        try {
            sr.startListening(intent)
        } catch (e: Exception) {
            toast(tr("Không bật được micro", "Could not start microphone"))
            stopVoice(false)
        }
    }

    private fun stopVoice(finish: Boolean) {
        val sr = recognizer ?: run {
            bar?.showListening(null)
            return
        }
        if (finish) {
            try {
                sr.stopListening()
            } catch (e: Exception) {
            }
            bar?.showListening(tr("Đang xử lý…", "Processing…"))
            return
        }
        try {
            sr.cancel()
            sr.destroy()
        } catch (e: Exception) {
        }
        recognizer = null
        bar?.showListening(null)
    }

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
        val ic = currentInputConnection ?: return
        if (w.startsWith("\u0000clip:")) {
            commitComposing()
            val cv = w.removePrefix("\u0000clip:")
            if (ClipStore.isImg(cv)) pasteImage(cv) else ic.commitText(cv, 1)
            lastClipTime = 0L
            updateClipChip()
            return
        }
        if (direct) {
            replaceShown(w)
            shown = ""
        } else {
            ic.setComposingText(w, 1)
            ic.finishComposingText()
        }
        ic.commitText(" ", 1)
        track(1)
        raw.setLength(0)
        composing = ""
        bar?.showSuggestions(emptyList())
        updateAutoCap()
    }

    private fun toggleLang() {
        commitComposing()
        vi = !vi
        getSharedPreferences("ginboard", Context.MODE_PRIVATE).edit().putBoolean("vi", vi).apply()
        refreshLabels()
    }

    private fun updateComposing() {
        val ic = currentInputConnection ?: return
        composing = if (vi) VietEngine.process(raw.toString(), P.typeMode(this), P.modern(this), P.strict(this)) else raw.toString()
        if (direct) replaceShown(composing) else ic.setComposingText(composing, 1)
        if (P.suggest(this) && !noCompose) bar?.showSuggestions(Dict.suggest(composing, vi)) else bar?.showSuggestions(emptyList())
    }

    private fun replaceShown(t: String) {
        val ic = currentInputConnection ?: return
        var p = 0
        while (p < shown.length && p < t.length && shown[p] == t[p]) p++
        ic.beginBatchEdit()
        if (shown.length > p) ic.deleteSurroundingText(shown.length - p, 0)
        if (t.length > p) ic.commitText(t.substring(p), 1)
        ic.endBatchEdit()
        if (shown.length != p || t.length != p) track((t.length - p) - (shown.length - p))
        shown = t
    }

    private fun commitComposing() {
        if (raw.isEmpty()) return
        shown = ""
        if (!direct) currentInputConnection?.finishComposingText()
        raw.setLength(0)
        composing = ""
        bar?.showSuggestions(emptyList())
    }

    private fun updateAutoCap() {
        if (page != Layouts.LETTERS || shift == 2) return
        if (!P.autoCap(this) || noCompose) {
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
        val ic = currentInputConnection ?: return
        val isLetter = text.length == 1 && text[0].isLetter()
        val vniDigit = vi && P.typeMode(this) == VietEngine.VNI && raw.isNotEmpty() && text.length == 1 && text[0].isDigit()
        if (!noCompose && (isLetter || vniDigit)) {
            raw.append(text)
            updateComposing()
        } else {
            commitComposing()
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
        val ic = currentInputConnection
        when (k.code) {
            Key.SHIFT -> {
                val now = SystemClock.uptimeMillis()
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
                commitComposing()
                val now = SystemClock.uptimeMillis()
                val before = ic?.getTextBeforeCursor(2, 0)?.toString() ?: ""
                if (P.dblSpace(this) && now - lastSpaceTime < 700 && before.length == 2 &&
                    before[1] == ' ' && before[0].isLetterOrDigit()
                ) {
                    ic?.deleteSurroundingText(1, 0)
                    ic?.commitText(". ", 1)
                    track(1)
                    lastSpaceTime = 0L
                } else {
                    ic?.commitText(" ", 1)
                    track(1)
                    lastSpaceTime = now
                }
                updateAutoCap()
            }
            Key.ENTER -> {
                commitComposing()
                val info = currentInputEditorInfo
                val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
                val noEnter = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
                if (!noEnter && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic?.performEditorAction(action)
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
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
        val ic = currentInputConnection ?: return
        if (raw.isNotEmpty()) {
            val cur = composing
            if (cur.length <= 1) {
                raw.setLength(0)
                composing = ""
                if (direct) {
                    replaceShown("")
                } else {
                    ic.setComposingText("", 1)
                    ic.finishComposingText()
                }
                bar?.showSuggestions(emptyList())
                updateAutoCap()
            } else {
                val target = cur.substring(0, cur.length - 1)
                val mode = if (vi) P.typeMode(this) else VietEngine.OFF
                val modern = P.modern(this)
                val strict = P.strict(this)
                val pop = raw.substring(0, raw.length - 1)
                when {
                    VietEngine.process(target, mode, modern, strict) == target -> {
                        raw.setLength(0)
                        raw.append(target)
                        updateComposing()
                    }
                    VietEngine.process(pop, mode, modern, strict) == target -> {
                        raw.setLength(0)
                        raw.append(pop)
                        updateComposing()
                    }
                    else -> {
                        if (direct) {
                            replaceShown(target)
                        } else {
                            ic.setComposingText(target, 1)
                            ic.finishComposingText()
                        }
                        raw.setLength(0)
                        composing = ""
                        shown = ""
                        bar?.showSuggestions(emptyList())
                    }
                }
            }
            return
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        track(-1)
        updateAutoCap()
    }

    override fun onDeleteRepeat() = sendDel()

    override fun onCursor(steps: Int) {
        commitComposing()
        val ic = currentInputConnection ?: return
        val et = try {
            ic.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0)
        } catch (e: Exception) {
            null
        }
        if (et?.text != null && et.selectionStart >= 0) {
            val len = et.text.length
            val cur = if (steps > 0) maxOf(et.selectionStart, et.selectionEnd) else minOf(et.selectionStart, et.selectionEnd)
            var p = (cur + steps).coerceIn(0, len)
            if (p in 1 until len && Character.isLowSurrogate(et.text[p])) p += if (steps > 0) 1 else -1
            val abs = et.startOffset + p
            ic.setSelection(abs, abs)
            return
        }
        val code = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(code) }
    }

    override fun onSpaceSwipe() {
        commitComposing()
        toggleLang()
        toast(if (vi) "Tiếng Việt" else "English")
    }

    override fun onSpaceLong() {
        toggleLang()
        toast(if (vi) "Tiếng Việt" else "English")
    }

    override fun feedback(k: Key) {
        when (P.vibrate(this)) {
            "light" -> vib(12, 60)
            "medium" -> vib(20, 140)
            "strong" -> vib(32, 255)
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

    private fun vib(ms: Long, amp: Int) {
        val v = vibrator ?: return
        try {
            if (v.hasAmplitudeControl()) v.vibrate(VibrationEffect.createOneShot(ms, amp))
            else v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) {
        }
    }

    private fun readClip() {
        if (!P.clipOn(this)) return
        try {
            val cm = getSystemService(ClipboardManager::class.java) ?: return
            val clipData = cm.primaryClip ?: return
            val desc = clipData.description
            val secret = Build.VERSION.SDK_INT >= 24 && desc?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
            if (secret && !P.clipSecret(this)) return
            if (clipData.itemCount == 0) return
            val item0 = clipData.getItemAt(0)
            val uri = item0.uri
            if (uri != null && (item0.text.isNullOrEmpty())) {
                val mime = contentResolver.getType(uri) ?: (0 until (desc?.mimeTypeCount ?: 0)).map { desc!!.getMimeType(it) }.firstOrNull { it.startsWith("image/") }
                if (mime != null && mime.startsWith("image/")) {
                    val ikey = "${desc?.timestamp ?: 0L}:img:$uri"
                    val pr = getSharedPreferences("ginboard", Context.MODE_PRIVATE)
                    if (pr.getString("clipSeen", "") == ikey) return
                    pr.edit().putString("clipSeen", ikey).apply()
                    Thread {
                        val k = ClipStore.addImage(this, uri, mime)
                        if (k != null) clipHandler.post {
                            lastClip = k
                            lastClipTime = System.currentTimeMillis()
                            clip?.refresh()
                            updateClipChip()
                        }
                    }.start()
                    return
                }
            }
            val t = item0.coerceToText(this)?.toString() ?: return
            if (t.isBlank()) return
            val key = "${desc?.timestamp ?: 0L}:${t.length}:${t.hashCode()}"
            val prefs = getSharedPreferences("ginboard", Context.MODE_PRIVATE)
            if (prefs.getString("clipSeen", "") == key) return
            prefs.edit().putString("clipSeen", key).apply()
            run {
                lastClip = t
                lastClipTime = System.currentTimeMillis()
                ClipStore.add(this, t, secret)
                updateClipChip()
            }
        } catch (e: Exception) {
        }
    }

    private val clipExpire = Runnable { updateClipChip() }

    private fun pasteImage(key: String) {
        try {
            val f = ClipStore.imgFile(this, key)
            if (!f.exists()) return
            val mime = ClipStore.mimeOf(f.name)
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.clips", f)
            val ei = currentInputEditorInfo
            val accepts = ei?.contentMimeTypes?.any { ClipDescription.compareMimeTypes(mime, it) } == true
            var done = false
            if (accepts) {
                val info = android.view.inputmethod.InputContentInfo(uri, ClipDescription("image", arrayOf(mime)), null)
                done = currentInputConnection?.commitContent(info, android.view.inputmethod.InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null) == true
            }
            if (!done) {
                val cm = getSystemService(ClipboardManager::class.java) ?: return
                cm.setPrimaryClip(android.content.ClipData.newUri(contentResolver, "image", uri))
                android.widget.Toast.makeText(
                    this,
                    tr("Ô này không nhận ảnh trực tiếp. Đã chép ảnh, nhấn giữ ô nhập rồi chọn Dán.", "This field can't take images directly. Image copied, long-press the field and Paste."),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        } catch (e: Exception) {
        }
    }

    private fun fieldEmpty(): Boolean {
        val ic = currentInputConnection ?: return false
        val before = ic.getTextBeforeCursor(1, 0)
        val after = ic.getTextAfterCursor(1, 0)
        return before.isNullOrEmpty() && after.isNullOrEmpty()
    }

    private fun updateClipChip() {
        val age = System.currentTimeMillis() - lastClipTime
        if (lastClip.isNotEmpty() && ClipStore.load(this).none { it.text == lastClip }) lastClipTime = 0L
        val recent = lastClip.isNotEmpty() && lastClipTime > 0L && age < 3 * 60_000
        val show = recent && raw.isEmpty() && panel != "tools" && fieldEmpty()
        bar?.setClip(if (show) lastClip else null)
        clipHandler.removeCallbacks(clipExpire)
        if (recent) clipHandler.postDelayed(clipExpire, 3 * 60_000 - age + 100)
    }
}
