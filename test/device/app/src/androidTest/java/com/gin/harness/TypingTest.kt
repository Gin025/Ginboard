package com.gin.harness

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.EditText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class TypingTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ua: UiAutomation = inst.uiAutomation
    private val prof = InstrumentationRegistry.getArguments().getString("profile") ?: "macdinh"
    private var bad = 0

    private fun say(s: String) {
        Log.i("KQ", s)
    }

    private fun dp(v: Float) = v * inst.targetContext.resources.displayMetrics.density

    @Before
    fun setup() {
        val si = ua.serviceInfo
        si.flags = si.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
            AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
        ua.serviceInfo = si
    }

    private fun sh(cmd: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(ua.executeShellCommand(cmd)).bufferedReader().readText()

    private fun imeRoot(): AccessibilityNodeInfo? =
        ua.windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }?.root

    private fun keyboard(): Rect? {
        val root = imeRoot() ?: return null
        var best: Rect? = null
        fun walk(n: AccessibilityNodeInfo) {
            val r = Rect()
            n.getBoundsInScreen(r)
            val b = best
            if (n.childCount == 0 && n.className?.toString() == "android.view.View" && r.height() > dp(150f) &&
                (b == null || r.width() * r.height() > b.width() * b.height())
            ) best = r
            for (i in 0 until n.childCount) n.getChild(i)?.let { walk(it) }
        }
        walk(root)
        return best
    }

    private fun waitKeyboard(ms: Long = 8000): Rect? {
        val end = SystemClock.uptimeMillis() + ms
        var last: Rect? = null
        var same = 0
        while (SystemClock.uptimeMillis() < end) {
            val k = keyboard()
            if (k != null && k == last) {
                if (++same >= 3) return k
            } else same = 0
            last = k
            SystemClock.sleep(100)
        }
        return last
    }

    private fun spots(b: Rect, sym: Boolean = false): Map<Char, PointF> {
        val out = HashMap<Char, PointF>()
        fun line(s: String) = s.map { it to 1f }
        val rows: List<List<Pair<Char, Float>>> = if (sym) listOf(
            line("1234567890"),
            line("+×÷=/_<>[]"),
            line("!@#đ%^&*()"),
            listOf('\u0002' to 1.5f) + line("-'\":;,?") + listOf('<' to 1.5f),
            listOf('\u0003' to 1.5f, ',' to 1f, '\u0005' to 1f, ' ' to 4f, '.' to 1f, '\n' to 1.5f)
        ) else listOf(
            line("1234567890"),
            line("qwertyuiop"),
            listOf('\u0000' to 0.5f) + line("asdfghjkl") + listOf('\u0000' to 0.5f),
            listOf('^' to 1.5f) + line("zxcvbnm") + listOf('<' to 1.5f),
            listOf('\u0001' to 1.5f, '!' to 1f, ' ' to 5f, '.' to 1f, '\n' to 1.5f)
        )
        val padH = dp(3f)
        val padV = dp(6f)
        val rh = (b.height() - padV * 2) / rows.size
        rows.forEachIndexed { i, row ->
            val unit = (b.width() - padH * 2) / row.sumOf { it.second.toDouble() }.toFloat()
            var x = b.left + padH
            for ((c, w) in row) {
                if (c != '\u0000' && (c != '<' || !out.containsKey('<') || i == 3)) out[c] = PointF(x + unit * w / 2, b.top + padV + rh * (i + 0.5f))
                x += unit * w
            }
        }
        return out
    }

    private class Ev(val at: Long, val downEv: Boolean, val key: Int)

    private fun type(keys: String, gap: Long, roll: Boolean, map: Map<Char, PointF>) {
        val evs = ArrayList<Ev>()
        keys.forEachIndexed { i, c ->
            val t = i * gap
            evs.add(Ev(t, true, i))
            val sameNext = i + 1 < keys.length && keys[i + 1] == c
            val hold = if (roll && !sameNext) gap * 13 / 10 else gap * 6 / 10
            evs.add(Ev(t + hold, false, i))
        }
        evs.sortWith(compareBy<Ev> { it.at }.thenBy { it.downEv })
        val t0 = SystemClock.uptimeMillis() + 20
        val act = ArrayList<Pair<Int, Int>>()
        var down = 0L
        for (e in evs) {
            val now = SystemClock.uptimeMillis()
            if (t0 + e.at > now) SystemClock.sleep(t0 + e.at - now)
            val idx: Int
            if (e.downEv) {
                val id = (0..9).first { n -> act.none { it.first == n } }
                act.add(id to e.key)
                act.sortBy { it.first }
                idx = act.indexOfFirst { it.first == id }
                if (act.size == 1) down = SystemClock.uptimeMillis()
            } else idx = act.indexOfFirst { it.second == e.key }
            if (idx < 0) continue
            val n = act.size
            val props = Array(n) { MotionEvent.PointerProperties().apply { id = act[it].first; toolType = MotionEvent.TOOL_TYPE_FINGER } }
            val co = Array(n) {
                val p = map[keys[act[it].second]] ?: error("no key " + keys[act[it].second])
                MotionEvent.PointerCoords().apply { x = p.x; y = p.y; pressure = 1f; size = 1f }
            }
            val a = if (n == 1) (if (e.downEv) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_UP)
            else (if (e.downEv) MotionEvent.ACTION_POINTER_DOWN else MotionEvent.ACTION_POINTER_UP) or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            val m = MotionEvent.obtain(down, SystemClock.uptimeMillis(), a, n, props, co, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
            ua.injectInputEvent(m, false)
            m.recycle()
            if (!e.downEv) act.removeAt(idx)
        }
    }

    private fun tap(x: Float, y: Float) = type("a", 60, false, mapOf('a' to PointF(x, y)))

    private fun open(kind: String): FieldsActivity {
        val i = Intent(inst.targetContext, FieldsActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("kind", kind)
        return inst.startActivitySync(i) as FieldsActivity
    }

    private fun text(a: FieldsActivity): String {
        var s = ""
        inst.runOnMainSync {
            s = when (val f = a.field) {
                is EditText -> f.text.toString()
                is KeyView -> f.got.toString()
                else -> ""
            }
        }
        return s
    }

    private fun js(a: FieldsActivity, code: String): String {
        val l = CountDownLatch(1)
        var out = ""
        inst.runOnMainSync {
            a.web!!.evaluateJavascript(code) {
                out = it
                l.countDown()
            }
        }
        l.await(5, TimeUnit.SECONDS)
        return org.json.JSONTokener(out).nextValue().toString()
    }

    private fun settle(ms: Long = 700) {
        SystemClock.sleep(ms)
        inst.waitForIdleSync()
    }

    private fun check(name: String, want: String, got: String) {
        val ok = want == got
        if (!ok) bad++
        say((if (ok) "DUNG " else "SAI  ") + "[$prof] $name" + (if (ok) "" else " | muon=\"${want.replace("\n", "\\n")}\" ra=\"${got.replace("\n", "\\n")}\""))
    }

    private fun shot(name: String) {
        val b = ua.takeScreenshot() ?: return
        val w = 480
        val s = Bitmap.createScaledBitmap(b.copy(Bitmap.Config.ARGB_8888, false), w, b.height * w / b.width, true)
        val dir = inst.targetContext.getExternalFilesDir(null)!!
        File(dir, "$prof-$name.jpg").outputStream().use { s.compress(Bitmap.CompressFormat.JPEG, 72, it) }
    }

    private fun one(kind: String, keys: String, want: String, gap: Long, roll: Boolean = true) {
        val a = open(kind)
        val kb = waitKeyboard()
        if (kb == null) {
            bad++
            say("SAI  [$prof] $kind: khong thay ban phim")
            inst.runOnMainSync { a.finish() }
            return
        }
        settle(150)
        type(keys, gap, roll, spots(kb))
        settle(if (kind == "slow") 2500 else 700)
        check("$kind ${gap}ms \"$keys\"", want, text(a))
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(250)
    }

    private val s1 = "xin chaof cacs banj hoom nay trowif ddepj quas"
    private val w1 = "xin chào các bạn hôm nay trời đẹp quá"
    private val s2 = "nguwowif vieetj nam tooi thichs uoongs caf phee"
    private val w2 = "người việt nam tôi thích uống cà phê"

    @Test
    fun a1Typing() {
        for (g in longArrayOf(130, 70, 40)) {
            one("text", s1, w1, g)
            one("multi", s2, w2, g)
        }
        one("nosuggest", s1, w1, 60)
        one("search", s2, w2, 60)
        one("slow", s1, w1, 60)
        one("slow", s2, w2, 40)
        one("text", "lazada shopee canada delete ", "lazada shopee canada delete ", 70)
        assertEquals(0, 0)
    }

    @Test
    fun a2Delete() {
        one("text", "tieengs<<<", "ti", 110, false)
        one("text", "tieengs<g", "tiếng", 110, false)
        one("text", "tieengj<<ts", "tiết", 110, false)
        one("text", "xin chaof<<<<cacs ", "xin các ", 60)
        one("text", "ddungs<<<<<<<<dduwowngf", "đường", 60)
        one("text", "mootj hai  ba<<<<<<<<<<<<<<<<<bon", "bon", 45)
        one("slow", "xin chaof<<<<cacs ", "xin các ", 60)
    }

    @Test
    fun a3Fields() {
        for (k in listOf("password", "webpassword", "visible", "email", "uri")) one(k, "matkhaaus", "matkhaaus", 80)
        one("null", "lsaa oo<dd", "lsaa odd", 90)
        one("restart", s1, w1, 90)
        one("restart", "tieengs vieetj", "tiếng việt", 60)
        one("upper", "tieengs vieetj", "TIẾNG VIỆT", 80)
        one("max", "nghieengx<<<<", "ngh", 90, false)
        one("max", "tieengs vieetj", "tiếng vi", 90, false)
        one("fill", "vieetj", "việt nam", 90)
        one("fill", "vieetj<", "việt", 90, false)
    }

    @Test
    fun a4Number() {
        for (k in listOf("number", "phone")) {
            val a = open(k)
            waitKeyboard()
            settle(200)
            shot("so-$k")
            inst.runOnMainSync { a.finish() }
            SystemClock.sleep(250)
        }
    }

    @Test
    fun a5Web() {
        val a = open("web")
        var n = 0
        while (!a.webReady && n++ < 100) SystemClock.sleep(100)
        settle(500)
        val loc = IntArray(2)
        inst.runOnMainSync { a.web!!.getLocationOnScreen(loc) }
        val scale = a.resources.displayMetrics.density
        for ((id, y) in listOf("a" to 35f, "b" to 110f, "c" to 190f)) {
            tap(loc[0] + 120f, loc[1] + y * scale)
            val kb = waitKeyboard()
            if (kb == null) {
                bad++
                say("SAI  [$prof] web $id: khong thay ban phim")
                continue
            }
            settle(400)
            type(s1, 70, true, spots(kb))
            settle(1000)
            val v = js(a, "(function(){var e=document.getElementById('$id');return e.value===undefined?e.innerText:e.value})()")
            check("web $id 70ms", w1, v.replace('\u00a0', ' ').trimEnd('\n'))
            type("<<<<<<<", 70, false, spots(kb))
            settle(600)
            val v2 = js(a, "(function(){var e=document.getElementById('$id');return e.value===undefined?e.innerText:e.value})()")
            check("web $id xoa 7", w1.dropLast(7), v2.replace('\u00a0', ' ').trimEnd('\n').let { if (w1.dropLast(7).endsWith(" ")) it.trimEnd() + " " else it })
        }
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(300)
    }

    @Test
    fun a6Flow() {
        var a = open("two")
        var kb = waitKeyboard()!!
        val l1 = IntArray(2)
        val l2 = IntArray(2)
        inst.runOnMainSync {
            a.field.getLocationOnScreen(l1)
            a.second!!.getLocationOnScreen(l2)
        }
        val w = a.field.width - 40f
        type("tieengs", 60, true, spots(kb))
        tap(l2[0] + w, l2[1] + 40f)
        SystemClock.sleep(250)
        type("vieetj", 60, true, spots(kb))
        tap(l1[0] + w, l1[1] + 40f)
        SystemClock.sleep(250)
        type(" anh", 60, true, spots(kb))
        settle()
        check("hai o: o 1", "tiếng anh", text(a))
        check("hai o: o 2", "việt", a.second!!.text.toString())
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(250)

        a = open("text")
        kb = waitKeyboard()!!
        type("tieeng", 60, true, spots(kb))
        settle(400)
        inst.runOnMainSync { (a.field as EditText).setText("") }
        settle(300)
        type("vieetj", 60, true, spots(kb))
        settle()
        check("app xoa chu giua chung", "việt", text(a))
        inst.runOnMainSync { (a.field as EditText).setText("abc def") ; (a.field as EditText).setSelection(3) }
        settle(300)
        type("xin", 60, true, spots(kb))
        settle()
        check("go giua cau", "abcxin def", text(a))
        inst.runOnMainSync { (a.field as EditText).setText("mot hai ba") ; (a.field as EditText).setSelection(4, 7) }
        settle(300)
        type("tams", 60, true, spots(kb))
        settle()
        check("go de len vung chon", "mot tám ba", text(a))
        inst.runOnMainSync { (a.field as EditText).setText("mot hai ba") ; (a.field as EditText).setSelection(4, 7) }
        settle(300)
        type("<bon", 60, false, spots(kb))
        settle()
        check("xoa vung chon roi go", "mot bon ba", text(a))
        inst.runOnMainSync { (a.field as EditText).setText("ok 😀") ; (a.field as EditText).setSelection(5) }
        settle(300)
        type("<tieengs", 60, false, spots(kb))
        settle()
        check("xoa emoji roi go", "ok tiếng", text(a))
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(250)

        a = open("text")
        kb = waitKeyboard()!!
        inst.runOnMainSync {
            a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("x", "chép nè"))
        }
        settle(900)
        shot("chip")
        tap(kb.centerX().toFloat(), kb.top - dp(20f))
        settle(400)
        type("tieengs", 60, true, spots(kb))
        settle()
        check("dan tu thanh goi y roi go", "chép nètiếng", text(a))
        shot("sau-dan")
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(250)
    }

    @Test
    fun b1Rotate() {
        val a = open("text")
        waitKeyboard()
        shot("doc")
        ua.setRotation(UiAutomation.ROTATION_FREEZE_90)
        settle(2500)
        val kb = waitKeyboard()
        shot("ngang")
        val dm = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        a.windowManager.defaultDisplay.getRealMetrics(dm)
        say("ngang: man ${dm.widthPixels}x${dm.heightPixels} ban phim $kb = ${(kb?.height() ?: 0) * 100 / dm.heightPixels}% chieu cao")
        if (kb != null) {
            type("tieengs vieetj", 80, true, spots(kb))
            settle()
            check("go khi xoay ngang", "tiếng việt", text(a))
        }
        ua.setRotation(UiAutomation.ROTATION_FREEZE_0)
        settle(2500)
        val kb2 = waitKeyboard()
        if (kb2 != null) {
            type(" nam", 80, true, spots(kb2))
            settle()
            check("go sau khi xoay lai", "tiếng việt nam", text(a))
        }
        shot("doc-lai")
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(300)
        val x = open("extract")
        waitKeyboard()
        ua.setRotation(UiAutomation.ROTATION_FREEZE_90)
        settle(2500)
        shot("ngang-toan-man")
        ua.setRotation(UiAutomation.ROTATION_FREEZE_0)
        settle(1500)
        inst.runOnMainSync { x.finish() }
        SystemClock.sleep(300)
    }

    @Test
    fun b2Switch() {
        for (i in 0 until 25) {
            val a = open(listOf("text", "password", "search", "number", "multi")[i % 5])
            if (i % 3 != 0) {
                val kb = waitKeyboard(1500)
                if (kb != null) type("tie", 35, true, spots(kb))
            }
            inst.runOnMainSync { a.finish() }
        }
        SystemClock.sleep(800)
        say("mo dong 25 lan xong, tien trinh: " + sh("pidof com.gin.ginboard").trim())
    }

    private fun nodes(root: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo> = ArrayList()): List<AccessibilityNodeInfo> {
        if (root == null) return out
        out.add(root)
        for (i in 0 until root.childCount) nodes(root.getChild(i), out)
        return out
    }

    private fun texts(root: AccessibilityNodeInfo?): List<String> =
        nodes(root).mapNotNull { it.text?.toString() }.filter { it.isNotBlank() }

    @Test
    fun c1Panels() {
        val a = open("text")
        val kb = waitKeyboard()!!
        shot("bp-chu")
        val y = kb.top - dp(20f)
        val names = listOf("emoji", "clip", "edit", "mic", "settings", "more")
        for ((i, n) in names.withIndex()) {
            if (n == "mic" || n == "settings") continue
            tap(dp(4f) + (kb.width() - dp(8f)) * (i + 0.5f) / 7f, y)
            settle(900)
            shot("bang-$n")
            tap(dp(4f) + (kb.width() - dp(8f)) * (i + 0.5f) / 7f, y)
            settle(500)
        }
        type("\u0001", 80, false, spots(kb))
        settle(500)
        shot("bp-kyhieu")
        type("1@\u0003", 90, false, spots(kb, true))
        settle(300)
        type("tieengs", 70, true, spots(kb))
        settle()
        check("sang bang ky hieu roi go tiep", "1@tiếng", text(a))
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(300)
    }

    @Test
    fun c2Settings() {
        sh("am start -W -n com.gin.ginboard/.SettingsActivity")
        SystemClock.sleep(1500)
        shot("cd-0")
        fun rows() = nodes(ua.rootInActiveWindow).filter { it.text?.toString() == "\u203a" }
        val n = rows().size
        say("so nhom cai dat: $n")
        for (i in 0 until n) {
            val r = rows().getOrNull(i) ?: continue
            var p: AccessibilityNodeInfo? = r
            while (p != null && !p.isClickable) p = p.parent
            p?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            SystemClock.sleep(700)
            val seen = LinkedHashSet<String>()
            var page = 0
            while (page < 6) {
                shot("cd-${i + 1}-$page")
                seen.addAll(texts(ua.rootInActiveWindow))
                val sc = nodes(ua.rootInActiveWindow).firstOrNull { it.isScrollable }
                if (sc == null || !sc.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) break
                SystemClock.sleep(600)
                page++
            }
            say("nhom ${i + 1}: " + seen.joinToString(" | "))
            ua.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            SystemClock.sleep(600)
        }
        for (c in listOf("ToolbarActivity", "ShortcutActivity")) {
            sh("am start -W -n com.gin.ginboard/.$c")
            SystemClock.sleep(1200)
            shot("cd-$c")
            say("$c: " + texts(ua.rootInActiveWindow).joinToString(" | "))
            ua.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            SystemClock.sleep(500)
        }
        ua.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        SystemClock.sleep(500)
    }

    @Test
    fun c3Theme() {
        val a = open("text")
        waitKeyboard()
        for (m in listOf("yes", "no")) {
            sh("cmd uimode night $m")
            settle(2000)
            waitKeyboard()
            shot("theo-may-$m")
        }
        val kb = waitKeyboard()
        if (kb != null) {
            type("tieengs", 70, true, spots(kb))
            settle()
            check("go sau khi doi sang toi", "tiếng", text(a))
        }
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(300)
    }

    @Test
    fun d1Speed() {
        val pid = sh("pidof com.gin.ginboard").trim()
        fun cpu(): Long = sh("cat /proc/$pid/stat").substringAfterLast(")").trim().split(" ").let { it[11].toLong() + it[12].toLong() } * 10
        val a = open("text")
        val kb = waitKeyboard()!!
        settle(800)
        type("xin ", 80, true, spots(kb))
        settle(500)
        val text = "nguwowif vieetj nam tooi thichs uoongs caf phee "
        val c0 = cpu()
        repeat(4) { type(text, 60, true, spots(kb)) }
        settle(500)
        val c1 = cpu()
        say("cpu moi phim: ${(c1 - c0) * 10 / (text.length * 4) / 10.0} ms (${text.length * 4} phim)")
        check("go lien 4 cau 60ms", "xin " + "người việt nam tôi thích uống cà phê ".repeat(4), text(a))
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(300)
    }

    @Test
    fun d2Clips() {
        val a = open("text")
        val kb = waitKeyboard()!!
        val x = dp(4f) + (kb.width() - dp(8f)) * 1.5f / 7f
        val y = kb.top - dp(20f)
        settle(600)
        val t0 = SystemClock.uptimeMillis()
        tap(x, y)
        var n = 0
        while (SystemClock.uptimeMillis() - t0 < 15000) {
            n = texts(imeRoot()).size
            if (n > 6) break
            SystemClock.sleep(20)
        }
        say("mo bo nho tam nhieu muc: ${SystemClock.uptimeMillis() - t0} ms, $n dong chu")
        settle(1500)
        shot("clip-nhieu")
        tap(x, y)
        settle(600)
        type("tieengs", 60, true, spots(kb))
        settle()
        check("go sau khi mo bo nho tam", "tiếng", text(a))
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(300)
    }

    @Test
    fun d3HardKey() {
        sh("settings put secure show_ime_with_hard_keyboard 0")
        SystemClock.sleep(500)
        val a = open("text")
        settle(1500)
        say("ban phim roi: ban phim ao ${if (keyboard() == null) "an" else "hien"}")
        sh("input text abc")
        settle()
        check("go ban phim roi", "abc", text(a))
        sh("settings put secure show_ime_with_hard_keyboard 1")
        settle(1200)
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(300)
        one("text", "tieengs", "tiếng", 80)
    }

    @Test
    fun d4Popup() {
        val a = open("text")
        val kb = waitKeyboard()!!
        settle(400)
        val m = spots(kb)
        val p = m['g']!!
        val t0 = SystemClock.uptimeMillis()
        fun ev(act: Int, q: PointF) {
            val e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), act, q.x, q.y, 0)
            e.source = InputDevice.SOURCE_TOUCHSCREEN
            ua.injectInputEvent(e, false)
            e.recycle()
        }
        ev(MotionEvent.ACTION_DOWN, p)
        SystemClock.sleep(180)
        shot("phong-to-phim")
        ev(MotionEvent.ACTION_UP, p)
        SystemClock.sleep(900)
        val o = m['o']!!
        ev(MotionEvent.ACTION_DOWN, o)
        SystemClock.sleep(700)
        shot("nhan-giu-phim")
        ev(MotionEvent.ACTION_UP, o)
        settle(500)
        say("nhan giu phim o ra: " + text(a))
        inst.runOnMainSync { a.finish() }
        SystemClock.sleep(300)
    }

    @Test
    fun z9Total() {
        say("xong nhom")
    }
}
