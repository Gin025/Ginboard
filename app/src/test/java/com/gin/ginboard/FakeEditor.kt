package com.gin.ginboard

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import android.text.InputType
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import java.util.Random

class FakePrefs(private val map: MutableMap<String, Any> = HashMap()) : SharedPreferences, SharedPreferences.Editor {
    override fun getAll(): MutableMap<String, *> = map
    override fun getString(k: String, d: String?) = map[k] as? String ?: d
    override fun getStringSet(k: String, d: MutableSet<String>?) = d
    override fun getInt(k: String, d: Int) = map[k] as? Int ?: d
    override fun getLong(k: String, d: Long) = map[k] as? Long ?: d
    override fun getFloat(k: String, d: Float) = d
    override fun getBoolean(k: String, d: Boolean) = map[k] as? Boolean ?: d
    override fun contains(k: String) = k in map
    override fun edit(): SharedPreferences.Editor = this
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    private fun set(k: String, v: Any?): SharedPreferences.Editor {
        if (v == null) map.remove(k) else map[k] = v
        return this
    }
    override fun putString(k: String, v: String?) = set(k, v)
    override fun putStringSet(k: String, v: MutableSet<String>?) = this
    override fun putInt(k: String, v: Int) = set(k, v)
    override fun putLong(k: String, v: Long) = set(k, v)
    override fun putFloat(k: String, v: Float) = this
    override fun putBoolean(k: String, v: Boolean) = set(k, v)
    override fun remove(k: String) = set(k, null)
    override fun clear(): SharedPreferences.Editor {
        map.clear()
        return this
    }
    override fun commit() = true
    override fun apply() = Unit
}

private class FakeResources : Resources(null, null, null) {
    override fun getDisplayMetrics() = DisplayMetrics().apply { density = 1f }
    override fun getConfiguration() = Configuration()
}

class TestIme(vararg settings: Pair<String, Any>) : GinIME() {
    private val prefs = HashMap<String, FakePrefs>()
    private val res = FakeResources()
    lateinit var editor: FakeEditor

    init {
        prefs["ginboard"] = FakePrefs(hashMapOf("clipOn" to false, *settings))
        P.invalidate()
    }

    override fun getSharedPreferences(n: String, m: Int) = prefs.getOrPut(n) { FakePrefs() }
    override fun getResources(): Resources = res
    override fun getApplicationContext(): Context = this
    override fun getCurrentInputConnection(): InputConnection = editor.ic
    override fun getCurrentInputEditorInfo(): EditorInfo = editor.info()
    override fun sendDownUpKeyEvents(code: Int) = editor.key(code)
    override fun onCreateInputView(): View {
        GinIME::class.java.getDeclaredField("th").apply { isAccessible = true }.set(this, Theme.of(this))
        GinIME::class.java.getDeclaredField("builtVer").apply { isAccessible = true }.setInt(this, P.ver(this))
        return View(this)
    }

    fun focus(e: FakeEditor) {
        editor = e
        onStartInputView(e.info(), false)
    }

    fun press(c: Char) {
        val t = c.toString()
        when (c) {
            '<' -> onSpecial(Key("", Key.DEL))
            ' ' -> onSpecial(Key(" ", Key.SPACE))
            '\n' -> onSpecial(Key("", Key.ENTER))
            '{' -> onCursor(-1)
            '}' -> onCursor(2)
            '|' -> onDeleteWord()
            else -> onChar(Key(t), t)
        }
    }
}

class FakeEditor(
    private val ime: TestIme,
    private val type: Int = InputType.TYPE_CLASS_TEXT,
    private val restarts: Boolean = false,
    private val merge: Random? = null,
    private val limit: Int = Int.MAX_VALUE
) {
    val text = StringBuilder()
    private var a = 0
    private var b = 0
    private var ca = -1
    private var cb = -1
    private var batch = 0
    private var last = intArrayOf(0, 0, -1, -1)
    private var before = ""
    private val wire = ArrayDeque<() -> Unit>()

    fun info() = EditorInfo().also {
        it.inputType = type
        it.initialSelStart = a
        it.initialSelEnd = b
        it.imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION
    }

    private fun changed() {
        if (batch > 0) return
        val now = intArrayOf(a, b, ca, cb)
        if (!now.contentEquals(last)) {
            val old = last
            last = now
            if (merge != null && wire.isNotEmpty() && merge.nextInt(3) == 0) wire.removeLast()
            wire.addLast { ime.onUpdateSelection(old[0], old[1], now[0], now[1], now[2], now[3]) }
        }
        if (restarts && text.toString() != before) {
            before = text.toString()
            ca = -1
            cb = -1
            last = intArrayOf(a, b, -1, -1)
            val i = info()
            wire.addLast { ime.onStartInputView(i, true) }
        }
    }

    fun deliver(n: Int) {
        var k = n
        while (k-- > 0 && wire.isNotEmpty()) wire.removeFirst()()
    }

    fun flush() {
        var guard = 0
        while (wire.isNotEmpty()) {
            check(guard++ < 10000)
            wire.removeFirst()()
        }
    }

    fun waiting() = wire.size

    private fun replace(s: Int, e: Int, t: CharSequence) {
        val room = t.take(maxOf(0, limit - (text.length - (e - s))))
        text.replace(s, e, room.toString())
        a = s + room.length
        b = a
    }

    fun tap(s: Int, e: Int = s) {
        a = s
        b = e
        ca = -1
        cb = -1
        changed()
    }

    fun set(t: String) {
        text.setLength(0)
        text.append(t)
        tap(t.length)
    }

    fun key(code: Int) {
        ca = -1
        cb = -1
        when (code) {
            KeyEvent.KEYCODE_DEL -> if (a != b) replace(minOf(a, b), maxOf(a, b), "") else if (a > 0) replace(text.offsetByCodePoints(a, -1), a, "")
            KeyEvent.KEYCODE_ENTER -> replace(minOf(a, b), maxOf(a, b), "\n")
        }
        changed()
    }

    val ic: InputConnection = object : BaseInputConnection(View(null), false) {
        override fun getTextBeforeCursor(n: Int, f: Int): CharSequence = text.substring(maxOf(0, a - n), a)
        override fun getTextAfterCursor(n: Int, f: Int): CharSequence = text.substring(b, minOf(text.length, b + n))
        override fun getExtractedText(r: ExtractedTextRequest, f: Int) = ExtractedText().also {
            it.text = text.toString()
            it.selectionStart = a
            it.selectionEnd = b
        }
        override fun getSelectedText(f: Int): CharSequence? = if (a == b) null else text.substring(a, b)
        override fun getCursorCapsMode(m: Int) = 0
        override fun beginBatchEdit(): Boolean {
            batch++
            return true
        }
        override fun endBatchEdit(): Boolean {
            batch--
            changed()
            return true
        }
        override fun deleteSurroundingText(x: Int, y: Int): Boolean {
            val s = maxOf(0, a - x)
            text.delete(b, minOf(text.length, b + y))
            text.delete(s, a)
            b -= a - s
            a = s
            changed()
            return true
        }
        override fun commitText(t: CharSequence, p: Int): Boolean {
            if (ca >= 0) replace(ca, cb, t) else replace(a, b, t)
            ca = -1
            cb = -1
            changed()
            return true
        }
        override fun setComposingText(t: CharSequence, p: Int): Boolean {
            val s = if (ca >= 0) ca else a
            if (ca >= 0) replace(ca, cb, t) else replace(a, b, t)
            ca = if (t.isEmpty()) -1 else s
            cb = if (t.isEmpty()) -1 else s + t.length
            changed()
            return true
        }
        override fun setComposingRegion(s: Int, e: Int): Boolean {
            ca = s
            cb = e
            changed()
            return true
        }
        override fun finishComposingText(): Boolean {
            ca = -1
            cb = -1
            changed()
            return true
        }
        override fun setSelection(s: Int, e: Int): Boolean {
            check(s in 0..text.length && e in 0..text.length) { "setSelection($s,$e) trong ${text.length} chu" }
            a = s
            b = e
            changed()
            return true
        }
    }
}
