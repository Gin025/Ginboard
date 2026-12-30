package com.gin.ginboard

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.text.Normalizer
import java.util.Random

class TypingFlowTest {
    private val modes = listOf("chu thuong" to false, "gach chan" to true)

    private val words = File("src/main/assets/vi.txt").readLines()
        .map { Normalizer.normalize(it.trim().lowercase(), Normalizer.Form.NFC) }
        .filter { w -> w.length in 2..7 && w.all { it.isLetter() } }.take(3000)

    private fun telex(w: String, r: Random): String {
        val out = StringBuilder()
        var tone = ""
        val end = r.nextBoolean()
        for (ch in w) {
            val d = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
            out.append(if (ch == 'đ') "dd" else d[0].toString())
            var t = ""
            for (m in d.drop(1)) when (m) {
                '\u0302' -> out.append(d[0])
                '\u0306', '\u031B' -> out.append('w')
                else -> t = "sfrxj"["\u0301\u0300\u0309\u0303\u0323".indexOf(m)].toString()
            }
            if (end) tone += t else out.append(t)
        }
        return out.append(tone).toString()
    }

    private fun run(
        keys: String, underline: Boolean, seed: Long, lag: Int,
        restarts: Boolean = false, type: Int = InputType.TYPE_CLASS_TEXT, merge: Boolean = false,
        vararg more: Pair<String, Any>
    ): String {
        val r = Random(seed)
        val ime = TestIme("underline" to underline, "dblSpace" to false, *more)
        val e = FakeEditor(ime, type, restarts, if (merge) r else null)
        ime.focus(e)
        for (c in keys) {
            ime.press(c)
            while (e.waiting() > r.nextInt(lag + 1)) e.deliver(1)
        }
        e.flush()
        return e.text.toString()
    }

    private fun sentence(r: Random): Pair<String, String> {
        val keys = StringBuilder()
        val want = StringBuilder()
        repeat(6) {
            val w = words[r.nextInt(words.size)]
            val k = telex(w, r)
            keys.append(k).append(' ')
            want.append(VietEngine.process(k, VietEngine.TELEX, false)).append(' ')
        }
        return keys.toString() to want.toString()
    }

    @Test
    fun fastTypingKeepsEveryMark() {
        for ((name, underline) in modes) for (seed in 0L until 400) {
            val (keys, want) = sentence(Random(seed))
            assertEquals("$name $seed $keys", want, run(keys, underline, seed, 8))
            assertEquals("gop $name $seed $keys", want, run(keys, underline, seed, 8, merge = true))
        }
    }

    @Test
    fun appThatRestartsInputKeepsTheWord() {
        for (seed in 0L until 300) {
            val (keys, want) = sentence(Random(seed))
            assertEquals("$seed $keys", want, run(keys, false, seed, 0, true))
            assertEquals("tre $seed $keys", want, run(keys, false, seed, 3, true))
            assertEquals("gach chan $seed $keys", want, run(keys, true, seed, 0, true))
        }
    }

    @Test
    fun deletingWhileTypingMatchesSlowTyping() {
        for ((name, underline) in modes) for (seed in 0L until 600) {
            val r = Random(seed)
            val keys = StringBuilder()
            repeat(8) {
                keys.append(telex(words[r.nextInt(words.size)], r))
                repeat(r.nextInt(5)) { keys.append('<') }
                if (r.nextInt(3) > 0) keys.append(' ')
            }
            val slow = run(keys.toString(), underline, seed, 0)
            assertEquals("$name $seed $keys", slow, run(keys.toString(), underline, seed, 8))
            assertEquals("gop $name $seed $keys", slow, run(keys.toString(), underline, seed, 8, merge = true))
        }
    }

    @Test
    fun everyKeyMixedTogetherMatchesSlowTyping() {
        val keys = "aeiouwsfjdnghc  <<<{}|\n"
        val on = arrayOf<Pair<String, Any>>("shortcut" to true, "shortcuts" to "ho=xin chào\nan=anh", "telexPlus" to true, "dblSpace" to true)
        for ((name, underline) in modes) for (seed in 0L until 4000) {
            val r = Random(seed)
            val typed = String(CharArray(4 + r.nextInt(14)) { keys[r.nextInt(keys.length)] })
            val slow = run(typed, underline, seed, 0, more = on)
            assertEquals("$name $seed \"$typed\"", slow, run(typed, underline, seed, 6, more = on))
            assertEquals("gop $name $seed \"$typed\"", slow, run(typed, underline, seed, 6, merge = true, more = on))
        }
    }

    @Test
    fun shortcutsAndDoubleSpace() {
        for ((_, underline) in modes) {
            val on = arrayOf<Pair<String, Any>>("shortcut" to true, "shortcuts" to "ko=không", "dblSpace" to true)
            assertEquals("không được ", run("ko dduwowcj ", underline, 1, 4, more = on))
            assertEquals("xong. ", run("xong  ", underline, 1, 4, more = on))
        }
        val secret = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        assertEquals("ko  a", run("ko  a", false, 1, 4, type = secret, more = arrayOf<Pair<String, Any>>("shortcut" to true, "shortcuts" to "ko=không", "dblSpace" to true)))
    }

    @Test
    fun secretAndPlainFieldsGetTheRawKeys() {
        val t = InputType.TYPE_CLASS_TEXT
        val raw = listOf(
            t or InputType.TYPE_TEXT_VARIATION_PASSWORD, t or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            t or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, t or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            t or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS, InputType.TYPE_NULL
        )
        for (type in raw) for ((_, underline) in modes) {
            assertEquals("matkhaaus dd", run("matkhaaus dd", underline, 1, 3, type = type))
            assertEquals("asddf", run("asdd<df", underline, 1, 3, type = type))
        }
        assertEquals("tiếng", run("tieengs", false, 1, 3, type = t or InputType.TYPE_TEXT_VARIATION_URI))
    }

    @Test
    fun languageKeyStillWorksInRawFields() {
        val ime = TestIme()
        val e = FakeEditor(ime, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        ime.focus(e)
        ime.onSpecial(Key("", Key.LANG))
        "tieengs".forEach { ime.press(it) }
        assertEquals("tiếng", e.text.toString())
        val next = FakeEditor(ime)
        ime.focus(next)
        "vieetj".forEach { ime.press(it) }
        assertEquals("việt", next.text.toString())
    }

    @Test
    fun fullFieldKeepsWhatIsAlreadyThere() {
        val cases = listOf(
            Triple("tieengs vieetj", 8, "tiếng vi"), Triple("tieengs", 5, "tiếng"), Triple("tieengs", 4, "tiên"),
            Triple("xin chaof cacs banj", 12, "xin chào các"), Triple("dduwowngf", 3, "đươ"), Triple("vieetj<<t", 3, "vt")
        )
        for ((keys, limit, want) in cases) for (lag in listOf(0, 3)) for (seed in 0L until 20) {
            val r = Random(seed)
            val ime = TestIme("dblSpace" to false)
            val e = FakeEditor(ime, limit = limit)
            ime.focus(e)
            for (c in keys) {
                ime.press(c)
                while (e.waiting() > r.nextInt(lag + 1)) e.deliver(1)
            }
            e.flush()
            assertEquals("$keys $limit $lag", want, e.text.toString())
        }
    }

    @Test
    fun oddApps() {
        val wrong = ArrayList<String>()
        for (app in App.values()) for ((name, underline) in modes) for (lag in listOf(0, 5)) {
            if (app == App.SETS_TEXT_AGAIN && underline && lag > 0) continue
            var bad = 0
            var first = ""
            for (seed in 0L until 200) {
                val (keys, want) = sentence(Random(seed))
                val r = Random(seed)
                val ime = TestIme("underline" to underline, "dblSpace" to false)
                val e = FakeEditor(ime, app = app)
                ime.focus(e)
                for (c in keys) {
                    ime.press(c)
                    while (e.waiting() > r.nextInt(lag + 1)) e.deliver(1)
                }
                e.flush()
                if (!e.text.toString().equals(want, app == App.UPPER_CASE)) {
                    if (bad++ == 0) first = "$keys -> ${e.text}"
                }
            }
            if (bad > 0) wrong.add("$app $name tre $lag: sai $bad/200, vd $first")
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun fieldThatFillsInTheRest() {
        val fills = listOf("vietnamnet.vn", "việt nam", "tiếng việt", "lazada.vn", "dân trí")
        val cases = listOf(
            "vieetj" to "việt", "vieetj nam" to "việt nam", "tieengs" to "tiếng", "lazada" to "lazada", "daan tris" to "dân trí",
            "vieetj<" to "việt", "vieetj<<" to "việ", "vie<etj" to "việt", "xin chaof" to "xin chào"
        )
        for ((keys, want) in cases) for (late in listOf(false, true)) for (lag in listOf(0, 4)) for (seed in 0L until 20) {
            val r = Random(seed)
            val ime = TestIme("dblSpace" to false)
            val e = FakeEditor(ime, fills = fills, lateFill = late)
            ime.focus(e)
            for (c in keys) {
                if (c == '<') e.flush()
                ime.press(c)
                while (e.waiting() > r.nextInt(lag + 1)) e.deliver(1)
            }
            e.flush()
            assertEquals("$keys tre=$late $lag", want, e.typed())
        }
    }

    @Test
    fun movingTheCursorStartsANewWord() {
        for ((name, underline) in modes) {
            val ime = TestIme("underline" to underline)
            val e = FakeEditor(ime)
            ime.focus(e)
            "tieengs".forEach { ime.press(it) }
            e.flush()
            e.tap(2)
            e.flush()
            "as".forEach { ime.press(it) }
            e.flush()
            assertEquals(name, "tiáếng", e.text.toString())
            e.tap(0, 3)
            e.flush()
            "ddi".forEach { ime.press(it) }
            e.flush()
            assertEquals(name, "điếng", e.text.toString())
        }
    }

    @Test
    fun spaceSwipeStartsFromTheRealCursor() {
        for (app in listOf(App.NORMAL, App.NEVER_REPORTS)) {
            val ime = TestIme()
            val e = FakeEditor(ime, app = app)
            ime.focus(e)
            "abc def".forEach { ime.press(it) }
            e.flush()
            e.tap(2)
            e.flush()
            repeat(3) {
                ime.clock += 60
                ime.onCursor(1)
                e.flush()
            }
            assertEquals("$app", "abc d", e.typed())
            ime.clock += 60
            ime.onCursor(-4)
            e.flush()
            assertEquals("$app", "a", e.typed())
        }
    }

    @Test
    fun sameLettersElsewhereAreNotTheWordBeingTyped() {
        for ((name, underline) in modes) {
            val ime = TestIme("underline" to underline)
            val e = FakeEditor(ime)
            ime.focus(e)
            fun type(s: String) = s.forEach {
                ime.press(it)
                e.flush()
            }
            type("o")
            e.set("xin chao")
            e.flush()
            type("f")
            assertEquals("$name app dien chu khac", "xin chaof", e.text.toString())
            e.set("ab")
            e.flush()
            type(" b")
            e.tap(2)
            e.flush()
            type("as")
            assertEquals("$name cham sau chu giong", "abá b", e.text.toString())
        }
    }

    @Test
    fun typingRightAfterPasteEmojiOrAppEdit() {
        for ((name, underline) in modes) {
            val ime = TestIme("underline" to underline)
            val e = FakeEditor(ime)
            ime.focus(e)
            e.set("ok 😀")
            e.flush()
            ime.press('<')
            "tieengs".forEach { ime.press(it) }
            e.flush()
            assertEquals(name, "ok tiếng", e.text.toString())
            e.set("")
            e.flush()
            "vie".forEach { ime.press(it) }
            e.flush()
            "etj".forEach { ime.press(it) }
            e.flush()
            assertEquals(name, "việt", e.text.toString())
        }
    }
}
