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

class ClipItem(val text: String, var pin: Boolean, val time: Long)

object ClipStore {
    private const val MAX = 40

    fun load(c: Context): MutableList<ClipItem> {
        val out = mutableListOf<ClipItem>()
        try {
            val a = JSONArray(P.s(c, "clips", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(ClipItem(o.getString("t"), o.optBoolean("p"), o.optLong("w")))
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun save(c: Context, list: List<ClipItem>) {
        val a = JSONArray()
        for (it in list) a.put(JSONObject().put("t", it.text).put("p", it.pin).put("w", it.time))
        c.getSharedPreferences("ginboard", Context.MODE_PRIVATE).edit().putString("clips", a.toString()).apply()
    }

    fun add(c: Context, text: String) {
        if (text.isBlank()) return
        val list = load(c)
        val old = list.firstOrNull { it.text == text }
        list.remove(old)
        list.add(0, ClipItem(text, old?.pin ?: false, System.currentTimeMillis()))
        var unpinned = 0
        val keep = list.filter { if (it.pin) true else ++unpinned <= MAX }
        save(c, keep)
    }

    fun togglePin(c: Context, text: String) {
        val list = load(c)
        list.firstOrNull { it.text == text }?.let { it.pin = !it.pin }
        save(c, list)
    }

    fun remove(c: Context, text: String) = save(c, load(c).filter { it.text != text })

    fun clearUnpinned(c: Context) = save(c, load(c).filter { it.pin })

    fun clearAll(c: Context) = save(c, emptyList())
}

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
        context.getSharedPreferences("ginboard", Context.MODE_PRIVATE).edit()
            .putString("recentEmoji", l.take(32).joinToString(" ")).apply()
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

class ClipPanel(
    c: Context,
    private val th: Theme,
    private val onPaste: (String) -> Unit,
    private val onAbc: () -> Unit
) : LinearLayout(c) {
    private val list = LinearLayout(c)

    init {
        orientation = VERTICAL
        setBackgroundColor(th.bg)
        val head = LinearLayout(c)
        head.orientation = HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(c.dp(12), 0, c.dp(8), 0)
        val abc = c.tv("ABC", 14f, th.text, true)
        abc.gravity = Gravity.CENTER
        abc.background = roundBg(th.special, c.dpf(8))
        abc.setOnClickListener { onAbc() }
        head.addView(abc, lp(c.dp(52), c.dp(32)))
        head.addView(c.tv(c.tr("  Bộ nhớ tạm", "  Clipboard"), 16f, th.text, true), lp(0, WRAP, 1f))
        val clear = c.tv(c.tr("Xóa", "Clear"), 14f, th.accent, true)
        clear.setPadding(c.dp(12), c.dp(8), c.dp(12), c.dp(8))
        clear.setOnClickListener {
            ClipStore.clearUnpinned(context)
            refresh()
        }
        head.addView(clear)
        addView(head, lp(MATCH, c.dp(46)))
        list.orientation = VERTICAL
        list.setPadding(c.dp(8), 0, c.dp(8), c.dp(8))
        val sc = ScrollView(c)
        sc.addView(list)
        addView(sc, lp(MATCH, 0, 1f))
        refresh()
    }

    fun refresh() {
        list.removeAllViews()
        val items = ClipStore.load(context).sortedByDescending { if (it.pin) 1 else 0 }
        if (items.isEmpty()) {
            val t = context.tv(
                context.tr("Chưa có gì. Văn bản bạn sao chép sẽ hiện ở đây.", "Nothing yet. Text you copy will show up here."),
                14f, th.sub
            )
            t.gravity = Gravity.CENTER
            t.setPadding(0, context.dp(30), 0, 0)
            list.addView(t, lp(MATCH, WRAP))
            return
        }
        for (it in items) {
            val row = LinearLayout(context)
            row.orientation = HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.background = roundBg(th.key, context.dpf(10))
            row.setPadding(context.dp(12), context.dp(10), context.dp(4), context.dp(10))
            val t = context.tv(it.text, 14f, th.text)
            t.maxLines = 2
            t.ellipsize = TextUtils.TruncateAt.END
            row.addView(t, lp(0, WRAP, 1f))
            val pin = IconView(context, Icon.PIN, if (it.pin) th.accent else th.sub, 16f)
            pin.setOnClickListener { _ ->
                ClipStore.togglePin(context, it.text)
                refresh()
            }
            row.addView(pin, lp(context.dp(40), context.dp(36)))
            row.setOnClickListener { _ -> onPaste(it.text) }
            row.setOnLongClickListener { _ ->
                ClipStore.remove(context, it.text)
                refresh()
                true
            }
            list.addView(row, lp(MATCH, WRAP).apply { topMargin = context.dp(6) })
        }
    }
}

class Smartbar(
    c: Context,
    private val th: Theme,
    private val onAction: (String) -> Unit,
    private val onPick: (String) -> Unit
) : FrameLayout(c) {
    private val tools = LinearLayout(c)
    private val sugg = LinearLayout(c)
    private val clipChip = c.tv("", 13f, th.text)
    private var chipText = ""

    init {
        setBackgroundColor(th.bar)
        tools.orientation = LinearLayout.HORIZONTAL
        tools.gravity = Gravity.CENTER_VERTICAL
        fun icon(type: Int, act: String, w: Int = 46) {
            val v = IconView(c, type, th.sub, 20f)
            v.setOnClickListener { onAction(act) }
            tools.addView(v, lp(c.dp(w), MATCH))
        }
        icon(Icon.EMOJI, "emoji")
        icon(Icon.CLIP, "clip")
        icon(Icon.EDIT, "edit")
        icon(Icon.SETTINGS, "settings")
        icon(Icon.MORE, "more")
        clipChip.maxLines = 1
        clipChip.ellipsize = TextUtils.TruncateAt.END
        clipChip.background = roundBg(th.key, c.dpf(14))
        clipChip.setPadding(c.dp(12), c.dp(4), c.dp(12), c.dp(4))
        clipChip.gravity = Gravity.CENTER_VERTICAL
        clipChip.setOnClickListener { if (chipText.isNotEmpty()) onPick("\u0000clip:" + chipText) }
        tools.addView(clipChip, lp(0, c.dp(30), 1f).apply { setMargins(c.dp(4), 0, c.dp(4), 0) })
        icon(Icon.HIDE, "hide", 44)
        addView(tools, LayoutParams(MATCH, MATCH))

        sugg.orientation = LinearLayout.HORIZONTAL
        sugg.gravity = Gravity.CENTER_VERTICAL
        addView(sugg, LayoutParams(MATCH, MATCH))
        sugg.visibility = View.GONE
    }

    fun setLang(vi: Boolean) {}

    fun setClip(text: String?) {
        chipText = text ?: ""
        clipChip.text = chipText.replace('\n', ' ')
        clipChip.visibility = if (chipText.isEmpty()) View.INVISIBLE else View.VISIBLE
    }

    fun showSuggestions(words: List<String>) {
        if (words.isEmpty()) {
            sugg.visibility = View.GONE
            tools.visibility = View.VISIBLE
            return
        }
        sugg.removeAllViews()
        val order = when (words.size) {
            1 -> listOf(words[0])
            2 -> listOf(words[1], words[0])
            else -> listOf(words[1], words[0], words[2])
        }
        order.forEachIndexed { i, w ->
            if (i > 0) {
                val sep = View(context)
                sep.setBackgroundColor(th.sub and 0x55FFFFFF)
                sugg.addView(sep, lp(context.dp(1), context.dp(20)))
            }
            val t = context.tv(w, 16f, th.text, w == words[0])
            t.gravity = Gravity.CENTER
            t.maxLines = 1
            t.ellipsize = TextUtils.TruncateAt.END
            if (w == words[0]) t.typeface = Typeface.DEFAULT_BOLD
            t.setOnClickListener { onPick(w) }
            sugg.addView(t, lp(0, MATCH, 1f))
        }
        tools.visibility = View.GONE
        sugg.visibility = View.VISIBLE
    }
}

class ToolsPanel(
    c: Context,
    private val th: Theme,
    vi: Boolean,
    private val onAction: (String) -> Unit
) : LinearLayout(c) {
    init {
        orientation = VERTICAL
        setBackgroundColor(th.bg)
        setPadding(c.dp(8), c.dp(10), c.dp(8), c.dp(8))
        val items = listOf(
            Triple(Icon.ONEHAND, c.tr("Bàn phím một tay", "One-handed"), "onehand"),
            Triple(Icon.RESIZE, c.tr("Kích cỡ bàn phím", "Keyboard size"), "resize"),
            Triple(Icon.EDIT, c.tr("Sửa văn bản", "Text editing"), "edit"),
            Triple(Icon.GLOBE, if (vi) c.tr("Đang gõ: Tiếng Việt", "Typing: Vietnamese") else c.tr("Đang gõ: English", "Typing: English"), "lang"),
            Triple(Icon.THEME, c.tr("Đổi sáng / tối", "Light / dark"), "theme"),
            Triple(Icon.EMOJI, "Emoji", "emoji"),
            Triple(Icon.CLIP, c.tr("Bộ nhớ tạm", "Clipboard"), "clip"),
            Triple(Icon.SETTINGS, c.tr("Cài đặt", "Settings"), "settings")
        )
        var line: LinearLayout? = null
        items.forEachIndexed { i, it ->
            if (i % 4 == 0) {
                line = LinearLayout(c).also { l ->
                    l.orientation = HORIZONTAL
                    addView(l, lp(MATCH, 0, 1f))
                }
            }
            val tile = LinearLayout(c)
            tile.orientation = VERTICAL
            tile.gravity = Gravity.CENTER
            val ic = IconView(c, it.first, th.text, 22f)
            ic.background = roundBg(th.key, c.dpf(26))
            tile.addView(ic, lp(c.dp(52), c.dp(52)))
            val t = c.tv(it.second, 12f, th.text)
            t.gravity = Gravity.CENTER
            t.maxLines = 2
            tile.addView(t, lp(MATCH, WRAP).apply { topMargin = c.dp(4) })
            tile.setOnClickListener { _ -> onAction(it.third) }
            ic.setOnClickListener { _ -> onAction(it.third) }
            line?.addView(tile, lp(0, MATCH, 1f))
        }
        val back = c.tv("ABC", 14f, th.text, true)
        back.gravity = Gravity.CENTER
        back.background = roundBg(th.key, c.dpf(8))
        back.setOnClickListener { onAction("abc") }
        addView(back, lp(c.dp(72), c.dp(36)).apply { gravity = Gravity.START })
    }
}

class EditPanel(
    c: Context,
    private val th: Theme,
    private val onEdit: (String) -> Unit
) : LinearLayout(c) {
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var selecting = false
    private lateinit var selBtn: TextView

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
            return
        }
        onEdit(if (selecting && act in setOf("up", "down", "left", "right", "home", "end")) "sel_$act" else act)
        if (act in setOf("cut", "copy", "paste", "selectall", "delete") && selecting) {
            selecting = false
            selBtn.background = roundBg(th.key, th.radius)
        }
    }
}
