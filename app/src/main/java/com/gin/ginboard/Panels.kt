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

class ClipItem(val text: String, var pin: Boolean, val time: Long, val secret: Boolean = false)

object ClipStore {
    const val IMG = "\u0001img:"
    private val thumbs = HashMap<String, android.graphics.Bitmap>()

    fun isImg(t: String) = t.startsWith(IMG)

    fun imgFile(c: Context, t: String) = java.io.File(java.io.File(c.filesDir, "clips"), t.removePrefix(IMG))

    fun mimeOf(t: String): String {
        val n = t.lowercase()
        return when {
            n.endsWith(".png") -> "image/png"
            n.endsWith(".gif") -> "image/gif"
            n.endsWith(".webp") -> "image/webp"
            else -> "image/jpeg"
        }
    }

    fun addImage(c: Context, uri: android.net.Uri, mime: String): String? {
        return try {
            val bytes = c.contentResolver.openInputStream(uri)?.use { inp ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16384)
                var total = 0
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > 20 * 1024 * 1024) return null
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: return null
            val md = java.security.MessageDigest.getInstance("MD5").digest(bytes)
            val hex = md.joinToString("") { "%02x".format(it) }
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("gif") -> "gif"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val dir = java.io.File(c.filesDir, "clips")
            dir.mkdirs()
            val f = java.io.File(dir, "$hex.$ext")
            if (!f.exists()) f.writeBytes(bytes)
            val key = IMG + f.name
            add(c, key)
            key
        } catch (e: Exception) {
            null
        }
    }

    fun thumb(c: Context, t: String): android.graphics.Bitmap? {
        thumbs[t]?.let { return it }
        return try {
            val f = imgFile(c, t)
            val o = android.graphics.BitmapFactory.Options()
            o.inJustDecodeBounds = true
            android.graphics.BitmapFactory.decodeFile(f.path, o)
            var s = 1
            while (o.outWidth / (s * 2) >= 300 && o.outHeight / (s * 2) >= 300) s *= 2
            val o2 = android.graphics.BitmapFactory.Options()
            o2.inSampleSize = s
            val b = android.graphics.BitmapFactory.decodeFile(f.path, o2) ?: return null
            if (thumbs.size > 60) thumbs.clear()
            thumbs[t] = b
            b
        } catch (e: Exception) {
            null
        }
    }

    fun load(c: Context): MutableList<ClipItem> {
        val out = mutableListOf<ClipItem>()
        try {
            val a = JSONArray(P.s(c, "clips", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val it = ClipItem(o.getString("t"), o.optBoolean("p"), o.optLong("w"), o.optBoolean("s"))
                out.add(it)
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun save(c: Context, list: List<ClipItem>) {
        val a = JSONArray()
        for (it in list) a.put(JSONObject().put("t", it.text).put("p", it.pin).put("w", it.time).put("s", it.secret))
        c.getSharedPreferences("ginboard", Context.MODE_PRIVATE).edit().putString("clips", a.toString()).apply()
        try {
            val used = list.filter { isImg(it.text) }.map { it.text.removePrefix(IMG) }.toSet()
            java.io.File(c.filesDir, "clips").listFiles()?.forEach { if (it.name !in used) it.delete() }
            thumbs.keys.retainAll(list.map { it.text }.toSet())
        } catch (e: Exception) {
        }
    }

    fun isSecret(c: Context, text: String) = load(c).any { it.text == text && it.secret }

    fun add(c: Context, text: String, secret: Boolean = false) {
        if (text.isBlank()) return
        val list = load(c)
        val old = list.firstOrNull { it.text == text }
        list.remove(old)
        list.add(0, ClipItem(text, old?.pin ?: false, System.currentTimeMillis(), secret || old?.secret == true))
        save(c, list)
    }

    fun togglePin(c: Context, text: String) {
        val list = load(c)
        list.firstOrNull { it.text == text }?.let { it.pin = !it.pin }
        save(c, list)
    }

    fun remove(c: Context, text: String) = save(c, load(c).filter { it.text != text })

    fun removeMany(c: Context, texts: Set<String>) = save(c, load(c).filter { it.text !in texts })

    fun clearUnpinned(c: Context) = save(c, load(c).filter { it.pin })

    fun clearAll(c: Context) = save(c, emptyList())

    fun clearSecret(c: Context): Int {
        val list = load(c)
        val keep = list.filter { !it.secret || it.pin }
        save(c, keep)
        return list.size - keep.size
    }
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

class CheckDot(c: Context, private val th: Theme) : View(c) {
    var on = false
        set(v) { field = v; invalidate() }
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: android.graphics.Canvas) {
        val d = resources.displayMetrics.density
        val r = minOf(width, height) / 2f - d * 1.2f
        val cx = width / 2f
        val cy = height / 2f
        if (on) {
            paint.style = android.graphics.Paint.Style.FILL
            paint.color = th.text
            canvas.drawCircle(cx, cy, r, paint)
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = d * 1.8f
            paint.strokeCap = android.graphics.Paint.Cap.ROUND
            paint.strokeJoin = android.graphics.Paint.Join.ROUND
            paint.color = th.bg
            val path = android.graphics.Path()
            path.moveTo(cx - r * 0.45f, cy + r * 0.02f)
            path.lineTo(cx - r * 0.1f, cy + r * 0.36f)
            path.lineTo(cx + r * 0.48f, cy - r * 0.3f)
            canvas.drawPath(path, paint)
        } else {
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = d * 1.3f
            paint.color = th.sub
            canvas.drawCircle(cx, cy, r, paint)
        }
    }
}

class ClipPanel(
    c: Context,
    private val th: Theme,
    private val onPaste: (String) -> Unit,
    private val onAbc: () -> Unit
) : LinearLayout(c) {
    private val head = LinearLayout(c)
    private val list = LinearLayout(c)
    private val scroll = ScrollView(c)
    private val confirm = LinearLayout(c)
    private var pinnedOnly = false
    private var selecting = false
    private val selected = mutableSetOf<String>()
    private var visible: List<ClipItem> = emptyList()

    init {
        orientation = VERTICAL
        setBackgroundColor(th.bg)
        head.orientation = HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        addView(head, lp(MATCH, c.dp(44)))
        list.orientation = VERTICAL
        list.setPadding(c.dp(8), 0, c.dp(8), c.dp(8))
        scroll.addView(list)
        addView(scroll, lp(MATCH, 0, 1f))
        confirm.orientation = VERTICAL
        confirm.visibility = GONE
        addView(confirm, lp(MATCH, WRAP).apply { setMargins(c.dp(10), c.dp(6), c.dp(10), c.dp(8)) })
        refresh()
    }

    private fun startSelect(first: String?) {
        if (ClipStore.load(context).isEmpty()) return
        selecting = true
        selected.clear()
        if (first != null) selected.add(first)
        refresh()
    }

    private fun endSelect() {
        selecting = false
        selected.clear()
        hideConfirm()
        refresh()
    }

    private fun hideConfirm() {
        confirm.visibility = GONE
        head.alpha = 1f
        scroll.alpha = 1f
    }

    private fun askDelete() {
        val c = context
        val n = selected.size
        if (n == 0) return
        confirm.removeAllViews()
        confirm.background = roundBg(if (th.samsung) th.clipCard else th.key, c.dpf(22))
        val t = c.tv(c.tr("Xóa $n mục?", "Delete $n item${if (n > 1) "s" else ""}?"), 15f, th.text)
        t.setPadding(c.dp(22), c.dp(18), c.dp(22), c.dp(6))
        confirm.addView(t)
        val row = LinearLayout(c)
        row.orientation = HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val cancel = c.tv(c.tr("Hủy", "Cancel"), 16f, th.text, true)
        cancel.gravity = Gravity.CENTER
        cancel.setOnClickListener { hideConfirm() }
        row.addView(cancel, lp(0, c.dp(50), 1f))
        val bar = View(c)
        bar.setBackgroundColor(th.sub)
        bar.alpha = 0.5f
        row.addView(bar, lp(c.dp(1), c.dp(18)))
        val del = c.tv(c.tr("Xóa", "Delete"), 16f, 0xFFF0524A.toInt(), true)
        del.gravity = Gravity.CENTER
        del.setOnClickListener {
            ClipStore.removeMany(context, selected.toSet())
            endSelect()
        }
        row.addView(del, lp(0, c.dp(50), 1f))
        confirm.addView(row, lp(MATCH, WRAP).apply { bottomMargin = c.dp(4) })
        confirm.visibility = VISIBLE
        head.alpha = 0.35f
        scroll.alpha = 0.35f
    }

    private fun pinSelected() {
        if (selected.isEmpty()) return
        val items = ClipStore.load(context).filter { it.text in selected }
        val pinAll = items.any { !it.pin }
        for (it in items) if (it.pin != pinAll) ClipStore.togglePin(context, it.text)
        endSelect()
    }

    private fun buildHead() {
        val c = context
        head.removeAllViews()
        if (selecting) {
            val back = IconView(c, if (th.samsung) Icon.KEYBOARD else Icon.BACK, th.sub, 18f)
            back.setOnClickListener { endSelect() }
            head.addView(back, lp(c.dp(46), MATCH))
            if (th.samsung) {
                val bar = View(c)
                bar.setBackgroundColor(th.sub)
                head.addView(bar, lp(c.dp(1), c.dp(18)))
            }
            val allSel = visible.isNotEmpty() && visible.all { it.text in selected }
            val allBox = LinearLayout(c)
            allBox.orientation = HORIZONTAL
            allBox.gravity = Gravity.CENTER_VERTICAL
            allBox.setPadding(c.dp(12), 0, c.dp(8), 0)
            val dot = CheckDot(c, th)
            dot.on = allSel
            allBox.addView(dot, lp(c.dp(22), c.dp(22)))
            allBox.addView(c.tv("  " + c.tr("Tất cả", "All"), 15f, th.text))
            allBox.setOnClickListener {
                if (allSel) selected.clear() else visible.forEach { selected.add(it.text) }
                refresh()
            }
            head.addView(allBox, lp(WRAP, MATCH))
            head.addView(View(c), lp(0, 1, 1f))
            head.addView(c.tv(selected.size.toString(), 15f, th.text), lp(WRAP, WRAP).apply { rightMargin = c.dp(10) })
            val bar2 = View(c)
            bar2.setBackgroundColor(th.sub)
            head.addView(bar2, lp(c.dp(1), c.dp(18)))
            val pin = IconView(c, Icon.PIN, if (selected.isEmpty()) th.sub else th.text, 18f)
            pin.setOnClickListener { pinSelected() }
            head.addView(pin, lp(c.dp(44), MATCH))
            val trash = IconView(c, Icon.TRASH, if (selected.isEmpty()) th.sub else th.text, 18f)
            trash.setOnClickListener { askDelete() }
            head.addView(trash, lp(c.dp(44), MATCH))
            return
        }
        if (th.samsung) {
            val kbIcon = IconView(c, Icon.KEYBOARD, th.sub, 18f)
            kbIcon.setOnClickListener { onAbc() }
            head.addView(kbIcon, lp(c.dp(46), MATCH))
            val bar = View(c)
            bar.setBackgroundColor(th.sub)
            head.addView(bar, lp(c.dp(1), c.dp(18)))
            head.addView(c.tv("  " + c.tr("Bộ nhớ tạm", "Clipboard"), 16f, th.text), lp(0, WRAP, 1f))
            val pinBtn = IconView(c, Icon.PIN, if (pinnedOnly) th.select else th.text, 18f)
            pinBtn.setOnClickListener {
                pinnedOnly = !pinnedOnly
                refresh()
            }
            head.addView(pinBtn, lp(c.dp(44), MATCH))
            val trash = IconView(c, Icon.TRASH, th.text, 18f)
            trash.setOnClickListener { startSelect(null) }
            head.addView(trash, lp(c.dp(44), MATCH))
        } else {
            val back = IconView(c, Icon.BACK, th.text, 18f)
            back.setOnClickListener { onAbc() }
            head.addView(back, lp(c.dp(44), MATCH))
            head.addView(c.tv(c.tr("Bộ nhớ tạm", "Clipboard"), 17f, th.text), lp(0, WRAP, 1f))
            val clear = c.tv(c.tr("Xóa", "Clear"), 14f, th.sub, true)
            clear.setPadding(c.dp(14), c.dp(8), c.dp(14), c.dp(8))
            clear.setOnClickListener { startSelect(null) }
            head.addView(clear)
        }
    }

    private fun label(t: String) {
        val v = context.tv(t, 12f, th.sub, true)
        v.setPadding(context.dp(6), context.dp(10), 0, context.dp(4))
        list.addView(v)
    }

    private fun kind(t: String): String? {
        if (ClipStore.isImg(t)) return context.tr("🖼 Hình ảnh", "🖼 Image")
        val s = t.trim()
        return when {
            Regex("^(https?://|www\\.)\\S+$").matches(s) -> context.tr("🔗 Đường link", "🔗 URL")
            Regex("^[\\w.+-]+@[\\w-]+\\.[\\w.]+$").matches(s) -> "✉ Email"
            Regex("^[+]?[0-9 ().-]{6,}$").matches(s) -> context.tr("☎ Số điện thoại", "☎ Phone")
            else -> null
        }
    }

    private fun grid(items: List<ClipItem>) {
        val cols = if (th.samsung) 3 else 2
        var row: LinearLayout? = null
        items.forEachIndexed { i, item ->
            if (i % cols == 0) {
                val r = LinearLayout(context)
                r.orientation = HORIZONTAL
                list.addView(r, lp(MATCH, WRAP))
                row = r
            }
            val h = if (th.samsung) context.dp(118) else WRAP
            row?.addView(card(item), lp(0, h, 1f).apply { setMargins(context.dp(3), context.dp(3), context.dp(3), context.dp(3)) })
        }
        val rem = items.size % cols
        if (rem != 0) repeat(cols - rem) { row?.addView(View(context), lp(0, 1, 1f)) }
    }

    private fun card(item: ClipItem): View {
        val box = LinearLayout(context)
        box.orientation = VERTICAL
        box.background = roundBg(if (th.samsung) th.clipCard else th.key, th.radius + context.dpf(2))
        box.setPadding(context.dp(10), context.dp(9), context.dp(10), context.dp(9))
        val k = kind(item.text)
        if (k != null || item.pin) {
            val top = context.tv((if (item.pin) "📌 " else "") + (k ?: ""), 11f, th.sub)
            box.addView(top)
        }
        val t: View = if (ClipStore.isImg(item.text)) {
            val iv = android.widget.ImageView(context)
            iv.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            iv.setImageBitmap(ClipStore.thumb(context, item.text))
            iv.clipToOutline = true
            iv.background = roundBg(th.bg, context.dpf(6))
            iv.layoutParams = lp(MATCH, if (th.samsung) MATCH else context.dp(90))
            iv
        } else {
            val tt = context.tv(if (item.secret && P.clipMask(context)) "••••••••" else item.text, 14f, th.text)
            tt.maxLines = if (th.samsung) 5 else 3
            tt.ellipsize = TextUtils.TruncateAt.END
            tt
        }
        val tlp = t.layoutParams
        if (selecting) {
            val r = LinearLayout(context)
            r.orientation = HORIZONTAL
            val dot = CheckDot(context, th)
            dot.on = item.text in selected
            r.addView(dot, lp(context.dp(20), context.dp(20)).apply { rightMargin = context.dp(4) })
            r.addView(t, lp(0, tlp?.height ?: WRAP, 1f))
            box.addView(r, 0)
        } else box.addView(t, tlp ?: lp(MATCH, WRAP))
        box.setOnClickListener {
            if (selecting) {
                if (!selected.remove(item.text)) selected.add(item.text)
                refresh()
            } else onPaste(item.text)
        }
        box.setOnLongClickListener {
            if (selecting) {
                if (!selected.remove(item.text)) selected.add(item.text)
                refresh()
            } else startSelect(item.text)
            true
        }
        return box
    }

    fun refresh() {
        val y = scroll.scrollY
        list.removeAllViews()
        val items = ClipStore.load(context)
        selected.retainAll(items.map { it.text }.toSet())
        if (items.isEmpty()) selecting = false
        visible = if (th.samsung && pinnedOnly) items.filter { it.pin } else items
        buildHead()
        scroll.post { scroll.scrollTo(0, y) }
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
        val pinned = items.filter { it.pin }
        val rest = items.filter { !it.pin }.sortedByDescending { it.time }
        if (th.samsung && pinnedOnly) {
            if (pinned.isEmpty()) {
                val t = context.tv(context.tr("Chưa ghim mục nào", "No pinned items"), 14f, th.sub)
                t.gravity = Gravity.CENTER
                t.setPadding(0, context.dp(30), 0, 0)
                list.addView(t, lp(MATCH, WRAP))
            } else grid(pinned)
            return
        }
        if (pinned.isNotEmpty()) {
            label(context.tr("ĐÃ GHIM", "PINNED"))
            grid(pinned)
        }
        val today = java.util.Calendar.getInstance()
        fun dayKey(t: Long): Int {
            val c = java.util.Calendar.getInstance()
            c.timeInMillis = t
            return c.get(java.util.Calendar.YEAR) * 1000 + c.get(java.util.Calendar.DAY_OF_YEAR)
        }
        val todayKey = dayKey(today.timeInMillis)
        val yest = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
        val yestKey = dayKey(yest.timeInMillis)
        val groups = LinkedHashMap<Int, MutableList<ClipItem>>()
        for (it in rest) groups.getOrPut(dayKey(it.time)) { mutableListOf() }.add(it)
        for ((k, g) in groups) {
            val title = when (k) {
                todayKey -> context.tr("HÔM NAY", "TODAY")
                yestKey -> context.tr("HÔM QUA", "YESTERDAY")
                else -> {
                    val c = java.util.Calendar.getInstance()
                    c.timeInMillis = g[0].time
                    val d = c.get(java.util.Calendar.DAY_OF_MONTH)
                    val m = c.get(java.util.Calendar.MONTH) + 1
                    val yy = c.get(java.util.Calendar.YEAR)
                    if (Lang.en(context)) "$m/$d/$yy" else "$d/$m/$yy"
                }
            }
            label(title)
            grid(g)
        }
        val hint = context.tv(
            if (selecting) context.tr("Chạm để chọn thêm hoặc bỏ chọn", "Tap to select or deselect")
            else context.tr("Nhấn giữ một mục để chọn, ghim hoặc xóa", "Long-press an item to select, pin or delete"), 12f, th.sub
        )
        hint.gravity = Gravity.CENTER
        hint.setPadding(0, context.dp(10), 0, context.dp(4))
        list.addView(hint, lp(MATCH, WRAP))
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
    private val clipRow = LinearLayout(c)
    private val clipText = c.tv("", 15f, th.text)
    private var composing = false
    var editMode = false
    private val barIcons = mutableListOf<View>()
    private val listenRow = LinearLayout(c)
    private val listenText = c.tv("", 15f, th.text)

    init {
        setBackgroundColor(th.bar)
        clipChip.visibility = View.GONE
        tools.orientation = LinearLayout.HORIZONTAL
        tools.gravity = Gravity.CENTER_VERTICAL
        clipChip.maxLines = 1
        clipChip.ellipsize = TextUtils.TruncateAt.END
        clipChip.background = roundBg(th.key, c.dpf(14))
        clipChip.setPadding(c.dp(12), c.dp(4), c.dp(12), c.dp(4))
        clipChip.gravity = Gravity.CENTER_VERTICAL
        clipChip.setOnClickListener { if (chipText.isNotEmpty()) onPick("\u0000clip:" + chipText) }
        val iconCol = if (th.samsung) th.sub else th.text
        fun icon(parent: LinearLayout, type: Int, act: String, weight: Boolean) {
            val v = IconView(c, type, iconCol, P.barIcon(c))
            v.tag = act
            barIcons.add(v)
            v.setOnClickListener { onAction(act) }
            v.setOnLongClickListener {
                if (editMode && act != "more") {
                    v.startDragAndDrop(
                        android.content.ClipData.newPlainText("gbtool", "bar:$act"),
                        View.DragShadowBuilder(v), null, 0
                    )
                } else {
                    onAction("more")
                }
                true
            }
            parent.addView(v, if (weight) lp(0, MATCH, 1f) else lp(c.dp(48), MATCH))
        }
        val items = Toolbar.get(c, th.samsung)
        if (th.samsung) {
            tools.setPadding(c.dp(4), 0, c.dp(4), 0)
            for (a in items) icon(tools, Toolbar.icon(a, true), a, true)
        } else {
            val toggle = IconView(c, Icon.BACK, th.text, 14f)
            toggle.background = roundBg(th.key, c.dpf(15))
            toggle.elevation = if (th.shadow) c.dpf(2) else 0f
            tools.addView(toggle, lp(c.dp(30), c.dp(30)).apply { setMargins(c.dp(6), 0, c.dp(4), 0) })
            val actions = LinearLayout(c)
            actions.orientation = LinearLayout.HORIZONTAL
            actions.gravity = Gravity.CENTER_VERTICAL
            for (a in items) icon(actions, Toolbar.icon(a, false), a, true)
            tools.addView(actions, lp(0, MATCH, 1f))
            val chipBox = LinearLayout(c)
            chipBox.gravity = Gravity.CENTER_VERTICAL
            chipBox.addView(clipChip, lp(0, c.dp(30), 1f).apply { setMargins(c.dp(4), 0, c.dp(8), 0) })
            chipBox.visibility = View.GONE
            tools.addView(chipBox, lp(0, MATCH, 1f))
            toggle.setOnClickListener {
                val open = actions.visibility == View.VISIBLE
                actions.visibility = if (open) View.GONE else View.VISIBLE
                chipBox.visibility = if (open) View.VISIBLE else View.GONE
                toggle.rotation = if (open) 180f else 0f
            }
        }
        addView(tools, LayoutParams(MATCH, MATCH))
        setOnDragListener { _, e ->
            when (e.action) {
                android.view.DragEvent.ACTION_DRAG_STARTED -> e.clipDescription?.label == "gbtool"
                android.view.DragEvent.ACTION_DRAG_ENTERED -> {
                    setBackgroundColor(th.pressed)
                    true
                }
                android.view.DragEvent.ACTION_DRAG_EXITED, android.view.DragEvent.ACTION_DRAG_ENDED -> {
                    setBackgroundColor(th.bar)
                    true
                }
                android.view.DragEvent.ACTION_DROP -> {
                    setBackgroundColor(th.bar)
                    val d = e.clipData?.getItemAt(0)?.text?.toString() ?: ""
                    val act = d.substringAfter(":")
                    if (act.isNotEmpty()) dropOnBar(act, e.x)
                    true
                }
                else -> true
            }
        }

        clipRow.orientation = LinearLayout.HORIZONTAL
        clipRow.gravity = Gravity.CENTER_VERTICAL
        val pill = LinearLayout(c)
        pill.orientation = LinearLayout.HORIZONTAL
        pill.gravity = Gravity.CENTER
        pill.background = roundBg(th.key, c.dpf(16))
        pill.setPadding(c.dp(12), 0, c.dp(14), 0)
        pill.addView(IconView(c, Icon.CLIP, th.text, 16f), lp(c.dp(24), c.dp(24)))
        clipText.maxLines = 1
        clipText.ellipsize = TextUtils.TruncateAt.END
        clipText.setPadding(c.dp(8), 0, 0, 0)
        pill.addView(clipText, lp(WRAP, WRAP, 0f))
        pill.setOnClickListener { if (chipText.isNotEmpty()) onPick("\u0000clip:" + chipText) }
        clipRow.addView(pill, lp(0, c.dp(34), 1f).apply { leftMargin = c.dp(10) })
        val close = c.tv("✕", 16f, th.sub)
        close.gravity = Gravity.CENTER
        close.setOnClickListener { onAction("clipdismiss") }
        clipRow.addView(close, lp(c.dp(44), MATCH))
        clipRow.visibility = View.GONE
        addView(clipRow, LayoutParams(MATCH, MATCH))

        listenRow.orientation = LinearLayout.HORIZONTAL
        listenRow.gravity = Gravity.CENTER_VERTICAL
        val micIc = IconView(c, Icon.MIC, th.select, 20f)
        listenRow.addView(micIc, lp(c.dp(46), MATCH))
        listenText.maxLines = 1
        listenText.ellipsize = TextUtils.TruncateAt.START
        listenRow.addView(listenText, lp(0, WRAP, 1f))
        val stop = c.tv(c.tr("Xong", "Done"), 14f, th.select, true)
        stop.gravity = Gravity.CENTER
        stop.setPadding(c.dp(14), 0, c.dp(14), 0)
        stop.setOnClickListener { onAction("micstop") }
        listenRow.addView(stop, lp(WRAP, MATCH))
        listenRow.visibility = View.GONE
        addView(listenRow, LayoutParams(MATCH, MATCH))

        sugg.orientation = LinearLayout.HORIZONTAL
        sugg.gravity = Gravity.CENTER_VERTICAL
        addView(sugg, LayoutParams(MATCH, MATCH))
        sugg.visibility = View.GONE
    }

    private fun dropOnBar(act: String, x: Float) {
        val me = IntArray(2)
        getLocationInWindow(me)
        var idx = 0
        for (v in barIcons) {
            val a = v.tag as? String ?: continue
            if (a == act) continue
            val loc = IntArray(2)
            v.getLocationInWindow(loc)
            val cx = loc[0] - me[0] + v.width / 2f
            if (cx < x) idx++
        }
        val l = Toolbar.get(context, th.samsung).toMutableList()
        l.remove(act)
        l.add(idx.coerceIn(0, l.size), act)
        Toolbar.save(context, th.samsung, l)
        onAction("tbchanged")
    }

    fun setLang(vi: Boolean) {}

    fun setClip(text: String?) {
        chipText = text ?: ""
        val one = chipText.replace('\n', ' ').trim()
        clipText.text = if (ClipStore.isImg(chipText)) context.tr("🖼 Hình ảnh vừa sao chép", "🖼 Copied image")
        else if (chipText.isNotEmpty() && P.clipMask(context) && ClipStore.isSecret(context, chipText)) "••••••••"
        else if (one.length > 40) one.take(40) + "…" else one
        refreshMode()
    }

    fun showListening(text: String?) {
        if (text == null) {
            listenRow.visibility = View.GONE
            refreshMode()
            return
        }
        listenText.text = text
        listenRow.visibility = View.VISIBLE
        tools.visibility = View.GONE
        clipRow.visibility = View.GONE
        sugg.visibility = View.GONE
    }

    private fun refreshMode() {
        if (composing || listenRow.visibility == View.VISIBLE) return
        val hasClip = chipText.isNotEmpty()
        clipRow.visibility = if (hasClip) View.VISIBLE else View.GONE
        tools.visibility = if (hasClip) View.GONE else View.VISIBLE
        sugg.visibility = View.GONE
    }

    fun showSuggestions(words: List<String>) {
        if (words.isEmpty()) {
            composing = false
            refreshMode()
            return
        }
        composing = true
        clipRow.visibility = View.GONE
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
            t.gravity = Gravity.CENTER
            t.maxLines = 2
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
