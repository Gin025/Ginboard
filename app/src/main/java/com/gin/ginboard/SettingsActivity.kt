package com.gin.ginboard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {
    private val refreshers = mutableListOf<() -> Unit>()
    private lateinit var body: LinearLayout
    private val bg = 0xFF000000.toInt()
    private val card = 0xFF1E1E1E.toInt()
    private val text = 0xFFF2F2F2.toInt()
    private val sub = 0xFF9A9AA0.toInt()
    private val green = 0xFF34C759.toInt()
    private val red = 0xFFF0524A.toInt()
    private var accent = ACCENTS[0]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        accent = ACCENTS[P.accent(this)]
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bg)
        body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(14), dp(8), dp(14), dp(28))
        val sc = ScrollView(this)
        sc.addView(body)
        root.addView(sc, lp(MATCH, 0, 1f))
        setContentView(root)
        darkBars(bg)
        build()
        if (intent.getBooleanExtra("askMic", false) &&
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 7)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                toast(tr("Đã cho phép micro. Quay lại và bấm 🎤 trên bàn phím.", "Microphone allowed. Go back and tap 🎤."))
                finish()
            } else {
                toast(tr("Chưa cho phép micro", "Microphone not allowed"))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshers.forEach { it() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshers.forEach { it() }
    }

    private fun enabled(): Boolean {
        val imm = getSystemService(InputMethodManager::class.java) ?: return false
        return imm.enabledInputMethodList.any { it.packageName == packageName }
    }

    private fun current(): Boolean {
        val id = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: return false
        return id.startsWith("$packageName/")
    }

    private fun build() {
        body.addView(tv("Ginboard", 32f, text, true).apply { setPadding(dp(10), dp(28), dp(10), 0) })
        body.addView(
            tv(tr("Bàn phím tiếng Việt Telex / VNI", "Vietnamese keyboard · Telex / VNI"), 15f, sub).apply {
                setPadding(dp(10), dp(4), dp(10), dp(8))
            }
        )

        val start = section(tr("Bắt đầu", "Get started"))
        status(start, tr("1. Bật Ginboard", "1. Enable Ginboard"), tr("Bật Ginboard trong danh sách bàn phím", "Turn on Ginboard in the keyboard list"), { enabled() }) {
            open(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        status(start, tr("2. Chọn Ginboard", "2. Select Ginboard"), tr("Đặt Ginboard làm bàn phím đang dùng", "Make Ginboard the current keyboard"), { current() }) {
            getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
        }
        status(start, tr("3. Micro (tùy chọn)", "3. Microphone (optional)"), tr("Cho phép để dùng nút 🎤 nhập bằng giọng nói", "Allow to use 🎤 voice input"), {
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 7)
        }
        val test = EditText(this)
        test.hint = tr("Gõ thử ở đây…", "Try typing here…")
        test.setTextColor(text)
        test.setHintTextColor(sub)
        test.background = roundBg(0xFF2C2C2E.toInt(), dpf(12))
        test.setPadding(dp(14), dp(12), dp(14), dp(12))
        start.addView(test, lp(MATCH, WRAP).apply { setMargins(0, dp(8), 0, dp(6)) })

        val typing = section(tr("Nhập thông minh", "Smart typing"))
        choice(typing, tr("Kiểu gõ", "Input method"), arrayOf("Telex", "VNI"), arrayOf("telex", "vni"), "mode", "telex")
        choice(
            typing, tr("Đặt dấu", "Tone placement"),
            arrayOf(tr("Kiểu cũ: hòa, thủy, khỏe", "Classic: hòa, thủy, khỏe"), tr("Kiểu mới: hoà, thuỷ, khoẻ", "Modern: hoà, thuỷ, khoẻ")),
            arrayOf("old", "new"), "toneStyle", "old"
        ) { P.put(this, "modern", it == "new") }
        toggle(typing, tr("Gợi ý từ", "Word suggestions"), tr("Hiện từ gợi ý trên thanh công cụ", "Show suggestions in the toolbar"), "suggest", true)
        toggle(
            typing, tr("Gạch chân chữ đang gõ", "Underline word being typed"),
            tr("Tắt để gõ ổn định hơn trên Chrome và trang web", "Turn off for steadier typing in Chrome and web pages"), "underline", false
        )
        toggle(
            typing, tr("Trả lại phím gốc khi gõ sai từ", "Restore keys for invalid words"),
            tr("Bật: gõ google không thành gôgle. Tắt: giữ dấu như Unikey", "On: google stays as typed. Off: keep marks like Unikey"), "strict", false
        )
        toggle(typing, tr("Tự viết hoa đầu câu", "Auto-capitalize"), null, "autoCap", true)
        toggle(typing, tr("Nhấn cách 2 lần để thêm dấu chấm", "Double-space for period"), null, "dblSpace", true)

        val look = section(tr("Kiểu và bố cục", "Style and layout"))
        toggle(look, tr("Thanh công cụ bàn phím", "Keyboard toolbar"), tr("Emoji, clipboard, sửa văn bản, cài đặt", "Emoji, clipboard, text editing, settings"), "toolbar", true)
        choice(
            look, tr("Cỡ thanh công cụ", "Toolbar size"),
            arrayOf(tr("Nhỏ", "Small"), tr("Vừa", "Medium"), tr("Lớn", "Large")), arrayOf("s", "m", "l"), "barSize", "m"
        )
        link(look, tr("Tùy chỉnh thanh công cụ", "Customize toolbar"), { tr("Chọn nút và sắp xếp thứ tự", "Choose and reorder buttons") }) {
            startActivity(Intent(this, ToolbarActivity::class.java))
        }
        toggle(look, tr("Bàn phím tương phản cao", "High contrast keyboard"), tr("Nền đen, chữ vàng, viền phím trắng", "Black keys, yellow text, white borders"), "contrast", false)
        choice(
            look, tr("Phong cách", "Style"),
            arrayOf(tr("Phong cách 1", "Style 1"), tr("Phong cách 2", "Style 2")),
            arrayOf("samsung", "floris"), "style", P.style(this)
        )
        choice(
            look, tr("Chế độ màu", "Color mode"),
            arrayOf(tr("Tối", "Dark"), tr("Sáng", "Light"), tr("Theo máy", "Follow system")),
            arrayOf("dark", "light", "system"), "colorMode", P.colorMode(this)
        )
        val colorNames = if (Lang.en(this)) arrayOf("Green", "Blue", "Purple", "Orange", "Pink", "Teal")
        else arrayOf("Xanh lá", "Xanh dương", "Tím", "Cam", "Hồng", "Xanh ngọc")
        choice(look, tr("Màu nhấn", "Accent color"), colorNames, arrayOf("0", "1", "2", "3", "4", "5"), "accentS", "0") {
            P.put(this, "accent", it.toInt())
            recreate()
        }
        choice(
            look, tr("Chế độ", "Mode"),
            arrayOf(tr("Bàn phím chuẩn", "Standard"), tr("Một tay – bên trái", "One-handed – left"), tr("Một tay – bên phải", "One-handed – right")),
            arrayOf("off", "left", "right"), "oneHand", "off"
        )
        slider(look, tr("Chiều cao bàn phím", "Keyboard height"), 70, 150, "heightPct", 100, "%")
        choice(
            look, tr("Cỡ font", "Font size"),
            arrayOf(tr("Nhỏ", "Small"), tr("Vừa", "Medium"), tr("Lớn", "Large")), arrayOf("s", "m", "l"), "fontSize", "m"
        )

        val layout = section(tr("Bố cục", "Layout"))
        toggle(layout, tr("Hàng số", "Number row"), null, "numRow", true)
        toggle(layout, tr("Ký tự phụ trên phím", "Alternative characters"), tr("Ký hiệu nhỏ ở góc phím, nhấn giữ để nhập", "Small symbols on keys, long-press to type"), "hints", true)
        toggle(layout, tr("Phím emoji ở hàng dưới", "Emoji key in bottom row"), tr("Chỉ với phong cách 2", "Style 2 only"), "emojiKey", true)

        val keys = section(tr("Trình bày phím", "Key style"))
        choice(
            keys, tr("Bo góc phím", "Key corners"),
            arrayOf(tr("Theo phong cách", "Match style"), tr("Vuông", "Square"), tr("Vừa", "Medium"), tr("Tròn", "Round")),
            arrayOf("auto", "s", "m", "l"), "radius", "auto"
        )
        choice(
            keys, tr("Khoảng cách giữa các phím", "Key spacing"),
            arrayOf(tr("Theo phong cách", "Match style"), tr("Hẹp", "Narrow"), tr("Vừa", "Medium"), tr("Rộng", "Wide")),
            arrayOf("auto", "s", "m", "l"), "gap", "auto"
        )
        toggle(keys, tr("Hiện nền phím (phong cách 1)", "Key backgrounds (style 1)"), tr("Tắt để phím chỉ có chữ, không có ô", "Off: labels only, no key boxes"), "keyBoxes1", true)
        toggle(keys, tr("Bóng đổ dưới phím", "Key shadow"), tr("Chỉ với phong cách 2", "Style 2 only"), "shadow", true)

        val fb = section(tr("Vuốt, chạm và phản hồi", "Swipe, touch and feedback"))
        choice(
            fb, tr("Rung", "Vibration"),
            arrayOf(tr("Tắt", "Off"), tr("Nhẹ", "Light"), tr("Vừa", "Medium"), tr("Mạnh", "Strong")),
            arrayOf("off", "light", "medium", "strong"), "vibrate", "light"
        )
        toggle(fb, tr("Âm thanh khi gõ", "Key sound"), null, "sound", false)
        toggle(fb, tr("Phóng to phím khi bấm", "Key popup on press"), null, "preview", true)
        choice(
            fb, tr("Vuốt trên phím cách", "Swipe on space bar"),
            arrayOf(tr("Di chuyển con trỏ", "Move cursor"), tr("Đổi ngôn ngữ", "Switch language"), tr("Tắt", "Off")),
            arrayOf("cursor", "lang", "off"), "spaceSwipe", P.spaceSwipe(this)
        )
        toggle(fb, tr("Nhấn giữ phím cách để đổi ngôn ngữ", "Long-press space to switch language"), tr("Tắt để không lỡ tay đổi sang tiếng Anh", "Turn off to avoid switching by accident"), "spaceLong", true)

        val cb = section(tr("Bộ nhớ tạm (clipboard)", "Clipboard"))
        toggle(cb, tr("Lưu lịch sử sao chép", "Keep clipboard history"), null, "clipOn", true)
        toggle(
            cb, tr("Lưu cả mật khẩu, mục nhạy cảm", "Keep passwords and sensitive items"),
            tr("Mật khẩu chép từ app quản lý mật khẩu, mã OTP...", "Passwords from password managers, OTP codes..."), "clipSecret", false
        )
        toggle(
            cb, tr("Che mục nhạy cảm", "Hide sensitive items"),
            tr("Hiện dạng ••••••••, chạm vẫn dán đúng", "Shown as ••••••••, tap still pastes it"), "clipMask", true
        )
        link(cb, tr("Xóa mục nhạy cảm", "Clear sensitive items"), { tr("Mật khẩu, mã OTP đã lưu, kể cả mục đã ghim", "Saved passwords and codes, including pinned") }) {
            AlertDialog.Builder(this)
                .setMessage(tr("Xóa tất cả mục nhạy cảm trong bộ nhớ tạm?", "Clear all sensitive clipboard items?"))
                .setPositiveButton(tr("Xóa", "Clear")) { _, _ ->
                    val n = ClipStore.clearSecret(this)
                    toast(tr("Đã xóa $n mục", "Cleared $n items"))
                }
                .setNegativeButton(tr("Hủy", "Cancel"), null)
                .show()
        }
        link(cb, tr("Xóa toàn bộ lịch sử", "Clear all history"), { tr("Kể cả mục đã ghim", "Including pinned items") }) {
            AlertDialog.Builder(this)
                .setMessage(tr("Xóa toàn bộ lịch sử clipboard?", "Clear all clipboard history?"))
                .setPositiveButton(tr("Xóa", "Clear")) { _, _ ->
                    ClipStore.clearAll(this)
                    toast(tr("Đã xóa", "Cleared"))
                }
                .setNegativeButton(tr("Hủy", "Cancel"), null)
                .show()
        }

        val other = section(tr("Khác", "Other"))
        choice(
            other, tr("Ngôn ngữ ứng dụng", "App language"),
            arrayOf(tr("Tự động (theo máy)", "Automatic"), "Tiếng Việt", "English"), arrayOf("auto", "vi", "en"), "uiLang", "auto"
        ) { recreate() }
        val ver = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
        link(other, tr("Khôi phục cài đặt mặc định", "Reset to default settings"), { tr("Giữ lại lịch sử clipboard và emoji gần đây", "Clipboard and recent emoji are kept") }) {
            AlertDialog.Builder(this)
                .setMessage(tr("Đưa mọi cài đặt về mặc định?", "Reset all settings to default?"))
                .setPositiveButton(tr("Khôi phục", "Reset")) { _, _ ->
                    P.reset(this)
                    recreate()
                }
                .setNegativeButton(tr("Hủy", "Cancel"), null)
                .show()
        }
        link(other, tr("Phiên bản", "Version"), { ver }) {}
        link(other, tr("Kiểm tra bản mới", "Check for updates"), { tr("Mở trang tải bản mới nhất", "Open the latest release page") }) {
            open(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Gin025/Ginboard/releases/latest")))
        }
    }

    private fun open(i: Intent) {
        try {
            startActivity(i)
        } catch (e: Exception) {
            toast(tr("Không mở được", "Could not open"))
        }
    }

    private fun section(title: String): LinearLayout {
        body.addView(tv(title, 14f, accent, true).apply { setPadding(dp(10), dp(20), dp(10), dp(8)) })
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = roundBg(card, dpf(24))
        c.setPadding(dp(20), dp(6), dp(14), dp(6))
        body.addView(c, lp(MATCH, WRAP))
        return c
    }

    private fun baseRow(parent: LinearLayout, title: String): Triple<LinearLayout, TextView, LinearLayout> {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(0, dp(12), 0, dp(12))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(tv(title, 17f, text))
        val s = tv("", 13f, accent)
        col.addView(s)
        r.addView(col, lp(0, WRAP, 1f))
        parent.addView(r, lp(MATCH, WRAP))
        return Triple(r, s, col)
    }

    private fun toggle(parent: LinearLayout, title: String, desc: String?, key: String, def: Boolean) {
        val (r, s, _) = baseRow(parent, title)
        if (desc == null) s.visibility = android.view.View.GONE else {
            s.text = desc
            s.setTextColor(sub)
        }
        val sw = makeSwitch(accent)
        sw.isChecked = P.b(this, key, def)
        sw.setOnCheckedChangeListener { _, on -> P.put(this, key, on) }
        r.addView(sw)
        r.setOnClickListener { sw.toggle() }
    }

    private fun choice(
        parent: LinearLayout, title: String, names: Array<String>, values: Array<String>,
        key: String, def: String, after: ((String) -> Unit)? = null
    ) {
        val (r, s, _) = baseRow(parent, title)
        val cur = { values.indexOf(P.s(this, key, def)).coerceAtLeast(0) }
        val upd = { s.text = names[cur()] }
        upd()
        refreshers.add(upd)
        r.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(names, cur()) { d, w ->
                    d.dismiss()
                    P.put(this, key, values[w])
                    upd()
                    after?.invoke(values[w])
                }
                .setNegativeButton(tr("Hủy", "Cancel"), null)
                .show()
        }
    }

    private fun slider(parent: LinearLayout, title: String, min: Int, max: Int, key: String, def: Int, unit: String) {
        val (r, s, col) = baseRow(parent, title)
        r.orientation = LinearLayout.VERTICAL
        r.gravity = Gravity.START
        val sk = android.widget.SeekBar(this)
        sk.max = max - min
        sk.progress = P.i(this, key, def).coerceIn(min, max) - min
        s.text = (sk.progress + min).toString() + unit
        sk.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                s.text = (p + min).toString() + unit
            }

            override fun onStartTrackingTouch(b: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(b: android.widget.SeekBar?) {
                P.put(this@SettingsActivity, key, (b?.progress ?: 0) + min)
            }
        })
        r.addView(sk, lp(MATCH, WRAP).apply { topMargin = dp(6) })
        col.layoutParams = lp(MATCH, WRAP)
    }

    private fun link(parent: LinearLayout, title: String, subText: () -> String, onClick: () -> Unit) {
        val (r, s, _) = baseRow(parent, title)
        val upd = { s.text = subText() }
        upd()
        refreshers.add(upd)
        r.setOnClickListener { onClick() }
    }

    private fun status(parent: LinearLayout, title: String, desc: String, ok: () -> Boolean, onClick: () -> Unit) {
        val (r, s, col) = baseRow(parent, title)
        col.addView(tv(desc, 12f, sub))
        val upd = {
            if (ok()) {
                s.text = tr("✓ Đã xong", "✓ Done")
                s.setTextColor(green)
            } else {
                s.text = tr("✗ Chưa xong – bấm để làm", "✗ Not yet – tap to do it")
                s.setTextColor(red)
            }
        }
        upd()
        refreshers.add(upd)
        r.setOnClickListener { onClick() }
    }
}
