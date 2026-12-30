package com.gin.ginboard

import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ToolbarActivity : AppCompatActivity() {
    private val pal by lazy { Palette.of(this) }
    private val bg get() = pal.bg
    private val card get() = pal.card
    private val text get() = pal.text
    private val sub get() = pal.sub
    private var accent = ACCENTS[0]
    private var samsung = true
    private lateinit var list: LinearLayout
    private lateinit var tab1: TextView
    private lateinit var tab2: TextView
    private lateinit var preview: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        accent = ACCENTS[P.accent(this)]
        samsung = P.style(this) == "samsung"
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bg)
        root.setPadding(dp(14), dp(8), dp(14), dp(16))

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        val back = tv("‹", 34f, text)
        back.setPadding(dp(6), 0, dp(14), dp(4))
        back.setOnClickListener { finish() }
        top.addView(back)
        top.addView(tv(tr("Thanh công cụ", "Toolbar"), 24f, text))
        root.addView(top, lp(MATCH, dp(60)))

        val tabs = LinearLayout(this)
        tabs.orientation = LinearLayout.HORIZONTAL
        tabs.background = roundBg(card, dpf(22))
        tabs.setPadding(dp(4), dp(4), dp(4), dp(4))
        tab1 = centerText(tr("Phong cách 1", "Style 1"), 15f, text)
        tab2 = centerText(tr("Phong cách 2", "Style 2"), 15f, text)
        tab1.setOnClickListener {
            samsung = true
            render()
        }
        tab2.setOnClickListener {
            samsung = false
            render()
        }
        tabs.addView(tab1, lp(0, dp(38), 1f))
        tabs.addView(tab2, lp(0, dp(38), 1f))
        root.addView(tabs, lp(MATCH, WRAP))

        root.addView(tv(tr("Xem trước", "Preview"), 13f, sub).apply { setPadding(dp(8), dp(14), 0, dp(6)) })
        preview = LinearLayout(this)
        preview.orientation = LinearLayout.HORIZONTAL
        preview.gravity = Gravity.CENTER_VERTICAL
        preview.background = roundBg(pal.field, dpf(12))
        root.addView(preview, lp(MATCH, dp(48)))

        root.addView(
            tv(
                tr(
                    "Bật/tắt từng nút, dùng ▲ ▼ để đổi thứ tự. Trên bàn phím, nhấn giữ một nút của thanh công cụ để mở bảng công cụ rồi kéo thả.",
                    "Toggle buttons and reorder with ▲ ▼. On the keyboard, long-press a toolbar button to open the tools panel, then drag and drop."
                ), 13f, sub
            ).apply { setPadding(dp(8), dp(12), dp(8), dp(6)) }
        )
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        list.background = roundBg(card, dpf(22))
        list.setPadding(dp(16), dp(4), dp(8), dp(4))
        val sc = ScrollView(this)
        sc.addView(list)
        root.addView(sc, lp(MATCH, 0, 1f))

        val reset = centerText(tr("Khôi phục mặc định", "Reset to default"), 15f, accent)
        reset.setPadding(0, dp(14), 0, dp(4))
        reset.setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(tr("Khôi phục thanh công cụ mặc định?", "Reset the toolbar to default?"))
                .setPositiveButton(tr("Khôi phục", "Reset")) { _, _ ->
                    Toolbar.reset(this, samsung)
                    render()
                }
                .setNegativeButton(tr("Hủy", "Cancel"), null)
                .show()
        }
        root.addView(reset, lp(MATCH, WRAP))
        setContentView(root)
        systemBars(pal)
        render()
    }

    private fun current(): MutableList<String> = Toolbar.get(this, samsung).toMutableList()

    private fun save(l: List<String>) {
        Toolbar.save(this, samsung, l)
        render()
    }

    private fun render() {
        tab1.background = if (samsung) roundBg(accent, dpf(19)) else null
        tab2.background = if (!samsung) roundBg(accent, dpf(19)) else null
        val active = P.style(this) == "samsung"
        val using = tr(" · đang dùng", " · in use")
        tab1.text = tr("Phong cách 1", "Style 1") + if (active) using else ""
        tab2.text = tr("Phong cách 2", "Style 2") + if (!active) using else ""
        val on = current()
        preview.removeAllViews()
        if (on.isEmpty()) {
            preview.addView(tv(tr("  (không có nút nào)", "  (no buttons)"), 13f, sub))
        }
        for (a in on) {
            val v = IconView(this, Toolbar.icon(a, samsung), text, 18f)
            preview.addView(v, lp(0, MATCH, 1f))
        }
        list.removeAllViews()
        val ordered = on + Toolbar.ALL.filter { it !in on }
        ordered.forEachIndexed { idx, a ->
            val enabled = a in on
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            r.gravity = Gravity.CENTER_VERTICAL
            r.setPadding(0, dp(6), 0, dp(6))
            val sw = makeSwitch(accent)
            sw.isChecked = enabled
            sw.setOnCheckedChangeListener { _, checked ->
                val l = current()
                if (checked && a !in l) l.add(a)
                if (!checked) l.remove(a)
                save(l)
            }
            r.addView(sw)
            r.addView(IconView(this, Toolbar.icon(a, samsung), if (enabled) text else sub, 18f), lp(dp(40), dp(36)))
            r.addView(tv(Toolbar.name(this, a), 15f, if (enabled) text else sub), lp(0, WRAP, 1f))
            if (enabled) {
                val up = centerText("▲", 14f, if (idx > 0) text else pal.dim)
                up.setOnClickListener {
                    val l = current()
                    val i = l.indexOf(a)
                    if (i > 0) {
                        l.removeAt(i)
                        l.add(i - 1, a)
                        save(l)
                    }
                }
                val down = centerText("▼", 14f, if (idx < on.size - 1) text else pal.dim)
                down.setOnClickListener {
                    val l = current()
                    val i = l.indexOf(a)
                    if (i >= 0 && i < l.size - 1) {
                        l.removeAt(i)
                        l.add(i + 1, a)
                        save(l)
                    }
                }
                r.addView(up, lp(dp(40), dp(40)))
                r.addView(down, lp(dp(40), dp(40)))
            }
            list.addView(r, lp(MATCH, WRAP))
        }
    }
}
