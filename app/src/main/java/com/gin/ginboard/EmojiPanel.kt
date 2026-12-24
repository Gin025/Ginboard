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
    private val onAbc: () -> Unit,
    private val onSearch: (() -> Unit)? = null
) : LinearLayout(c) {
    private val grid = GridView(c)
    private val tabs = mutableListOf<TextView>()
    private var items: List<String> = emptyList()
    private var textMode = false
    private var itemSize = 26f
    private val extras: List<Pair<String, List<String>>> =
        if (P.b(c, "kaomoji", false)) listOf("(^‿^)" to Kaomoji.FACES.toList(), "★" to Kaomoji.SYMBOLS.toList()) else emptyList()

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
                    layoutParams = AbsLp(context.dp(46))
                }
                t.textSize = itemSize
                if (textMode) {
                    t.maxLines = 2
                    t.ellipsize = TextUtils.TruncateAt.END
                    t.setTextColor(th.text)
                } else {
                    t.maxLines = Int.MAX_VALUE
                    t.ellipsize = null
                }
                t.text = items[p]
                return t
            }
        }
        grid.setOnItemClickListener { _, _, p, _ ->
            val e = items[p]
            if (!textMode) addRecentEmoji(context, e)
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

        onSearch?.let { go ->
            val s = IconView(c, Icon.SEARCH, th.text, 20f)
            s.setOnClickListener { go() }
            bar.addView(s, lp(c.dp(40), c.dp(36)))
        }

        val tabRow = LinearLayout(c)
        tabRow.orientation = HORIZONTAL
        val faces = listOf("🕒") + EmojiData.CATS.map { it.second.first() } + extras.map { it.first }
        faces.forEachIndexed { i, _ ->
            val t = c.tv(faces[i], if (i > EmojiData.CATS.size) 15f else 20f, th.text)
            t.gravity = Gravity.CENTER
            t.setOnClickListener { select(i) }
            tabs.add(t)
            tabRow.addView(t, lp(if (i > EmojiData.CATS.size) WRAP else c.dp(44), c.dp(40)))
            if (i > EmojiData.CATS.size) t.setPadding(c.dp(8), 0, c.dp(8), 0)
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

    private fun recent(): List<String> = recentEmoji(context)

    private var curTab = -1

    fun onShown() {
        if (curTab == 0) select(0)
    }

    private fun select(i: Int) {
        curTab = i
        val cats = EmojiData.CATS.size
        textMode = i > cats
        val kao = i == cats + 1
        grid.numColumns = if (kao) 3 else 8
        itemSize = if (kao) 14f else if (textMode) 22f else 26f
        items = when {
            i == 0 -> recent()
            i <= cats -> EmojiData.CATS[i - 1].second
            else -> extras[i - cats - 1].second
        }
        (grid.adapter as BaseAdapter).notifyDataSetChanged()
        grid.setSelection(0)
        tabs.forEachIndexed { k, t ->
            t.background = if (k == i) roundBg(th.special, context.dpf(8)) else null
        }
    }
}
