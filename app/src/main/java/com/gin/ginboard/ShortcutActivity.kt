package com.gin.ginboard

import android.os.Bundle
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class ShortcutActivity : AppCompatActivity() {
    private val pal by lazy { Palette.of(this) }
    private var accent = ACCENTS[0]
    private lateinit var list: LinearLayout

    private fun load(): LinkedHashMap<String, String> = LinkedHashMap(Shortcuts.parse(P.s(this, "shortcuts", "")))

    private fun store(m: Map<String, String>) {
        P.putRaw(this, "shortcuts", Shortcuts.serialize(m))
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        accent = ACCENTS[P.accent(this)]
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(pal.bg)
        root.setPadding(dp(14), dp(8), dp(14), dp(16))
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        val back = tv("‹", 34f, pal.text)
        back.setPadding(dp(6), 0, dp(14), dp(4))
        back.setOnClickListener { finish() }
        top.addView(back)
        top.addView(tv(tr("Danh sách gõ tắt", "Text shortcuts"), 24f, pal.text), lp(0, WRAP, 1f))
        val add = centerText(tr("+ Thêm", "+ Add"), 15f, 0xFFFFFFFF.toInt())
        add.background = roundBg(accent, dpf(18))
        add.setPadding(dp(14), 0, dp(14), 0)
        add.setOnClickListener { edit(null, "") }
        top.addView(add, lp(WRAP, dp(36)))
        root.addView(top, lp(MATCH, dp(60)))
        val sc = ScrollView(this)
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        sc.addView(list, lp(MATCH, WRAP))
        root.addView(sc, lp(MATCH, 0, 1f))
        setContentView(root)
        systemBars(pal)
        render()
    }

    private fun render() {
        list.removeAllViews()
        val m = load()
        if (m.isEmpty()) {
            list.addView(tv(tr("Chưa có mục nào. Bấm \"+ Thêm\" để tạo, vd: ko → không", "No shortcuts yet. Tap \"+ Add\", e.g. ko → không"), 14f, pal.sub).apply {
                setPadding(dp(8), dp(20), dp(8), 0)
            })
            return
        }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.background = roundBg(pal.card, dpf(18))
        var first = true
        for ((k, v) in m) {
            if (!first) box.addView(android.view.View(this).apply { setBackgroundColor(pal.field) }, lp(MATCH, 1))
            first = false
            val row = LinearLayout(this)
            row.orientation = LinearLayout.VERTICAL
            row.setPadding(dp(16), dp(12), dp(16), dp(12))
            row.addView(tv(k, 16f, pal.text, true))
            row.addView(tv(v.replace("\n", " ⏎ "), 14f, pal.sub).apply { maxLines = 2 })
            row.setOnClickListener { edit(k, v) }
            box.addView(row, lp(MATCH, WRAP))
        }
        list.addView(box, lp(MATCH, WRAP))
    }

    private fun edit(oldKey: String?, oldVal: String) {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(8), dp(20), 0)
        val ek = EditText(this).apply {
            hint = tr("Từ gõ tắt (vd: ko)", "Shortcut (e.g. brb)")
            setSingleLine()
            setText(oldKey ?: "")
        }
        val ev = EditText(this).apply {
            hint = tr("Thay bằng (vd: không)", "Expands to")
            setText(oldVal)
        }
        col.addView(ek, lp(MATCH, WRAP))
        col.addView(ev, lp(MATCH, WRAP))
        val b = AlertDialog.Builder(this)
            .setTitle(if (oldKey == null) tr("Thêm gõ tắt", "Add shortcut") else tr("Sửa gõ tắt", "Edit shortcut"))
            .setView(col)
            .setPositiveButton(tr("Lưu", "Save"), null)
            .setNegativeButton(tr("Hủy", "Cancel"), null)
        if (oldKey != null) b.setNeutralButton(tr("Xóa", "Delete")) { _, _ ->
            val m = load()
            m.remove(oldKey)
            store(m)
        }
        val dlg = b.show()
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val k = ek.text.toString().trim()
            val v = ev.text.toString()
            if (k.isEmpty() || v.isEmpty()) {
                toast(tr("Cần nhập cả hai ô", "Fill in both fields"))
                return@setOnClickListener
            }
            val m = load()
            val exists = m.keys.firstOrNull { it.equals(k, true) && it != oldKey }
            if (exists != null && ek.tag != k) {
                ek.tag = k
                toast(tr("\"$exists\" đã có. Bấm Lưu lần nữa để thay.", "\"$exists\" exists. Tap Save again to replace it."))
                return@setOnClickListener
            }
            val out = LinkedHashMap<String, String>()
            for ((kk, vv) in m) {
                if (kk == oldKey) out[k] = v
                else if (!kk.equals(k, true)) out[kk] = vv
            }
            if (!out.containsKey(k)) out[k] = v
            store(out)
            dlg.dismiss()
        }
    }
}
