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

class Smartbar(
    c: Context,
    private val th: Theme,
    private val onAction: (String) -> Unit,
    private val onPick: (String) -> Unit
) : FrameLayout(c) {
    private val tools = LinearLayout(c)
    var toolsOff = false
        set(v) {
            field = v
            refreshMode()
        }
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

    var barBg = th.bar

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
                    setBackgroundColor(barBg)
                    true
                }
                android.view.DragEvent.ACTION_DROP -> {
                    setBackgroundColor(barBg)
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
        tools.visibility = if (hasClip || toolsOff) View.GONE else View.VISIBLE
        sugg.visibility = View.GONE
    }

    fun showSuggestions(words: List<String>) {
        if (listenRow.visibility == View.VISIBLE) return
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
