package com.gin.harness

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.LinearLayout

class KeyView(c: Context) : View(c) {
    val got = StringBuilder()

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onCheckIsTextEditor() = true

    override fun onCreateInputConnection(o: EditorInfo): InputConnection {
        o.inputType = InputType.TYPE_NULL
        o.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN
        return object : BaseInputConnection(this, false) {
            override fun commitText(t: CharSequence?, p: Int): Boolean {
                got.append(t)
                return true
            }

            override fun deleteSurroundingText(b: Int, a: Int): Boolean {
                repeat(b) { if (got.isNotEmpty()) got.setLength(got.length - 1) }
                return true
            }
        }
    }

    override fun onKeyDown(k: Int, e: KeyEvent): Boolean {
        if (k == KeyEvent.KEYCODE_DEL) {
            if (got.isNotEmpty()) got.setLength(got.length - 1)
            return true
        }
        return super.onKeyDown(k, e)
    }

    override fun onDraw(cv: Canvas) = cv.drawColor(0xFFDDEEDD.toInt())
}

class FieldsActivity : Activity() {
    companion object {
        @Volatile
        var cur: FieldsActivity? = null
        const val HTML = "<html><body style='margin:0;font-size:24px'>" +
            "<input id='a' style='width:95%;height:70px;font-size:24px'><br>" +
            "<textarea id='b' style='width:95%;height:70px;font-size:24px'></textarea><br>" +
            "<div id='c' contenteditable='true' style='width:95%;height:70px;border:1px solid'></div>" +
            "</body></html>"
    }

    lateinit var field: View
    var second: EditText? = null
    var web: WebView? = null
    @Volatile
    var webReady = false
    var restarts = 0

    private val imm get() = getSystemService(InputMethodManager::class.java)

    private fun edit(type: Int, opts: Int = 0): EditText {
        val e = EditText(this)
        e.inputType = type
        e.imeOptions = opts or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        return e
    }

    private fun EditText.after(f: (Editable) -> Unit): EditText {
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable) = f(s)
        })
        return this
    }

    private fun fills(e: EditText): EditText {
        val all = listOf("vietnamnet.vn", "việt nam")
        var busy = false
        var before = 0
        e.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {
                if (!busy) before = s.length
            }

            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable) {
                val now = s.toString()
                if (busy || now.length <= before) return
                val rest = all.firstOrNull { it.length > now.length && it.startsWith(now, true) } ?: return
                busy = true
                s.append(rest.substring(now.length))
                busy = false
                e.setSelection(now.length, s.length)
            }
        })
        return e
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val kind = intent.getStringExtra("kind") ?: "text"
        val t = InputType.TYPE_CLASS_TEXT
        val multi = InputType.TYPE_TEXT_FLAG_MULTI_LINE
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(20, 120, 20, 20)
        field = when (kind) {
            "password" -> edit(t or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            "webpassword" -> edit(t or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
            "visible" -> edit(t or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
            "email" -> edit(t or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
            "uri" -> edit(t or InputType.TYPE_TEXT_VARIATION_URI, EditorInfo.IME_ACTION_GO)
            "number" -> edit(InputType.TYPE_CLASS_NUMBER)
            "phone" -> edit(InputType.TYPE_CLASS_PHONE)
            "search" -> edit(t, EditorInfo.IME_ACTION_SEARCH)
            "multi" -> edit(t or multi)
            "caps" -> edit(t or multi or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
            "restart" -> edit(t).also { e -> e.after { restarts++; imm.restartInput(e) } }
            "slow" -> edit(t).after { Thread.sleep(45) }
            "upper" -> edit(t).also { it.filters = arrayOf(InputFilter.AllCaps()) }
            "max" -> edit(t).also { it.filters = arrayOf(InputFilter.LengthFilter(8)) }
            "fill" -> fills(edit(t))
            "nosuggest" -> edit(t or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
            "extract" -> EditText(this).also { it.inputType = t }
            "null" -> KeyView(this)
            "web" -> WebView(this).also { w ->
                web = w
                w.settings.javaScriptEnabled = true
                w.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(v: WebView?, u: String?) {
                        webReady = true
                    }
                }
                w.loadDataWithBaseURL("https://localhost/", HTML, "text/html", "utf-8", null)
            }
            else -> edit(t)
        }
        root.addView(field, LinearLayout.LayoutParams(-1, if (kind == "web") 700 else if (kind == "null") 300 else -2))
        if (kind == "two") second = edit(t).also { root.addView(it, LinearLayout.LayoutParams(-1, -2)) }
        root.setBackgroundColor(0xFFFFFFFF.toInt())
        setContentView(root)
        field.requestFocus()
        cur = this
    }

    override fun onWindowFocusChanged(has: Boolean) {
        super.onWindowFocusChanged(has)
        if (has && web == null) field.postDelayed({ imm.showSoftInput(field, 0) }, 50)
    }

    override fun onDestroy() {
        if (cur === this) cur = null
        super.onDestroy()
    }
}
