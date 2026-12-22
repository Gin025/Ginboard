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

class EmojiPanel(
    c: Context,
    private val th: Theme,
    private val onEmoji: (String) -> Unit,
    private val onDelete: () -> Unit,
    private val onAbc: () -> Unit
) : LinearLayout(c) {
    private val grid = GridView(c)
    private val tabs = mutableListOf<TextView>()
    private var items: List<String> = emptyList()

    init {
        orientation = VERTICAL
        setBackgroundColor(th.bg)
        grid.numColumns = 8
        grid.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        grid.verticalSpacing = 0
        grid.selector = roundBg(th.pressed, c.dpf(8))
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(p: Int) = items[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, v: View?, parent: ViewGroup?): View {
                val t = (v as? TextView) ?: TextView(context).apply {
                    gravity = Gravity.CENTER
                    textSize = 26f
                    layoutParams = AbsLp(context.dp(46))
                }
                t.text = items[p]
                return t
            }
        }
        grid.setOnItemClickListener { _, _, p, _ ->
            val e = items[p]
            addRecent(e)
            onEmoji(e)
        }
        addView(grid, lp(MATCH, 0, 1f))

        val bar = LinearLayout(c)
        bar.orientation = HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setBackgroundColor(th.bar)
        val abc = c.tv("ABC", 15f, th.text, true)
        abc.gravity = Gravity.CENTER
        abc.background = roundBg(th.special, c.dpf(8))
        abc.setOnClickListener { onAbc() }
        bar.addView(abc, lp(c.dp(56), c.dp(36)).apply { setMargins(c.dp(6), 0, c.dp(4), 0) })

        val tabRow = LinearLayout(c)
        tabRow.orientation = HORIZONTAL
        val names = listOf("recent") + EmojiData.CATS.map { it.first }
        val faces = listOf("🕒") + EmojiData.CATS.map { it.second.first() }
        names.forEachIndexed { i, _ ->
            val t = c.tv(faces[i], 20f, th.text)
            t.gravity = Gravity.CENTER
            t.setOnClickListener { select(i) }
            tabs.add(t)
            tabRow.addView(t, lp(c.dp(44), c.dp(40)))
        }
        val hs = HorizontalScrollView(c)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(tabRow)
        bar.addView(hs, lp(0, WRAP, 1f))

        val del = IconView(c, Icon.DEL, th.text, 20f)
        del.background = roundBg(th.special, c.dpf(8))
        del.setOnClickListener { onDelete() }
        bar.addView(del, lp(c.dp(56), c.dp(36)).apply { setMargins(c.dp(4), 0, c.dp(6), 0) })
        addView(bar, lp(MATCH, c.dp(48)))
        select(if (recent().isEmpty()) 1 else 0)
    }

    private class AbsLp(h: Int) : android.widget.AbsListView.LayoutParams(MATCH, h)

    private fun recent(): List<String> =
        P.s(context, "recentEmoji", "").split(" ").filter { it.isNotEmpty() }

    private fun addRecent(e: String) {
        val l = recent().toMutableList()
        l.remove(e)
        l.add(0, e)
        P.putRaw(context, "recentEmoji", l.take(32).joinToString(" "))
    }

    private fun select(i: Int) {
        items = if (i == 0) recent() else EmojiData.CATS[i - 1].second
        (grid.adapter as BaseAdapter).notifyDataSetChanged()
        grid.setSelection(0)
        tabs.forEachIndexed { k, t ->
            t.background = if (k == i) roundBg(th.special, context.dpf(8)) else null
        }
    }
}
