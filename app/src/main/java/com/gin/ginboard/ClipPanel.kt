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
        ClipStore.setPin(context, selected.toSet(), pinAll)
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
        val masked = item.secret && P.clipMask(context)
        val k = if (masked) null else kind(item.text)
        if (k != null || item.pin) {
            val top = context.tv((if (item.pin) "📌 " else "") + (k ?: ""), 11f, th.sub)
            box.addView(top)
        }
        val t: View = if (ClipStore.isImg(item.text) && !masked) {
            val iv = android.widget.ImageView(context)
            iv.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            iv.setImageBitmap(ClipStore.thumb(context, item.text))
            iv.clipToOutline = true
            iv.background = roundBg(th.bg, context.dpf(6))
            iv.layoutParams = lp(MATCH, if (th.samsung) MATCH else context.dp(90))
            iv
        } else {
            val tt = context.tv(if (masked) (if (ClipStore.isImg(item.text)) "🖼 ••••••••" else "••••••••") else if (item.text.length > 300) item.text.take(300) + "…" else item.text, 14f, th.text)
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
            if (confirm.visibility == VISIBLE) return@setOnClickListener
            if (selecting) {
                if (!selected.remove(item.text)) selected.add(item.text)
                refresh()
            } else onPaste(item.text)
        }
        box.setOnLongClickListener {
            if (confirm.visibility == VISIBLE) return@setOnLongClickListener true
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
