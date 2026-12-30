package com.gin.ginboard

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

class EditPanel(
    c: Context,
    private val th: Theme,
    private val onEdit: (String) -> Unit
) : LinearLayout(c) {
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var selecting = false
    private lateinit var selBtn: TextView

    fun cancelAll() = h.removeCallbacksAndMessages(null)

    override fun onDetachedFromWindow() {
        cancelAll()
        super.onDetachedFromWindow()
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(th.bg)
        setPadding(c.dp(6), c.dp(6), c.dp(6), c.dp(6))
        val rows = listOf(
            listOf("home" to c.tr("Đầu dòng", "Home"), "up" to "▲", "end" to c.tr("Cuối dòng", "End")),
            listOf("left" to "◀", "select" to c.tr("Chọn", "Select"), "right" to "▶"),
            listOf("selectall" to c.tr("Chọn tất cả", "Select all"), "down" to "▼", "delete" to c.tr("Xóa", "Delete")),
            listOf("cut" to c.tr("Cắt", "Cut"), "copy" to c.tr("Sao chép", "Copy"), "paste" to c.tr("Dán", "Paste"), "abc" to "ABC")
        )
        for (r in rows) {
            val line = LinearLayout(c)
            line.orientation = HORIZONTAL
            for ((act, label) in r) {
                val b = c.tv(label, if (label.length == 1) 20f else 14f, th.text, act == "abc")
                b.gravity = Gravity.CENTER
                b.background = roundBg(if (act == "abc") th.special else th.key, th.radius)
                if (act == "select") selBtn = b
                val repeatable = act in setOf("up", "down", "left", "right", "delete")
                if (repeatable) {
                    val rep = object : Runnable {
                        override fun run() {
                            fire(act)
                            h.postDelayed(this, 70)
                        }
                    }
                    b.setOnTouchListener { v, e ->
                        when (e.actionMasked) {
                            android.view.MotionEvent.ACTION_DOWN -> {
                                v.isPressed = true
                                fire(act)
                                h.postDelayed(rep, 400)
                            }
                            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                                v.isPressed = false
                                h.removeCallbacks(rep)
                            }
                        }
                        true
                    }
                } else {
                    b.setOnClickListener { fire(act) }
                }
                line.addView(b, lp(0, MATCH, 1f).apply { setMargins(c.dp(3), c.dp(3), c.dp(3), c.dp(3)) })
            }
            addView(line, lp(MATCH, 0, 1f))
        }
    }

    private fun fire(act: String) {
        if (act == "select") {
            selecting = !selecting
            selBtn.background = roundBg(if (selecting) th.accent else th.key, th.radius)
            selBtn.setTextColor(if (selecting) Contrast.readable(th.text, th.accent) else th.text)
            return
        }
        onEdit(if (selecting && act in setOf("up", "down", "left", "right", "home", "end")) "sel_$act" else act)
        if (act in setOf("cut", "copy", "paste", "selectall", "delete") && selecting) {
            selecting = false
            selBtn.background = roundBg(th.key, th.radius)
        }
    }
}
