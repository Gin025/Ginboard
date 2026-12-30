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

class ToolsPanel(
    c: Context,
    private val th: Theme,
    vi: Boolean,
    private val onAction: (String) -> Unit
) : LinearLayout(c) {
    init {
        orientation = VERTICAL
        setBackgroundColor(th.bg)
        setPadding(c.dp(8), c.dp(6), c.dp(8), c.dp(6))
        val head = LinearLayout(c)
        head.orientation = HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val back = c.tv("ABC", 13f, th.text, true)
        back.gravity = Gravity.CENTER
        back.background = roundBg(th.key, c.dpf(8))
        back.setOnClickListener { onAction("abc") }
        head.addView(back, lp(c.dp(56), c.dp(30)))
        val hint = c.tv(
            c.tr("Nhấn giữ rồi kéo biểu tượng lên thanh công cụ để thêm, kéo từ thanh xuống đây để bỏ",
                "Long-press and drag an icon up to the toolbar to add it, drag from the toolbar down here to remove"),
            11f, th.sub
        )
        hint.setPadding(c.dp(10), 0, 0, 0)
        head.addView(hint, lp(0, WRAP, 1f))
        addView(head, lp(MATCH, WRAP).apply { bottomMargin = c.dp(6) })

        val onBar = Toolbar.get(c, th.samsung)
        val items = Toolbar.ALL.filter { it != "more" && it !in onBar }
        val grid = LinearLayout(c)
        grid.orientation = VERTICAL
        var line: LinearLayout? = null
        items.forEachIndexed { i, a ->
            if (i % 4 == 0) {
                val l = LinearLayout(c)
                l.orientation = HORIZONTAL
                grid.addView(l, lp(MATCH, 0, 1f))
                line = l
            }
            val tile = LinearLayout(c)
            tile.orientation = VERTICAL
            tile.gravity = Gravity.CENTER
            val ic = IconView(c, Toolbar.icon(a, th.samsung), th.text, 22f)
            ic.background = roundBg(th.key, c.dpf(24))
            tile.addView(ic, lp(c.dp(48), c.dp(48)))
            val label = if (a == "lang") {
                if (vi) c.tr("Đang gõ: Tiếng Việt", "Typing: Vietnamese") else c.tr("Đang gõ: English", "Typing: English")
            } else Toolbar.name(c, a)
            val t = c.tv(label, 11f, th.text)
            t.gravity = Gravity.CENTER_HORIZONTAL
            t.setLines(2)
            t.ellipsize = TextUtils.TruncateAt.END
            tile.addView(t, lp(MATCH, WRAP).apply { topMargin = c.dp(3) })
            tile.setOnClickListener { onAction(a) }
            tile.setOnLongClickListener { v ->
                v.startDragAndDrop(
                    android.content.ClipData.newPlainText("gbtool", "grid:$a"),
                    View.DragShadowBuilder(ic), null, 0
                )
                true
            }
            line?.addView(tile, lp(0, MATCH, 1f))
        }
        if (items.isEmpty()) {
            val t = c.tv(c.tr("Tất cả công cụ đã ở trên thanh công cụ", "All tools are already on the toolbar"), 13f, th.sub)
            t.gravity = Gravity.CENTER
            grid.addView(t, lp(MATCH, 0, 1f))
        } else {
            val rem = items.size % 4
            if (rem != 0) repeat(4 - rem) { line?.addView(View(c), lp(0, MATCH, 1f)) }
        }
        addView(grid, lp(MATCH, 0, 1f))

        setOnDragListener { _, e ->
            when (e.action) {
                android.view.DragEvent.ACTION_DRAG_STARTED ->
                    e.clipDescription?.label == "gbtool"
                android.view.DragEvent.ACTION_DRAG_ENTERED -> {
                    setBackgroundColor(th.pressed)
                    true
                }
                android.view.DragEvent.ACTION_DRAG_EXITED, android.view.DragEvent.ACTION_DRAG_ENDED -> {
                    setBackgroundColor(th.bg)
                    true
                }
                android.view.DragEvent.ACTION_DROP -> {
                    setBackgroundColor(th.bg)
                    val d = e.clipData?.getItemAt(0)?.text?.toString() ?: ""
                    if (d.startsWith("bar:")) {
                        val act = d.removePrefix("bar:")
                        if (act != "more") {
                            val l = Toolbar.get(context, th.samsung).toMutableList()
                            l.remove(act)
                            Toolbar.save(context, th.samsung, l)
                            onAction("tbchanged")
                        }
                    }
                    true
                }
                else -> true
            }
        }
    }
}
