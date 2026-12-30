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
    private class Item(val title: String, val shown: () -> Boolean = { true }, val build: (LinearLayout) -> Unit)
    private class Part(val title: String, val items: List<Item>)
    private class Group(val title: String, val icon: Int, val parts: List<Part>)

    private val opens = setOf("mode", "autoFix", "shortcut", "learnWords", "nextWord", "style", "bgImg", "toolbar", "clipOn", "clipSecret")
    private lateinit var scroll: ScrollView

    private val refreshers = mutableListOf<() -> Unit>()
    private var page: Group? = null
    private var pageAt = -1
    private var goTo = -1
    private var searching = false
    private var query = ""
    private lateinit var body: LinearLayout
    private val pal by lazy { Palette.of(this) }
    private val bg get() = pal.bg
    private val card get() = pal.card
    private val text get() = pal.text
    private val sub get() = pal.sub
    private val green = 0xFF34C759.toInt()
    private val red = 0xFFF0524A.toInt()
    private var accent = ACCENTS[0]
    private val pickBg = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) Thread {
            val ok = KbBg.save(this, uri)
            runOnUiThread {
                if (ok) {
                    P.put(this, "bgImgT", System.currentTimeMillis())
                    refreshers.forEach { it() }
                    toast(if (P.b(this, "bgImg", false)) tr("Đã đặt ảnh nền", "Background set")
                    else tr("Đã chọn ảnh. Bật \"Ảnh nền bàn phím\" để hiện", "Picture saved. Turn on \"Keyboard background image\" to show it"))
                } else toast(tr("Không đọc được ảnh này", "Couldn't read this picture"))
            }
        }.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        accent = ACCENTS[P.accent(this)]
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bg)
        body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(14), dp(8), dp(14), dp(28))
        scroll = ScrollView(this)
        scroll.addView(body)
        body.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (goTo >= 0) scroll.scrollTo(0, goTo)
            goTo = -1
        }
        root.addView(scroll, lp(MATCH, 0, 1f))
        setContentView(root)
        systemBars(pal)
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (page != null || searching) showHome() else finish()
            }
        })
        showHome()
        val at = savedInstanceState?.getInt("page", -1) ?: -1
        groups().getOrNull(at)?.let {
            showGroup(it, at)
            goTo = savedInstanceState?.getInt("scroll") ?: 0
        }
        if (savedInstanceState == null) handleMicIntent(intent)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("page", pageAt)
        out.putInt("scroll", scroll.scrollY)
    }

    private fun changed(key: String) {
        val g = page ?: return
        if (key !in opens) return
        val y = scroll.scrollY
        showGroup(g, pageAt)
        goTo = y
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleMicIntent(intent)
    }

    private var micFromKeyboard = false

    private fun handleMicIntent(i: Intent?) {
        if (i?.getBooleanExtra("askMic", false) != true) return
        i.removeExtra("askMic")
        micFromKeyboard = true
        askMic()
    }

    private fun micGranted() =
        checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun askMic() {
        if (micGranted()) return
        val asked = P.b(this, "micAsked", false)
        if (asked && !shouldShowRequestPermissionRationale(android.Manifest.permission.RECORD_AUDIO)) {
            toast(tr("Micro đang bị chặn. Bật quyền Micro cho Ginboard trong phần Quyền.", "Microphone is blocked. Allow it for Ginboard under Permissions."))
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", packageName, null)))
            return
        }
        P.putRaw(this, "micAsked", true)
        requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 7)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                if (micFromKeyboard) {
                    toast(tr("Đã cho phép micro. Quay lại và bấm 🎤 trên bàn phím.", "Microphone allowed. Go back and tap 🎤."))
                    finish()
                } else toast(tr("Đã cho phép micro", "Microphone allowed"))
                micFromKeyboard = false
            } else {
                toast(tr("Chưa cho phép micro", "Microphone not allowed"))
                micFromKeyboard = false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshers.forEach { it() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        if (page == null && !searching && steps() != homeState) showHome() else refreshers.forEach { it() }
    }

    private fun enabled(): Boolean {
        val imm = getSystemService(InputMethodManager::class.java) ?: return false
        return imm.enabledInputMethodList.any { it.packageName == packageName }
    }

    private fun current(): Boolean {
        val id = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: return false
        return id.startsWith("$packageName/")
    }

    private fun homeTop() {
        body.addView(tv("Ginboard", 32f, text, true).apply { setPadding(dp(10), dp(28), dp(10), 0) })
        body.addView(
            tv(tr("Bàn phím tiếng Việt Telex / VNI", "Vietnamese keyboard · Telex / VNI"), 15f, sub).apply {
                setPadding(dp(10), dp(4), dp(10), dp(8))
            }
        )

        homeState = steps()
        if (homeState.any { !it }) setup()
        val test = EditText(this)
        test.hint = tr("Gõ thử ở đây…", "Try typing here…")
        test.setTextColor(text)
        test.setHintTextColor(sub)
        test.background = roundBg(pal.field, dpf(12))
        test.setPadding(dp(14), dp(12), dp(14), dp(12))
        card().addView(test, lp(MATCH, WRAP).apply { setMargins(0, dp(8), dp(6), dp(8)) })
    }

    private var homeState: List<Boolean> = emptyList()

    private fun steps() = listOf(enabled() && current(), micGranted())

    private fun setup() {
        val start = section(tr("Bắt đầu", "Get started"))
        if (!homeState[0]) status(start, tr("1. Bật Ginboard", "1. Enable Ginboard"), tr("Bật Ginboard trong danh sách bàn phím", "Turn on Ginboard in the keyboard list"), { enabled() }) {
            open(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        if (!homeState[0]) status(start, tr("2. Chọn Ginboard", "2. Select Ginboard"), tr("Đặt Ginboard làm bàn phím đang dùng", "Make Ginboard the current keyboard"), { current() }) {
            getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
        }
        if (!homeState[1]) status(start, tr("Micro (tùy chọn)", "Microphone (optional)"), tr("Cho phép để dùng nút 🎤 nhập bằng giọng nói", "Allow to use 🎤 voice input"), {
            micGranted()
        }) {
            askMic()
        }
    }

    private fun findEdit(v: android.view.View): EditText? {
        if (v is EditText) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findEdit(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun showHome() {
        refreshers.clear()
        page = null
        pageAt = -1
        searching = false
        query = ""
        body.removeAllViews()
        homeTop()
        searchBox()
        val c = card()
        groups().forEachIndexed { i, g ->
            if (i > 0) divider(c)
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            r.gravity = Gravity.CENTER_VERTICAL
            r.setPadding(0, dp(14), 0, dp(14))
            r.addView(IconView(this, g.icon, accent, 22f), lp(dp(30), dp(30)))
            r.addView(tv(g.title, 17f, text).apply { setPadding(dp(14), 0, 0, 0) }, lp(0, WRAP, 1f))
            r.addView(tv("›", 22f, sub))
            r.setOnClickListener { showGroup(g, i) }
            c.addView(r, lp(MATCH, WRAP))
        }
    }

    private fun showGroup(g: Group, at: Int) {
        refreshers.clear()
        page = g
        pageAt = at
        goTo = 0
        searching = false
        body.removeAllViews()
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(0, dp(24), 0, dp(10))
        val back = IconView(this, Icon.BACK, text, 22f)
        back.setOnClickListener { showHome() }
        head.addView(back, lp(dp(44), dp(44)))
        head.addView(tv(g.title, 26f, text, true).apply { setPadding(dp(6), 0, 0, 0) }, lp(0, WRAP, 1f))
        body.addView(head, lp(MATCH, WRAP))
        for (part in g.parts) {
            val items = part.items.filter { it.shown() }
            if (items.isEmpty()) continue
            val c = if (part.title.isEmpty()) card() else section(part.title)
            items.forEach { it.build(c) }
        }
    }

    private fun showSearch(q: String) {
        refreshers.clear()
        page = null
        pageAt = -1
        searching = true
        query = q
        val holder = homeSearchHolder
        for (i in body.childCount - 1 downTo 0) if (body.getChildAt(i) !== holder) body.removeViewAt(i)
        val hits = groups().flatMap { g ->
            g.parts.flatMap { it.items }.filter { SearchText.hit(g.title, it.title, q) }.map { g to it }
        }
        if (hits.isEmpty()) {
            body.addView(tv(tr("Không tìm thấy", "No results"), 15f, sub).apply { setPadding(dp(10), dp(20), dp(10), 0) })
            return
        }
        val c = card()
        hits.forEach { (g, it) ->
            c.addView(tv(g.title, 12f, Contrast.readable(accent, card), true).apply { setPadding(0, dp(12), 0, 0) })
            it.build(c)
        }
    }

    private fun searchBox() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL
        box.background = roundBg(card, dpf(24))
        box.setPadding(dp(16), 0, dp(12), 0)
        box.addView(IconView(this, Icon.SEARCH, sub, 18f), lp(dp(24), dp(24)))
        val e = EditText(this)
        e.hint = tr("Tìm cài đặt", "Search settings")
        e.setTextColor(text)
        e.setHintTextColor(sub)
        e.background = null
        e.isSingleLine = true
        e.setText(query)
        e.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val q = s?.toString() ?: ""
                if (q.isBlank()) {
                    if (searching) {
                        showHome()
                        (homeSearchHolder?.let { findEdit(it) })?.requestFocus()
                    }
                } else showSearch(q)
            }
        })
        box.addView(e, lp(0, dp(48), 1f))
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.setPadding(0, dp(16), 0, 0)
        wrap.addView(box, lp(MATCH, WRAP))
        homeSearchHolder = wrap
        body.addView(wrap, lp(MATCH, WRAP))
    }

    private var homeSearchHolder: LinearLayout? = null

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = roundBg(card, dpf(24))
        c.setPadding(dp(20), dp(6), dp(14), dp(6))
        body.addView(c, lp(MATCH, WRAP).apply { topMargin = dp(14) })
        return c
    }

    private fun divider(c: LinearLayout) {
        val v = android.view.View(this)
        v.setBackgroundColor(sub)
        v.alpha = 0.2f
        c.addView(v, lp(MATCH, 1))
    }

    private fun groups(): List<Group> {
        val colorNames = if (Lang.en(this)) arrayOf("Green", "Blue", "Purple", "Orange", "Pink", "Teal")
        else arrayOf("Xanh lá", "Xanh dương", "Tím", "Cam", "Hồng", "Xanh ngọc")
        val ver = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
        return listOf(
            Group(tr("Gõ tiếng Việt", "Typing"), Icon.KEYBOARD, listOf(
                Part("", listOf(
                    Item(tr("Kiểu gõ", "Input method")) { p ->
                        choice(p, tr("Kiểu gõ", "Input method"), arrayOf("Telex", "VNI"), arrayOf("telex", "vni"), "mode", "telex")
                    },
                    Item(tr("Đặt dấu", "Tone placement")) { p ->
                        choice(p, tr("Đặt dấu", "Tone placement"),
                            arrayOf(tr("Kiểu cũ: hòa, thủy, khỏe", "Classic: hòa, thủy, khỏe"), tr("Kiểu mới: hoà, thuỷ, khoẻ", "Modern: hoà, thuỷ, khoẻ")),
                            arrayOf("old", "new"), "toneStyle", if (P.modern(this)) "new" else "old"
                        ) { P.put(this, "modern", it == "new") }
                    },
                    Item(tr("Telex nâng cao", "Advanced Telex"), { P.typeMode(this) == VietEngine.TELEX }) { p ->
                        toggle(p, tr("Telex nâng cao", "Advanced Telex"), tr("Gõ nhanh: cc=ch, gg=gi, kk=kh, nn=ng, qq=qu, pp=ph, tt=th (đầu từ), uu=ươ", "Shortcuts for Vietnamese Telex"), "telexPlus", false)
                    },
                    Item(tr("Trả lại phím gốc khi gõ sai từ", "Restore keys for invalid words")) { p ->
                        toggle(p, tr("Trả lại phím gốc khi gõ sai từ", "Restore keys for invalid words"),
                            tr("Bật: gõ google không thành gôgle. Tắt: giữ dấu như Unikey", "On: google stays as typed. Off: keep marks like Unikey"), "strict", false
                        )
                    },
                    Item(tr("Gạch chân chữ đang gõ", "Underline word being typed")) { p ->
                        toggle(p, tr("Gạch chân chữ đang gõ", "Underline word being typed"),
                            tr("Tắt để gõ ổn định hơn trên Chrome và trang web", "Turn off for steadier typing in Chrome and web pages"), "underline", false
                        )
                    },
                )),
                Part(tr("Tự động", "Automatic"), listOf(
                    Item(tr("Tự viết hoa đầu câu", "Auto-capitalize")) { p ->
                        toggle(p, tr("Tự viết hoa đầu câu", "Auto-capitalize"), null, "autoCap", true)
                    },
                    Item(tr("Nhấn cách 2 lần để thêm dấu chấm", "Double-space for period")) { p ->
                        toggle(p, tr("Nhấn cách 2 lần để thêm dấu chấm", "Double-space for period"), null, "dblSpace", true)
                    },
                    Item(tr("Tự sửa lỗi gõ", "Auto-correct")) { p ->
                        toggle(p, tr("Tự sửa lỗi gõ", "Auto-correct"), tr("Khi bấm cách, sửa từ gõ nhầm phím nếu chỉ có một từ đúng gần nó, vd: khôbg → không", "On space, fix a mistyped word when one close word fits"), "autoFix", false)
                    },
                    Item(tr("Bấm xóa để hoàn tác sửa", "Backspace undoes auto-correct"), { P.b(this, "autoFix", false) }) { p ->
                        toggle(p, tr("Bấm xóa để hoàn tác sửa", "Backspace undoes auto-correct"), tr("Bấm ⌫ ngay sau khi bị sửa để lấy lại chữ bạn gõ", "Press ⌫ right after a fix to get your word back"), "autoFixUndo", true)
                    },
                )),
                Part(tr("Viết tắt", "Shortcuts"), listOf(
                    Item(tr("Gõ tắt", "Text shortcuts")) { p ->
                        toggle(p, tr("Gõ tắt", "Text shortcuts"), tr("Gõ từ viết tắt để ra cụm đầy đủ, vd: ko → không", "Type a short word to get the full text"), "shortcut", false)
                    },
                    Item(tr("Cách thay", "How to replace"), { P.b(this, "shortcut", false) }) { p ->
                        choice(p, tr("Cách thay", "How to replace"),
                            arrayOf(tr("Tự thay khi bấm cách", "Replace on space"), tr("Chỉ hiện gợi ý để chọn", "Suggest only"), tr("Cả hai", "Both")),
                            arrayOf("space", "suggest", "both"), "shortcutMode", "both")
                    },
                    Item(tr("Danh sách gõ tắt", "Shortcut list"), { P.b(this, "shortcut", false) }) { p ->
                        link(p, tr("Danh sách gõ tắt", "Shortcut list"), {
                            val n = Shortcuts.parse(P.s(this, "shortcuts", "")).size
                            if (n == 0) tr("Chưa có mục nào", "Empty") else tr("$n mục", "$n items")
                        }) {
                            startActivity(Intent(this, ShortcutActivity::class.java))
                        }
                    },
                )),
            )),
            Group(tr("Gợi ý", "Suggestions"), Icon.SUGGEST, listOf(
                Part("", listOf(
                    Item(tr("Gợi ý từ", "Word suggestions")) { p ->
                        toggle(p, tr("Gợi ý từ", "Word suggestions"), tr("Hiện từ gợi ý trên thanh công cụ", "Show suggestions in the toolbar"), "suggest", true)
                    },
                    Item(tr("Gợi ý từ tiếp theo", "Next-word suggestions")) { p ->
                        toggle(p, tr("Gợi ý từ tiếp theo", "Next-word suggestions"), tr("Sau dấu cách, gợi ý từ bạn hay gõ tiếp theo, vd: cảm → ơn", "After a space, suggest the word you usually type next"), "nextWord", false)
                    },
                    Item(tr("Gợi ý emoji", "Emoji suggestions")) { p ->
                        toggle(p, tr("Gợi ý emoji", "Emoji suggestions"), tr("Hiện emoji hợp với từ đang gõ trên thanh gợi ý, vd: chó → 🐶", "Show a matching emoji while typing"), "emojiSuggest", false)
                    },
                )),
                Part(tr("Từ của bạn", "Your words"), listOf(
                    Item(tr("Học từ của bạn", "Learn your words")) { p ->
                        toggle(p, tr("Học từ của bạn", "Learn your words"), tr("Từ bạn hay gõ được đưa lên đầu gợi ý. Chỉ lưu trên máy, không học ở ô mật khẩu", "Words you type often are suggested first. Stored on this phone only"), "learnWords", false)
                    },
                    Item(tr("Xóa dữ liệu đã học", "Clear learned words"), { P.b(this, "learnWords", false) || P.b(this, "nextWord", false) || LearnStore.load(this).isNotEmpty() }) { p ->
                        link(p, tr("Xóa dữ liệu đã học", "Clear learned words"), { tr("Xóa các từ và cặp từ bàn phím đã học", "Remove everything the keyboard has learned") }) {
                            AlertDialog.Builder(this)
                                .setTitle(tr("Xóa dữ liệu đã học?", "Clear learned words?"))
                                .setPositiveButton(tr("Xóa", "Clear")) { _, _ ->
                                    LearnStore.clear(this)
                                    toast(tr("Đã xóa", "Cleared"))
                                }
                                .setNegativeButton(tr("Hủy", "Cancel"), null)
                                .show()
                        }
                    },
                )),
            )),
            Group(tr("Giao diện", "Appearance"), Icon.THEME, listOf(
                Part(tr("Kiểu và màu", "Style and color"), listOf(
                    Item(tr("Phong cách", "Style")) { p ->
                        choice(p, tr("Phong cách", "Style"),
                            arrayOf(tr("Phong cách 1", "Style 1"), tr("Phong cách 2", "Style 2")),
                            arrayOf("samsung", "floris"), "style", P.style(this)
                        )
                    },
                    Item(tr("Chế độ màu", "Color mode")) { p ->
                        choice(p, tr("Chế độ màu", "Color mode"),
                            arrayOf(tr("Tối", "Dark"), tr("Sáng", "Light"), tr("Theo máy", "Follow system")),
                            arrayOf("dark", "light", "system"), "colorMode", P.colorMode(this)
                        )
                    },
                    Item(tr("Màu nhấn", "Accent color")) { p ->
                        choice(p, tr("Màu nhấn", "Accent color"), arrayOf(tr("Mặc định", "Default")) + colorNames, arrayOf("-1", "0", "1", "2", "3", "4", "5"), "accentS", if (P.i(this, "accent", -1) < 0) "-1" else P.accent(this).toString()) {
                            P.put(this, "accent", it.toInt())
                            recreate()
                        }
                    },
                    Item(tr("Bàn phím tương phản cao", "High contrast keyboard")) { p ->
                        toggle(p, tr("Bàn phím tương phản cao", "High contrast keyboard"), tr("Nền đen, chữ vàng, viền phím trắng", "Black keys, yellow text, white borders"), "contrast", false)
                    },
                )),
                Part(tr("Phím", "Keys"), listOf(
                    Item(tr("Cỡ font", "Font size")) { p ->
                        choice(p, tr("Cỡ font", "Font size"),
                            arrayOf(tr("Nhỏ", "Small"), tr("Vừa", "Medium"), tr("Lớn", "Large")), arrayOf("s", "m", "l"), "fontSize", "m"
                        )
                    },
                    Item(tr("Bo góc phím", "Key corners")) { p ->
                        choice(p, tr("Bo góc phím", "Key corners"),
                            arrayOf(tr("Theo phong cách", "Match style"), tr("Vuông", "Square"), tr("Vừa", "Medium"), tr("Tròn", "Round")),
                            arrayOf("auto", "s", "m", "l"), "radius", "auto"
                        )
                    },
                    Item(tr("Khoảng cách giữa các phím", "Key spacing")) { p ->
                        choice(p, tr("Khoảng cách giữa các phím", "Key spacing"),
                            arrayOf(tr("Theo phong cách", "Match style"), tr("Hẹp", "Narrow"), tr("Vừa", "Medium"), tr("Rộng", "Wide")),
                            arrayOf("auto", "s", "m", "l"), "gap", "auto"
                        )
                    },
                    Item(tr("Hiện nền phím (phong cách 1)", "Key backgrounds (style 1)"), { P.style(this) == "samsung" }) { p ->
                        toggle(p, tr("Hiện nền phím (phong cách 1)", "Key backgrounds (style 1)"), tr("Tắt để phím chỉ có chữ, không có ô", "Off: labels only, no key boxes"), "keyBoxes1", true)
                    },
                    Item(tr("Bóng đổ dưới phím", "Key shadow"), { P.style(this) != "samsung" }) { p ->
                        toggle(p, tr("Bóng đổ dưới phím", "Key shadow"), tr("Chỉ với phong cách 2", "Style 2 only"), "shadow", true)
                    },
                )),
                Part(tr("Ảnh nền", "Background picture"), listOf(
                    Item(tr("Ảnh nền bàn phím", "Keyboard background image")) { p ->
                        toggle(p, tr("Ảnh nền bàn phím", "Keyboard background image"), tr("Đặt ảnh của bạn làm nền phím và thanh công cụ", "Use your picture behind the keys and toolbar"), "bgImg", false)
                    },
                    Item(tr("Chọn ảnh", "Choose picture"), { P.b(this, "bgImg", false) }) { p ->
                        link(p, tr("Chọn ảnh", "Choose picture"), { if (KbBg.file(this).exists()) tr("Đã chọn ảnh – bấm để đổi", "Picture set – tap to change") else tr("Chưa chọn ảnh", "No picture yet") }) {
                            try {
                                pickBg.launch("image/*")
                            } catch (e: Exception) {
                                toast(tr("Không mở được trình chọn ảnh", "Can't open the picture picker"))
                            }
                        }
                    },
                    Item(tr("Làm mờ", "Blur"), { P.b(this, "bgImg", false) }) { p ->
                        slider(p, tr("Làm mờ", "Blur"), 0, 25, "bgBlur", 0, "")
                    },
                    Item(tr("Làm tối", "Darken"), { P.b(this, "bgImg", false) }) { p ->
                        slider(p, tr("Làm tối", "Darken"), 0, 80, "bgDim", 30, "%")
                    },
                )),
            )),
            Group(tr("Bố cục và thanh công cụ", "Layout & toolbar"), Icon.ONEHAND, listOf(
                Part(tr("Bàn phím", "Keyboard"), listOf(
                    Item(tr("Chế độ", "Mode")) { p ->
                        choice(p, tr("Chế độ", "Mode"),
                            arrayOf(tr("Bàn phím chuẩn", "Standard"), tr("Một tay – bên trái", "One-handed – left"), tr("Một tay – bên phải", "One-handed – right")),
                            arrayOf("off", "left", "right"), "oneHand", "off"
                        )
                    },
                    Item(tr("Chiều cao bàn phím", "Keyboard height")) { p ->
                        slider(p, tr("Chiều cao bàn phím", "Keyboard height"), 70, 150, "heightPct", 100, "%")
                    },
                    Item(tr("Hàng số", "Number row")) { p ->
                        toggle(p, tr("Hàng số", "Number row"), null, "numRow", true)
                    },
                    Item(tr("Ký tự phụ trên phím", "Alternative characters")) { p ->
                        toggle(p, tr("Ký tự phụ trên phím", "Alternative characters"), tr("Ký hiệu nhỏ ở góc phím, nhấn giữ để nhập", "Small symbols on keys, long-press to type"), "hints", true)
                    },
                )),
                Part(tr("Thanh công cụ", "Toolbar"), listOf(
                    Item(tr("Thanh công cụ bàn phím", "Keyboard toolbar")) { p ->
                        toggle(p, tr("Thanh công cụ bàn phím", "Keyboard toolbar"), tr("Các nút công cụ, cũng là chỗ hiện gợi ý từ", "Tool buttons, also where suggestions show up"), "toolbar", true)
                    },
                    Item(tr("Cỡ thanh công cụ", "Toolbar size"), { P.toolbar(this) }) { p ->
                        choice(p, tr("Cỡ thanh công cụ", "Toolbar size"),
                            arrayOf(tr("Nhỏ", "Small"), tr("Vừa", "Medium"), tr("Lớn", "Large")), arrayOf("s", "m", "l"), "barSize", "m"
                        )
                    },
                    Item(tr("Tùy chỉnh thanh công cụ", "Customize toolbar"), { P.toolbar(this) }) { p ->
                        link(p, tr("Tùy chỉnh thanh công cụ", "Customize toolbar"), { tr("Chọn nút và sắp xếp thứ tự", "Choose and reorder buttons") }) {
                            startActivity(Intent(this, ToolbarActivity::class.java))
                        }
                    },
                )),
            )),
            Group(tr("Emoji", "Emoji"), Icon.EMOJI, listOf(
                Part("", listOf(
                    Item(tr("Tìm emoji", "Emoji search")) { p ->
                        toggle(p, tr("Tìm emoji", "Emoji search"), tr("Thêm nút kính lúp ở bảng emoji để tìm bằng chữ, vd: cuoi, tim", "Adds a search button to the emoji panel"), "emojiSearch", false)
                    },
                    Item(tr("Kaomoji & ký tự", "Kaomoji & symbols")) { p ->
                        toggle(p, tr("Kaomoji & ký tự", "Kaomoji & symbols"), tr("Thêm tab kaomoji (^‿^) và ký tự đặc biệt ★ vào bảng emoji", "Adds kaomoji and symbol tabs to the emoji panel"), "kaomoji", false)
                    },
                    Item(tr("Phím emoji ở hàng dưới", "Emoji key in bottom row"), { P.style(this) != "samsung" }) { p ->
                        toggle(p, tr("Phím emoji ở hàng dưới", "Emoji key in bottom row"), tr("Chỉ với phong cách 2", "Style 2 only"), "emojiKey", true)
                    },
                )),
            )),
            Group(tr("Chạm và phản hồi", "Touch & feedback"), Icon.VIBRATE, listOf(
                Part(tr("Khi bấm phím", "On key press"), listOf(
                    Item(tr("Rung", "Vibration")) { p ->
                        choice(p, tr("Rung", "Vibration"),
                            arrayOf(tr("Tắt", "Off"), tr("Nhẹ", "Light"), tr("Vừa", "Medium"), tr("Mạnh", "Strong")),
                            arrayOf("off", "light", "medium", "strong"), "vibrate", "light"
                        )
                    },
                    Item(tr("Âm thanh khi gõ", "Key sound")) { p ->
                        toggle(p, tr("Âm thanh khi gõ", "Key sound"), null, "sound", false)
                    },
                    Item(tr("Phóng to phím khi bấm", "Key popup on press")) { p ->
                        toggle(p, tr("Phóng to phím khi bấm", "Key popup on press"), null, "preview", true)
                    },
                )),
                Part(tr("Phím cách và phím xóa", "Space and delete keys"), listOf(
                    Item(tr("Vuốt trên phím cách", "Swipe on space bar")) { p ->
                        choice(p, tr("Vuốt trên phím cách", "Swipe on space bar"),
                            arrayOf(tr("Di chuyển con trỏ", "Move cursor"), tr("Đổi ngôn ngữ", "Switch language"), tr("Tắt", "Off")),
                            arrayOf("cursor", "lang", "off"), "spaceSwipe", P.spaceSwipe(this)
                        )
                    },
                    Item(tr("Nhấn giữ phím cách để đổi ngôn ngữ", "Long-press space to switch language")) { p ->
                        toggle(p, tr("Nhấn giữ phím cách để đổi ngôn ngữ", "Long-press space to switch language"), tr("Tắt để không lỡ tay đổi sang tiếng Anh", "Turn off to avoid switching by accident"), "spaceLong", true)
                    },
                    Item(tr("Vuốt phím xóa để xóa cả từ", "Swipe delete to remove a word")) { p ->
                        toggle(p, tr("Vuốt phím xóa để xóa cả từ", "Swipe delete to remove a word"), tr("Đặt ngón lên phím ⌫ rồi vuốt nhanh sang trái", "Quickly slide left from ⌫"), "delSwipe", false)
                    },
                )),
            )),
            Group(tr("Bộ nhớ tạm", "Clipboard"), Icon.CLIP, listOf(
                Part(tr("Lưu trữ", "Storage"), listOf(
                    Item(tr("Lưu lịch sử sao chép", "Keep clipboard history")) { p ->
                        toggle(p, tr("Lưu lịch sử sao chép", "Keep clipboard history"), null, "clipOn", true)
                    },
                    Item(tr("Lưu cả mật khẩu, mục nhạy cảm", "Keep passwords and sensitive items"), { P.clipOn(this) }) { p ->
                        toggle(p, tr("Lưu cả mật khẩu, mục nhạy cảm", "Keep passwords and sensitive items"),
                            tr("Mật khẩu chép từ app quản lý mật khẩu, mã OTP...", "Passwords from password managers, OTP codes..."), "clipSecret", false
                        )
                    },
                    Item(tr("Che mục nhạy cảm", "Hide sensitive items"), { P.clipSecret(this) || ClipStore.load(this).any { it.secret } }) { p ->
                        toggle(p, tr("Che mục nhạy cảm", "Hide sensitive items"),
                            tr("Hiện dạng ••••••••, chạm vẫn dán đúng", "Shown as ••••••••, tap still pastes it"), "clipMask", true
                        )
                    },
                )),
                Part(tr("Dọn dẹp", "Clean up"), listOf(
                    Item(tr("Xóa mục nhạy cảm", "Clear sensitive items"), { P.clipSecret(this) || ClipStore.load(this).any { it.secret } }) { p ->
                        link(p, tr("Xóa mục nhạy cảm", "Clear sensitive items"), { tr("Mật khẩu, mã OTP đã lưu, trừ mục đã ghim", "Saved passwords and codes, except pinned") }) {
                            AlertDialog.Builder(this)
                                .setMessage(tr("Xóa các mục nhạy cảm chưa ghim?", "Clear unpinned sensitive items?"))
                                .setPositiveButton(tr("Xóa", "Clear")) { _, _ ->
                                    val n = ClipStore.clearSecret(this)
                                    toast(tr("Đã xóa $n mục", "Cleared $n items"))
                                }
                                .setNegativeButton(tr("Hủy", "Cancel"), null)
                                .show()
                        }
                    },
                    Item(tr("Xóa toàn bộ lịch sử", "Clear all history")) { p ->
                        link(p, tr("Xóa toàn bộ lịch sử", "Clear all history"), { tr("Kể cả mục đã ghim", "Including pinned items") }) {
                            AlertDialog.Builder(this)
                                .setMessage(tr("Xóa toàn bộ lịch sử clipboard?", "Clear all clipboard history?"))
                                .setPositiveButton(tr("Xóa", "Clear")) { _, _ ->
                                    ClipStore.clearAll(this)
                                    toast(tr("Đã xóa", "Cleared"))
                                }
                                .setNegativeButton(tr("Hủy", "Cancel"), null)
                                .show()
                        }
                    },
                )),
            )),
            Group(tr("Khác", "Other"), Icon.SETTINGS, listOf(
                Part("", listOf(
                    Item(tr("Ngôn ngữ ứng dụng", "App language")) { p ->
                        choice(p, tr("Ngôn ngữ ứng dụng", "App language"),
                            arrayOf(tr("Tự động (theo máy)", "Automatic"), "Tiếng Việt", "English"), arrayOf("auto", "vi", "en"), "uiLang", "auto"
                        ) { recreate() }
                    },
                    Item(tr("Khôi phục cài đặt mặc định", "Reset to default settings")) { p ->
                        link(p, tr("Khôi phục cài đặt mặc định", "Reset to default settings"), { tr("Giữ lại lịch sử clipboard, emoji gần đây và danh sách gõ tắt", "Clipboard, recent emoji and shortcuts are kept") }) {
                            AlertDialog.Builder(this)
                                .setMessage(tr("Đưa mọi cài đặt về mặc định?", "Reset all settings to default?"))
                                .setPositiveButton(tr("Khôi phục", "Reset")) { _, _ ->
                                    P.reset(this)
                                    recreate()
                                }
                                .setNegativeButton(tr("Hủy", "Cancel"), null)
                                .show()
                        }
                    },
                    Item(tr("Phiên bản và cập nhật", "Version & updates")) { p ->
                        link(p, tr("Phiên bản và cập nhật", "Version & updates"), { ver + tr(" · bấm để mở trang bản mới nhất", " · tap to open the latest release") }) {
                            open(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Gin025/Ginboard/releases/latest")))
                        }
                    },
                )),
            )),
        )
    }

    private fun open(i: Intent) {
        try {
            startActivity(i)
        } catch (e: Exception) {
            toast(tr("Không mở được", "Could not open"))
        }
    }

    private fun section(title: String): LinearLayout {
        body.addView(tv(title, 14f, Contrast.readable(accent, bg), true).apply { setPadding(dp(10), dp(20), dp(10), dp(8)) })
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
        val s = tv("", 13f, Contrast.readable(accent, card))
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
        sw.setOnCheckedChangeListener { _, on ->
            P.put(this, key, on)
            changed(key)
        }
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
                    changed(key)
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
        refreshers.add {
            sk.progress = P.i(this, key, def).coerceIn(min, max) - min
            s.text = (sk.progress + min).toString() + unit
        }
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
                s.setTextColor(Contrast.readable(green, card))
            } else {
                s.text = tr("✗ Chưa xong – bấm để làm", "✗ Not yet – tap to do it")
                s.setTextColor(Contrast.readable(red, card))
            }
        }
        upd()
        refreshers.add(upd)
        r.setOnClickListener { onClick() }
    }
}
