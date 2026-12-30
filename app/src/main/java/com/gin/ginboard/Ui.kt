package com.gin.ginboard

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.SwitchCompat
import java.util.Locale

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

class Palette(val dark: Boolean, val bg: Int, val card: Int, val text: Int, val sub: Int, val field: Int, val dim: Int) {
    companion object {
        fun of(c: Context): Palette {
            val night = (c.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            return if (night) Palette(
                true, 0xFF000000.toInt(), 0xFF1E1E1E.toInt(), 0xFFF2F2F2.toInt(), 0xFF9A9AA0.toInt(), 0xFF2C2C2E.toInt(), 0xFF444444.toInt()
            ) else Palette(
                false, 0xFFF2F2F7.toInt(), 0xFFFFFFFF.toInt(), 0xFF111114.toInt(), 0xFF6C6C72.toInt(), 0xFFE8E8ED.toInt(), 0xFFC4C4CA.toInt()
            )
        }
    }
}

@Suppress("DEPRECATION")
fun android.app.Activity.systemBars(p: Palette) {
    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    window.statusBarColor = p.bg
    window.navigationBarColor = p.bg
    if (android.os.Build.VERSION.SDK_INT >= 28) window.navigationBarDividerColor = p.bg
    val d = window.decorView
    val f = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
    d.systemUiVisibility = if (p.dark) d.systemUiVisibility and f.inv() else d.systemUiVisibility or f
}

fun warn(what: String, e: Throwable) {
    android.util.Log.w("Ginboard", "$what: ${e.javaClass.simpleName}")
}

fun Context.dp(v: Number): Int = (v.toFloat() * resources.displayMetrics.density + 0.5f).toInt()
fun Context.dpf(v: Number): Float = v.toFloat() * resources.displayMetrics.density

fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)

fun roundBg(color: Int, radius: Float) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radius
}

object P {
    private fun sp(c: Context) = c.getSharedPreferences("ginboard", Context.MODE_PRIVATE)
    @Volatile private var cache: Map<String, *>? = null
    private val gen = java.util.concurrent.atomic.AtomicInteger()
    private fun all(c: Context): Map<String, *> {
        cache?.let { return it }
        val g = gen.get()
        val m = sp(c).all
        if (gen.get() == g) cache = m
        return m
    }
    fun invalidate() {
        gen.incrementAndGet()
        cache = null
    }
    fun s(c: Context, k: String, d: String): String = all(c)[k] as? String ?: d
    fun b(c: Context, k: String, d: Boolean): Boolean = all(c)[k] as? Boolean ?: d
    fun i(c: Context, k: String, d: Int): Int = all(c)[k] as? Int ?: d
    fun putRaw(c: Context, k: String, v: Any) {
        val e = sp(c).edit()
        when (v) {
            is String -> e.putString(k, v)
            is Boolean -> e.putBoolean(k, v)
            is Int -> e.putInt(k, v)
            is Long -> e.putLong(k, v)
        }
        e.apply()
        invalidate()
    }
    fun put(c: Context, k: String, v: Any) {
        val e = sp(c).edit()
        when (v) {
            is String -> e.putString(k, v)
            is Boolean -> e.putBoolean(k, v)
            is Int -> e.putInt(k, v)
            is Long -> e.putLong(k, v)
        }
        e.putInt("ver", sp(c).getInt("ver", 0) + 1)
        e.apply()
        invalidate()
    }

    fun ver(c: Context) = sp(c).getInt("ver", 0)

    fun typeMode(c: Context) = if (s(c, "mode", "telex") == "vni") VietEngine.VNI else VietEngine.TELEX
    fun modern(c: Context) = b(c, "modern", false)
    fun underline(c: Context) = b(c, "underline", false)
    fun strict(c: Context) = b(c, "strict", false)
    fun numRow(c: Context) = b(c, "numRow", true)
    fun keyH(c: Context, pct: Int = heightPct(c)): Int {
        val h = 52 * pct / 100
        val cfg = c.resources.configuration
        if (cfg.orientation != Configuration.ORIENTATION_LANDSCAPE) return h
        val room = (cfg.screenHeightDp * 62 / 100 - barH(c) - 12) / (if (numRow(c)) 5 else 4)
        return minOf(h, room.coerceAtLeast(28))
    }
    fun vibrate(c: Context) = s(c, "vibrate", "light")
    fun sound(c: Context) = b(c, "sound", false)
    fun autoCap(c: Context) = b(c, "autoCap", true)
    fun dblSpace(c: Context) = b(c, "dblSpace", true)
    fun spaceCursor(c: Context) = b(c, "spaceCursor", true)
    fun spaceLong(c: Context) = b(c, "spaceLong", true)
    fun spaceSwipe(c: Context) = s(c, "spaceSwipe", if (spaceCursor(c)) "cursor" else "off")
    fun suggest(c: Context) = b(c, "suggest", true)
    fun preview(c: Context) = b(c, "preview", true)
    fun clipOn(c: Context) = b(c, "clipOn", true)
    fun clipSecret(c: Context) = b(c, "clipSecret", false)
    fun clipMask(c: Context) = b(c, "clipMask", true)
    fun vi(c: Context) = b(c, "vi", true)
    fun accent(c: Context) = i(c, "accent", 0).coerceIn(0, ACCENTS.size - 1)
    fun emojiKey(c: Context) = b(c, "emojiKey", true)
    fun style(c: Context): String {
        val st = s(c, "style", "")
        if (st.isNotEmpty()) return st
        return if (s(c, "theme", "samsung").startsWith("floris")) "floris" else "samsung"
    }
    fun colorMode(c: Context): String {
        val m = s(c, "colorMode", "")
        if (m.isNotEmpty()) return m
        val t = s(c, "theme", "dark")
        return when {
            t.endsWith("light") -> "light"
            t.endsWith("system") -> "system"
            else -> "dark"
        }
    }
    fun hints(c: Context) = b(c, "hints", true)
    fun heightPct(c: Context) = i(c, "heightPct", 100).coerceIn(70, 150)
    fun oneHand(c: Context) = s(c, "oneHand", "off")
    fun toolbar(c: Context) = b(c, "toolbar", true)
    fun barH(c: Context) = when (s(c, "barSize", "m")) {
        "s" -> 34
        "l" -> 46
        else -> 40
    }
    fun barIcon(c: Context) = when (s(c, "barSize", "m")) {
        "s" -> 16f
        "l" -> 21f
        else -> 18.5f
    }


    fun reset(c: Context) {
        val sp = c.getSharedPreferences("ginboard", Context.MODE_PRIVATE)
        val clips = sp.getString("clips", null)
        val recent = sp.getString("recentEmoji", null)
        val shortcuts = sp.getString("shortcuts", null)
        val ver = sp.getInt("ver", 0)
        sp.edit().clear().putString("clips", clips).putString("recentEmoji", recent).putString("shortcuts", shortcuts).putInt("ver", ver + 1).apply()
        P.invalidate()
    }
}

val ACCENTS = intArrayOf(
    0xFF4CAF50.toInt(), 0xFF4E8BF5.toInt(), 0xFF8C7DF2.toInt(),
    0xFFFF9F0A.toInt(), 0xFFFF6B9A.toInt(), 0xFF32C5D2.toInt()
)

class Theme(
    val bg: Int, val key: Int, val special: Int, val pressed: Int,
    val text: Int, val sub: Int, val accent: Int, val bar: Int, val dark: Boolean,
    val popup: Int, val caps: Int, val shadow: Boolean,
    val radius: Float, val gapH: Float, val gapV: Float, val hints: Boolean, val fontScale: Float,
    val border: Int = 0,
    val samsung: Boolean = false,
    val enterColored: Boolean = true,
    val select: Int = accent,
    val keyBoxes: Boolean = true,
    val clipCard: Int = key
) {
    companion object {
        fun of(c: Context): Theme {
            val samsung = P.style(c) == "samsung"
            val sysDark = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val dark = when (P.colorMode(c)) {
                "light" -> false
                "system" -> sysDark
                else -> true
            }
            val acc = ACCENTS[P.accent(c)]
            val radius = c.dpf(
                when (P.s(c, "radius", "auto")) {
                    "s" -> 3
                    "m" -> 8
                    "l" -> 14
                    else -> 8
                }
            )
            val gap = P.s(c, "gap", "auto")
            val gapH = c.dpf(
                when (gap) {
                    "s" -> 1.5f
                    "m" -> 2.5f
                    "l" -> 3.5f
                    else -> if (samsung) 1.8f else 2.5f
                }
            )
            val gapV = c.dpf(
                when (gap) {
                    "s" -> 3.5f
                    "m" -> 5f
                    "l" -> 7f
                    else -> if (samsung) 4.5f else 5f
                }
            )
            val shadow = !samsung && P.b(c, "shadow", true)
            val hints = P.b(c, "hints", true)
            val fs = when (P.s(c, "fontSize", "m")) {
                "s" -> 0.86f
                "l" -> 1.14f
                else -> 1f
            }
            if (P.b(c, "contrast", false)) {
                return Theme(
                    0xFF000000.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt(), 0xFF333333.toInt(),
                    0xFFFFEB3B.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFEB3B.toInt(), 0xFF000000.toInt(), true,
                    0xFF222222.toInt(), 0xFFFFEB3B.toInt(), false, radius, gapH, gapV, hints, fs, 0xFFFFFFFF.toInt(),
                    samsung, true, 0xFFFFEB3B.toInt()
                )
            }
            return if (samsung) {
                val sel = if (P.i(c, "accent", -1) < 0) 0xFF3E91FF.toInt() else acc
                val boxes = P.b(c, "keyBoxes1", true)
                if (dark) Theme(
                    0xFF141414.toInt(), 0xFF262626.toInt(), 0xFF262626.toInt(), 0xFF3A3A3A.toInt(),
                    0xFFF2F2F2.toInt(), 0xFF8C8C8C.toInt(), sel, 0xFF1A1A1A.toInt(), true,
                    0xFF333333.toInt(), sel, false, radius, gapH, gapV, hints, fs, 0,
                    true, false, sel, boxes, 0xFF1E2133.toInt()
                ) else Theme(
                    0xFFF2F2F2.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFDADADA.toInt(),
                    0xFF1A1A1A.toInt(), 0xFF7A7A7A.toInt(), sel, 0xFFF2F2F2.toInt(), false,
                    0xFFFFFFFF.toInt(), sel, false, radius, gapH, gapV, hints, fs, 0,
                    true, false, sel, boxes, 0xFFE3E7F5.toInt()
                )
            } else {
                if (dark) Theme(
                    0xFF1E1E1E.toInt(), 0xFF3C3C3C.toInt(), 0xFF3C3C3C.toInt(), 0xFF5C5C5C.toInt(),
                    0xFFFFFFFF.toInt(), 0xFFA0A0A0.toInt(), acc, 0xFF1E1E1E.toInt(), true,
                    0xFF757575.toInt(), 0xFFF57C00.toInt(), shadow, radius, gapH, gapV, hints, fs, 0,
                    false, true, 0xFFBDBDBD.toInt()
                ) else Theme(
                    0xFFE0E0E0.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFF0F0F0.toInt(),
                    0xFF000000.toInt(), 0xFF5F5F5F.toInt(), acc, 0xFFE0E0E0.toInt(), false,
                    0xFFEEEEEE.toInt(), 0xFFFF9800.toInt(), shadow, radius, gapH, gapV, hints, fs, 0,
                    false, true, 0xFFBDBDBD.toInt()
                )
            }
        }
    }
}

object Toolbar {
    val ALL = listOf(
        "emoji", "clip", "edit", "settings", "more", "hide", "undo", "redo",
        "lang", "theme", "onehand", "resize", "style", "picker", "mic"
    )

    fun defaults(samsung: Boolean) =
        if (samsung) listOf("emoji", "clip", "edit", "mic", "settings", "more", "hide")
        else listOf("undo", "redo", "clip", "emoji", "hide", "edit", "more", "settings", "mic")

    private fun key(samsung: Boolean) = if (samsung) "tb_1" else "tb_2"

    private val ADDED_LATER = listOf("mic")

    fun get(c: Context, samsung: Boolean): List<String> {
        val raw = P.s(c, key(samsung), "")
        if (raw.isEmpty()) return defaults(samsung)
        val list = raw.split(",").filter { it in ALL }.toMutableList()
        val seenKey = key(samsung) + "_seen"
        val seen = P.s(c, seenKey, "").split(",").filter { it.isNotEmpty() }
        val fresh = ADDED_LATER.filter { it !in seen }
        if (fresh.isNotEmpty()) {
            for (a in fresh) if (a !in list) list.add(a)
            P.putRaw(c, key(samsung), list.joinToString(","))
            P.putRaw(c, seenKey, (seen + fresh).joinToString(","))
        }
        return list
    }

    fun save(c: Context, samsung: Boolean, list: List<String>) {
        P.putRaw(c, key(samsung) + "_seen", ADDED_LATER.joinToString(","))
        P.put(c, key(samsung), if (list.isEmpty()) "none" else list.joinToString(","))
    }

    fun reset(c: Context, samsung: Boolean) = P.put(c, key(samsung), "")

    fun icon(a: String, samsung: Boolean): Int = when (a) {
        "emoji" -> Icon.EMOJI
        "clip" -> Icon.CLIP
        "edit" -> Icon.EDIT
        "settings" -> Icon.SETTINGS
        "more" -> Icon.MORE
        "hide" -> if (samsung) Icon.HIDE else Icon.KB_HIDE
        "undo" -> Icon.UNDO
        "redo" -> Icon.REDO
        "lang" -> Icon.GLOBE
        "theme" -> Icon.THEME
        "onehand" -> Icon.ONEHAND
        "resize" -> Icon.RESIZE
        "style" -> Icon.STYLE
        "mic" -> Icon.MIC
        else -> Icon.KEYBOARD
    }

    fun name(c: Context, a: String): String = when (a) {
        "emoji" -> "Emoji"
        "clip" -> c.tr("Bộ nhớ tạm", "Clipboard")
        "edit" -> c.tr("Sửa văn bản", "Text editing")
        "settings" -> c.tr("Cài đặt", "Settings")
        "more" -> c.tr("Thêm công cụ (…)", "More tools (…)")
        "hide" -> c.tr("Ẩn bàn phím", "Hide keyboard")
        "undo" -> c.tr("Hoàn tác", "Undo")
        "redo" -> c.tr("Làm lại", "Redo")
        "lang" -> c.tr("Đổi Việt / Anh", "Vietnamese / English")
        "theme" -> c.tr("Đổi sáng / tối", "Light / dark")
        "onehand" -> c.tr("Bàn phím một tay", "One-handed")
        "resize" -> c.tr("Kích cỡ bàn phím", "Keyboard size")
        "style" -> c.tr("Đổi phong cách", "Switch style")
        "mic" -> c.tr("Nhập bằng giọng nói", "Voice input")
        else -> c.tr("Chọn bàn phím khác", "Switch keyboard app")
    }
}

object Lang {
    fun en(c: Context): Boolean = when (P.s(c, "uiLang", "auto")) {
        "en" -> true
        "vi" -> false
        else -> Locale.getDefault().language != "vi"
    }
}

fun Context.tr(vi: String, en: String): String = if (Lang.en(this)) en else vi

fun Context.tv(s: CharSequence = "", sp: Float = 16f, color: Int = 0xFFF2F2F2.toInt(), bold: Boolean = false): TextView {
    val t = TextView(this)
    t.text = s
    t.textSize = sp
    t.setTextColor(color)
    if (bold) t.typeface = Typeface.DEFAULT_BOLD
    return t
}

fun Context.toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

fun Context.makeSwitch(accent: Int): SwitchCompat {
    val s = SwitchCompat(this)
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    val on = if (Palette.of(this).dark) 0xFFFFFFFF.toInt() else accent
    s.thumbTintList = ColorStateList(states, intArrayOf(on, 0xFFBDBDBD.toInt()))
    s.trackTintList = ColorStateList(states, intArrayOf(accent, 0xFF48484A.toInt()))
    return s
}

object Icon {
    const val SHIFT = 1
    const val SHIFT_ON = 2
    const val CAPS = 3
    const val DEL = 4
    const val ENTER = 5
    const val GLOBE = 6
    const val EMOJI = 7
    const val CLIP = 8
    const val SETTINGS = 9
    const val HIDE = 10
    const val PIN = 11
    const val CLOCK = 12
    const val EDIT = 13
    const val MORE = 14
    const val ONEHAND = 15
    const val RESIZE = 16
    const val THEME = 17
    const val SEARCH = 18
    const val SEND = 19
    const val NEXT = 20
    const val DONE = 21
    const val UNDO = 22
    const val REDO = 23
    const val BACK = 24
    const val TRASH = 25
    const val KEYBOARD = 26
    const val KB_HIDE = 27
    const val STYLE = 28
    const val MIC = 29
    const val VIBRATE = 30
    const val IMAGE = 31
    const val SUGGEST = 32

    private val path = Path()
    private val rect = RectF()

    fun draw(cv: Canvas, type: Int, cx: Float, cy: Float, s: Float, color: Int, p: Paint) {
        p.color = color
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.09f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.isAntiAlias = true
        val h = s / 2f
        path.reset()
        when (type) {
            SHIFT, SHIFT_ON, CAPS -> {
                path.moveTo(cx, cy - h)
                path.lineTo(cx + h, cy)
                path.lineTo(cx + h * 0.45f, cy)
                path.lineTo(cx + h * 0.45f, cy + h * 0.75f)
                path.lineTo(cx - h * 0.45f, cy + h * 0.75f)
                path.lineTo(cx - h * 0.45f, cy)
                path.lineTo(cx - h, cy)
                path.close()
                if (type != SHIFT) p.style = Paint.Style.FILL_AND_STROKE
                cv.drawPath(path, p)
                if (type == CAPS) {
                    p.style = Paint.Style.STROKE
                    cv.drawLine(cx - h * 0.45f, cy + h * 1.05f, cx + h * 0.45f, cy + h * 1.05f, p)
                }
            }
            DEL -> {
                path.moveTo(cx - h, cy)
                path.lineTo(cx - h * 0.45f, cy - h * 0.7f)
                path.lineTo(cx + h, cy - h * 0.7f)
                path.lineTo(cx + h, cy + h * 0.7f)
                path.lineTo(cx - h * 0.45f, cy + h * 0.7f)
                path.close()
                cv.drawPath(path, p)
                val x = cx + h * 0.25f
                val d = h * 0.28f
                cv.drawLine(x - d, cy - d, x + d, cy + d, p)
                cv.drawLine(x - d, cy + d, x + d, cy - d, p)
            }
            ENTER -> {
                path.moveTo(cx + h * 0.8f, cy - h * 0.7f)
                path.lineTo(cx + h * 0.8f, cy + h * 0.2f)
                path.lineTo(cx - h * 0.8f, cy + h * 0.2f)
                cv.drawPath(path, p)
                cv.drawLine(cx - h * 0.8f, cy + h * 0.2f, cx - h * 0.4f, cy - h * 0.2f, p)
                cv.drawLine(cx - h * 0.8f, cy + h * 0.2f, cx - h * 0.4f, cy + h * 0.6f, p)
            }
            GLOBE -> {
                cv.drawCircle(cx, cy, h, p)
                rect.set(cx - h * 0.45f, cy - h, cx + h * 0.45f, cy + h)
                cv.drawOval(rect, p)
                cv.drawLine(cx - h, cy, cx + h, cy, p)
            }
            EMOJI -> {
                cv.drawCircle(cx, cy, h, p)
                p.style = Paint.Style.FILL
                cv.drawCircle(cx - h * 0.35f, cy - h * 0.2f, s * 0.06f, p)
                cv.drawCircle(cx + h * 0.35f, cy - h * 0.2f, s * 0.06f, p)
                p.style = Paint.Style.STROKE
                rect.set(cx - h * 0.5f, cy - h * 0.2f, cx + h * 0.5f, cy + h * 0.55f)
                cv.drawArc(rect, 20f, 140f, false, p)
            }
            CLIP -> {
                rect.set(cx - h * 0.7f, cy - h * 0.75f, cx + h * 0.7f, cy + h)
                cv.drawRoundRect(rect, s * 0.08f, s * 0.08f, p)
                rect.set(cx - h * 0.35f, cy - h, cx + h * 0.35f, cy - h * 0.55f)
                cv.drawRoundRect(rect, s * 0.04f, s * 0.04f, p)
                cv.drawLine(cx - h * 0.35f, cy - h * 0.05f, cx + h * 0.35f, cy - h * 0.05f, p)
                cv.drawLine(cx - h * 0.35f, cy + h * 0.4f, cx + h * 0.2f, cy + h * 0.4f, p)
            }
            SETTINGS -> {
                cv.drawCircle(cx, cy, h * 0.42f, p)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val c = Math.cos(a).toFloat()
                    val sn = Math.sin(a).toFloat()
                    cv.drawLine(cx + c * h * 0.72f, cy + sn * h * 0.72f, cx + c * h, cy + sn * h, p)
                }
                cv.drawCircle(cx, cy, h * 0.72f, p)
            }
            HIDE -> {
                path.moveTo(cx - h * 0.7f, cy - h * 0.3f)
                path.lineTo(cx, cy + h * 0.4f)
                path.lineTo(cx + h * 0.7f, cy - h * 0.3f)
                cv.drawPath(path, p)
            }
            PIN -> {
                cv.drawCircle(cx, cy - h * 0.35f, h * 0.38f, p)
                cv.drawLine(cx, cy + h * 0.03f, cx, cy + h, p)
            }
            EDIT -> {
                cv.drawLine(cx, cy - h * 0.8f, cx, cy + h * 0.8f, p)
                cv.drawLine(cx - h * 0.3f, cy - h * 0.8f, cx + h * 0.3f, cy - h * 0.8f, p)
                cv.drawLine(cx - h * 0.3f, cy + h * 0.8f, cx + h * 0.3f, cy + h * 0.8f, p)
                cv.drawLine(cx - h * 0.95f, cy, cx - h * 0.55f, cy - h * 0.3f, p)
                cv.drawLine(cx - h * 0.95f, cy, cx - h * 0.55f, cy + h * 0.3f, p)
                cv.drawLine(cx + h * 0.95f, cy, cx + h * 0.55f, cy - h * 0.3f, p)
                cv.drawLine(cx + h * 0.95f, cy, cx + h * 0.55f, cy + h * 0.3f, p)
            }
            MORE -> {
                p.style = Paint.Style.FILL
                for (i in -1..1) cv.drawCircle(cx + i * h * 0.6f, cy, s * 0.07f, p)
            }
            ONEHAND -> {
                rect.set(cx - h * 0.55f, cy - h, cx + h * 0.55f, cy + h)
                cv.drawRoundRect(rect, s * 0.08f, s * 0.08f, p)
                rect.set(cx - h * 0.35f, cy + h * 0.1f, cx + h * 0.35f, cy + h * 0.7f)
                cv.drawRect(rect, p)
            }
            RESIZE -> {
                rect.set(cx - h, cy - h * 0.55f, cx + h, cy + h * 0.55f)
                cv.drawRoundRect(rect, s * 0.06f, s * 0.06f, p)
                cv.drawLine(cx, cy - h * 0.35f, cx, cy + h * 0.35f, p)
                cv.drawLine(cx, cy - h * 0.35f, cx - h * 0.2f, cy - h * 0.15f, p)
                cv.drawLine(cx, cy - h * 0.35f, cx + h * 0.2f, cy - h * 0.15f, p)
                cv.drawLine(cx, cy + h * 0.35f, cx - h * 0.2f, cy + h * 0.15f, p)
                cv.drawLine(cx, cy + h * 0.35f, cx + h * 0.2f, cy + h * 0.15f, p)
            }
            THEME -> {
                cv.drawCircle(cx, cy, h * 0.85f, p)
                p.style = Paint.Style.FILL
                rect.set(cx - h * 0.85f, cy - h * 0.85f, cx + h * 0.85f, cy + h * 0.85f)
                cv.drawArc(rect, 90f, 180f, true, p)
            }
            SEARCH -> {
                cv.drawCircle(cx - h * 0.15f, cy - h * 0.15f, h * 0.55f, p)
                cv.drawLine(cx + h * 0.25f, cy + h * 0.25f, cx + h * 0.8f, cy + h * 0.8f, p)
            }
            SEND -> {
                path.moveTo(cx - h * 0.8f, cy - h * 0.7f)
                path.lineTo(cx + h * 0.85f, cy)
                path.lineTo(cx - h * 0.8f, cy + h * 0.7f)
                path.lineTo(cx - h * 0.45f, cy)
                path.close()
                cv.drawPath(path, p)
            }
            NEXT -> {
                cv.drawLine(cx - h * 0.8f, cy, cx + h * 0.8f, cy, p)
                cv.drawLine(cx + h * 0.8f, cy, cx + h * 0.3f, cy - h * 0.5f, p)
                cv.drawLine(cx + h * 0.8f, cy, cx + h * 0.3f, cy + h * 0.5f, p)
            }
            DONE -> {
                path.moveTo(cx - h * 0.75f, cy)
                path.lineTo(cx - h * 0.2f, cy + h * 0.55f)
                path.lineTo(cx + h * 0.8f, cy - h * 0.5f)
                cv.drawPath(path, p)
            }
            UNDO, REDO -> {
                val dir = if (type == UNDO) 1f else -1f
                rect.set(cx - h * 0.7f, cy - h * 0.55f, cx + h * 0.7f, cy + h * 0.75f)
                if (type == UNDO) cv.drawArc(rect, 200f, 250f, false, p) else cv.drawArc(rect, 90f, 250f, false, p)
                val ax = cx - dir * h * 0.62f
                val ay = cy - h * 0.2f
                cv.drawLine(ax, ay, ax - dir * h * 0.05f, ay - h * 0.45f, p)
                cv.drawLine(ax, ay, ax + dir * h * 0.42f, ay - h * 0.1f, p)
            }
            TRASH -> {
                cv.drawLine(cx - h * 0.8f, cy - h * 0.55f, cx + h * 0.8f, cy - h * 0.55f, p)
                cv.drawLine(cx - h * 0.25f, cy - h * 0.8f, cx + h * 0.25f, cy - h * 0.8f, p)
                path.moveTo(cx - h * 0.6f, cy - h * 0.55f)
                path.lineTo(cx - h * 0.45f, cy + h * 0.85f)
                path.lineTo(cx + h * 0.45f, cy + h * 0.85f)
                path.lineTo(cx + h * 0.6f, cy - h * 0.55f)
                cv.drawPath(path, p)
            }
            KEYBOARD -> {
                rect.set(cx - h, cy - h * 0.65f, cx + h, cy + h * 0.65f)
                cv.drawRoundRect(rect, s * 0.08f, s * 0.08f, p)
                p.style = Paint.Style.FILL
                for (i in 0..3) cv.drawCircle(cx - h * 0.6f + i * h * 0.4f, cy - h * 0.2f, s * 0.04f, p)
                p.style = Paint.Style.STROKE
                cv.drawLine(cx - h * 0.4f, cy + h * 0.3f, cx + h * 0.4f, cy + h * 0.3f, p)
            }
            KB_HIDE -> {
                rect.set(cx - h, cy - h * 0.85f, cx + h, cy + h * 0.25f)
                cv.drawRoundRect(rect, s * 0.08f, s * 0.08f, p)
                p.style = Paint.Style.FILL
                for (i in 0..3) cv.drawCircle(cx - h * 0.6f + i * h * 0.4f, cy - h * 0.5f, s * 0.04f, p)
                p.style = Paint.Style.STROKE
                cv.drawLine(cx - h * 0.45f, cy - h * 0.12f, cx + h * 0.45f, cy - h * 0.12f, p)
                cv.drawLine(cx - h * 0.3f, cy + h * 0.55f, cx, cy + h * 0.85f, p)
                cv.drawLine(cx + h * 0.3f, cy + h * 0.55f, cx, cy + h * 0.85f, p)
            }
            MIC -> {
                rect.set(cx - h * 0.32f, cy - h, cx + h * 0.32f, cy + h * 0.25f)
                cv.drawRoundRect(rect, h * 0.32f, h * 0.32f, p)
                rect.set(cx - h * 0.62f, cy - h * 0.45f, cx + h * 0.62f, cy + h * 0.55f)
                cv.drawArc(rect, 0f, 180f, false, p)
                cv.drawLine(cx, cy + h * 0.55f, cx, cy + h * 0.9f, p)
            }
            IMAGE -> {
                rect.set(cx - h, cy - h * 0.75f, cx + h, cy + h * 0.75f)
                cv.drawRoundRect(rect, h * 0.18f, h * 0.18f, p)
                path.moveTo(cx - h * 0.75f, cy + h * 0.5f)
                path.lineTo(cx - h * 0.2f, cy - h * 0.1f)
                path.lineTo(cx + h * 0.15f, cy + h * 0.25f)
                path.lineTo(cx + h * 0.4f, cy + h * 0.02f)
                path.lineTo(cx + h * 0.75f, cy + h * 0.5f)
                cv.drawPath(path, p)
                cv.drawCircle(cx + h * 0.4f, cy - h * 0.38f, h * 0.13f, p)
            }
            SUGGEST -> {
                rect.set(cx - h, cy - h * 0.5f, cx + h, cy + h * 0.5f)
                cv.drawRoundRect(rect, h * 0.2f, h * 0.2f, p)
                cv.drawLine(cx - h * 0.33f, cy - h * 0.2f, cx - h * 0.33f, cy + h * 0.2f, p)
                cv.drawLine(cx + h * 0.33f, cy - h * 0.2f, cx + h * 0.33f, cy + h * 0.2f, p)
            }
            VIBRATE -> {
                rect.set(cx - h * 0.38f, cy - h * 0.8f, cx + h * 0.38f, cy + h * 0.8f)
                cv.drawRoundRect(rect, h * 0.14f, h * 0.14f, p)
                cv.drawLine(cx - h * 0.66f, cy - h * 0.4f, cx - h * 0.66f, cy + h * 0.4f, p)
                cv.drawLine(cx + h * 0.66f, cy - h * 0.4f, cx + h * 0.66f, cy + h * 0.4f, p)
                cv.drawLine(cx - h * 0.92f, cy - h * 0.22f, cx - h * 0.92f, cy + h * 0.22f, p)
                cv.drawLine(cx + h * 0.92f, cy - h * 0.22f, cx + h * 0.92f, cy + h * 0.22f, p)
            }
            STYLE -> {
                rect.set(cx - h, cy - h * 0.8f, cx + h * 0.3f, cy + h * 0.3f)
                cv.drawRoundRect(rect, s * 0.06f, s * 0.06f, p)
                rect.set(cx - h * 0.3f, cy - h * 0.3f, cx + h, cy + h * 0.8f)
                cv.drawRoundRect(rect, s * 0.06f, s * 0.06f, p)
            }
            BACK -> {
                path.moveTo(cx + h * 0.3f, cy - h * 0.7f)
                path.lineTo(cx - h * 0.4f, cy)
                path.lineTo(cx + h * 0.3f, cy + h * 0.7f)
                cv.drawPath(path, p)
            }
            CLOCK -> {
                cv.drawCircle(cx, cy, h, p)
                cv.drawLine(cx, cy, cx, cy - h * 0.6f, p)
                cv.drawLine(cx, cy, cx + h * 0.45f, cy + h * 0.2f, p)
            }
        }
        p.style = Paint.Style.FILL
    }
}

class IconView(c: Context, var type: Int, var color: Int, private val sizeDp: Float = 22f) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        Icon.draw(canvas, type, width / 2f, height / 2f, context.dpf(sizeDp), color, p)
    }
}

fun Context.iconButton(type: Int, color: Int, onClick: () -> Unit): View {
    val v = IconView(this, type, color)
    v.setOnClickListener { onClick() }
    v.isClickable = true
    v.background = null
    return v
}

fun Context.centerText(s: String, sp: Float, color: Int): TextView {
    val t = tv(s, sp, color)
    t.gravity = Gravity.CENTER
    return t
}
