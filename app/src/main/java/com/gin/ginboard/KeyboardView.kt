package com.gin.ginboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import kotlin.math.abs

interface KbListener {
    fun onChar(k: Key, text: String)
    fun onSpecial(k: Key)
    fun onDeleteRepeat()
    fun onDeleteWord() {}
    fun onCursor(steps: Int)
    fun onSpaceSwipe()
    fun onSpaceLong()
    fun feedback(k: Key)
}

class KeyboardView(c: Context, private val l: KbListener) : View(c) {
    var theme: Theme = Theme.of(c)
    var rowCount = 5
    var keyHdp = 52
    var preview = true
    var bgImage = false
    var spaceMode = "cursor"
    var delSwipe = false
    private var delWordFired = false
    private var delRepeating = false
    var spaceLongLang = true
    var spaceLabel = ""
        set(v) {
            field = v
            invalidate()
        }
    var enterIcon = Icon.ENTER
        set(v) {
            field = v
            invalidate()
        }
    var enterLabel: String? = null
        set(v) {
            field = v
            invalidate()
        }
    var shift = 0
        set(v) {
            field = v
            invalidate()
        }
    var rows: List<List<Key>> = emptyList()
        set(v) {
            field = v
            layoutKeys()
            invalidate()
        }

    private val dp = c.resources.displayMetrics.density
    private val sp = minOf(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f, c.resources.displayMetrics), 1.1f * dp)
    private val padH = 3 * dp
    private val padV = 6 * dp
    private val gapH get() = theme.gapH
    private val gapV get() = theme.gapV
    private val radius get() = theme.radius
    private val shadowOff = 1.5f * dp
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val iconP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * dp
    }
    private val r = RectF()
    private val fm = Paint.FontMetrics()

    private var active: Key? = null
    private var activeId = -1
    private var longFired = false
    private var spaceStartX = 0f
    private var spaceLastX = 0f
    private var spaceMoved = false
    private var spaceSwiped = false
    private val h = Handler(Looper.getMainLooper())
    private val longR = Runnable { onLong() }
    private val repeatR = object : Runnable {
        override fun run() {
            if (!delRepeating && delSwipe) l.onSpecial(active ?: return)
            delRepeating = true
            l.onDeleteRepeat()
            h.postDelayed(this, 55)
        }
    }

    private var previewWin: PopupWindow? = null
    private var previewTv: TextView? = null
    private val closePreview = Runnable { previewWin?.dismiss() }
    private var altWin: PopupWindow? = null
    private val altCells = ArrayList<TextView>()
    private var altItems: List<String> = emptyList()
    private var altX0 = 0f
    private var altY0 = 0f
    private var altCellW = 0f
    private var altCellH = 0f
    private var altCols = 1
    private var altRows = 1
    private var altSel = 0

    fun totalHeight(): Int = (rowCount * keyHdp * dp + padV * 2).toInt()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), totalHeight())
    }

    override fun onSizeChanged(w: Int, hh: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, hh, ow, oh)
        layoutKeys()
    }

    private fun layoutKeys() {
        if (width == 0 || rows.isEmpty()) return
        val rowH = (height - padV * 2) / rows.size
        var y = padV
        for (row in rows) {
            val tot = row.sumOf { it.w.toDouble() }.toFloat().coerceAtLeast(1f)
            val unit = (width - padH * 2) / tot
            var x = padH
            for (k in row) {
                k.x = x
                k.y = y
                k.kw = unit * k.w
                k.kh = rowH
                x += k.kw
            }
            y += rowH
        }
    }

    private fun isLetter(s: String) = s.length == 1 && s[0].isLetter()

    private fun display(k: Key): String = if (shift > 0) k.upper else k.label

    override fun onDraw(cv: Canvas) {
        super.onDraw(cv)
        if (!bgImage) cv.drawColor(theme.bg)
        for (i in rows.indices) for (j in rows[i].indices) {
            val k = rows[i][j]
            if (k.code == Key.SPACER) continue
            r.set(k.x + gapH, k.y + gapV / 2, k.x + k.kw - gapH, k.y + k.kh - gapV / 2)
            val boxed = theme.keyBoxes || k.code == Key.SPACE || k === active
            if (theme.shadow && k !== active && boxed) {
                fill.color = if (theme.dark) 0x66000000 else 0x33000000
                r.offset(0f, shadowOff)
                cv.drawRoundRect(r, radius, radius, fill)
                r.offset(0f, -shadowOff)
            }
            fill.color = when {
                k === active -> theme.pressed
                k.code == Key.ENTER && theme.enterColored -> theme.accent
                k.code == Key.ENTER -> theme.special
                k.special -> theme.special
                else -> theme.key
            }
            if (boxed) cv.drawRoundRect(r, radius, radius, fill)
            if (theme.border != 0) {
                border.color = theme.border
                cv.drawRoundRect(r, radius, radius, border)
            }
            val cx = r.centerX()
            val cy = r.centerY()
            val fg = when {
                k.code == Key.ENTER && theme.border != 0 -> 0xFF000000.toInt()
                k.code == Key.ENTER && theme.enterColored -> 0xFFFFFFFF.toInt()
                k.code == Key.ENTER && !theme.keyBoxes && (enterLabel != null || enterIcon != Icon.ENTER) -> theme.select
                else -> theme.text
            }
            if (k.code == Key.ENTER && enterLabel != null) {
                drawText(cv, enterLabel!!, cx, cy, 14f * theme.fontScale, fg, false)
                continue
            }
            if (k.icon != 0) {
                val type = if (k.code == Key.SHIFT) {
                    when (shift) {
                        1 -> Icon.SHIFT_ON
                        2 -> Icon.CAPS
                        else -> Icon.SHIFT
                    }
                } else if (k.code == Key.ENTER) enterIcon else k.icon
                val col = when {
                    k.code == Key.SHIFT && shift == 2 -> theme.caps
                    k.code == Key.SHIFT && shift == 1 && theme.samsung -> theme.select
                    else -> fg
                }
                val drawType = if (theme.samsung && k.code == Key.SHIFT && type == Icon.SHIFT_ON) Icon.SHIFT else type
                Icon.draw(cv, drawType, cx, cy, (if (theme.samsung) 16 else 18) * dp, col, iconP)
                continue
            }
            if (k.code == Key.SPACE) {
                drawText(cv, spaceLabel, cx, cy, 12f, theme.sub, false)
                continue
            }
            val label = display(k)
            if (k.second.isNotEmpty()) {
                val lh = 6.5f * dp
                drawText(cv, k.first, cx, cy - lh, 11f * theme.fontScale, fg, false)
                drawText(cv, k.second, cx, cy + lh, 11f * theme.fontScale, fg, false)
                continue
            }
            val big = label.length == 1 || (label.length == 2 && !label[0].isLetterOrDigit())
            val digitRow = label.length == 1 && label[0].isDigit() && k.hint == null
            val size = when {
                !big -> if (theme.samsung) 14f else 15f
                theme.samsung && digitRow -> 18f
                theme.samsung -> 20f
                else -> 22f
            }
            val cyText = if (theme.samsung && k.hint != null && theme.hints) cy + 1.5f * dp else cy
            drawText(cv, label, cx, cyText, size * theme.fontScale, fg, false)
            if (k.hint != null && theme.hints) {
                text.textSize = (if (theme.samsung) 9.5f else 11f) * sp
                text.color = theme.sub
                text.typeface = if (theme.samsung) Typeface.DEFAULT else Typeface.MONOSPACE
                val hx = r.right - (if (theme.samsung) 6 else 7) * dp
                val hy = r.top + (if (theme.samsung) 11 else 13) * dp
                cv.drawText(k.hint, hx, hy, text)
            }
        }
    }

    private fun drawText(cv: Canvas, s: String, cx: Float, cy: Float, size: Float, color: Int, bold: Boolean) {
        text.textSize = size * sp
        text.color = color
        text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        if (s.length > 1) {
            val w = text.measureText(s)
            val room = r.width() - 4 * dp
            if (w > room && room > 0) text.textSize *= room / w
        }
        text.getFontMetrics(fm)
        cv.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, text)
    }

    private fun keyAt(x: Float, y: Float): Key? {
        if (rows.isEmpty()) return null
        var row = rows.firstOrNull { it.isNotEmpty() && y >= it[0].y && y < it[0].y + it[0].kh }
        if (row == null) row = if (y < rows.first()[0].y) rows.first() else rows.last()
        for (k in row) {
            if (x >= k.x && x < k.x + k.kw) {
                return if (k.code == Key.SPACER) nearest(row, x) else k
            }
        }
        return nearest(row, x)
    }

    private fun nearest(row: List<Key>, x: Float): Key? =
        row.filter { it.code != Key.SPACER }.minByOrNull { abs(it.x + it.kw / 2 - x) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val k = keyAt(e.getX(i), e.getY(i)) ?: return true
                if (active != null) release(true)
                press(k, e.getPointerId(i), e.getX(i))
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(activeId)
                if (i >= 0) move(e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (e.getPointerId(e.actionIndex) == activeId) release(true)
            }
            MotionEvent.ACTION_CANCEL -> release(false)
        }
        return true
    }

    private fun press(k: Key, id: Int, x: Float) {
        active = k
        activeId = id
        longFired = false
        delWordFired = false
        delRepeating = false
        spaceMoved = false
        spaceSwiped = false
        spaceStartX = x
        spaceLastX = x
        l.feedback(k)
        invalidate()
        when (k.code) {
            Key.CHAR -> {
                if (preview) showPreview(k)
                if (k.alts.isNotEmpty()) h.postDelayed(longR, 330)
            }
            Key.SPACE -> if (spaceLongLang) h.postDelayed(longR, 600)
            Key.DEL -> {
                if (!delSwipe) l.onSpecial(k)
                h.postDelayed(repeatR, 400)
            }
        }
    }

    private fun move(x: Float, y: Float) {
        val k = active ?: return
        if (k.code == Key.DEL && delSwipe && !delWordFired && !delRepeating && x < spaceStartX - 36 * dp) {
            delWordFired = true
            h.removeCallbacks(repeatR)
            l.onDeleteWord()
            return
        }
        if (altWin?.isShowing == true) {
            selectAlt(x, y)
            return
        }
        if (k.code == Key.SPACE && spaceMode == "lang") {
            if (!spaceMoved && abs(x - spaceStartX) > 16 * dp) {
                spaceMoved = true
                h.removeCallbacks(longR)
            }
            if (spaceMoved && !spaceSwiped && abs(x - spaceStartX) > 48 * dp) {
                spaceSwiped = true
                l.onSpaceSwipe()
            }
            return
        }
        if (k.code == Key.SPACE && spaceMode == "cursor") {
            val step = 11 * dp
            if (!spaceMoved && abs(x - spaceStartX) > 16 * dp) {
                spaceMoved = true
                spaceLastX = x
                h.removeCallbacks(longR)
            }
            if (spaceMoved) {
                val n = ((x - spaceLastX) / step).toInt()
                if (n != 0) {
                    l.onCursor(n)
                    spaceLastX += n * step
                }
            }
        }
    }

    private fun release(fire: Boolean) {
        val k = active ?: return
        h.removeCallbacks(longR)
        h.removeCallbacks(repeatR)
        hidePreview()
        val altShowing = altWin?.isShowing == true
        if (fire) {
            if (altShowing) {
                val s = altItems.getOrNull(altSel)
                hideAlts()
                if (s != null) l.onChar(k, if (shift > 0 && isLetter(s)) s.uppercase() else s)
            } else if (!longFired) {
                when (k.code) {
                    Key.CHAR -> l.onChar(k, display(k))
                    Key.DEL -> if (delSwipe && !delWordFired && !delRepeating) l.onSpecial(k)
                    Key.SPACE -> if (!spaceMoved) l.onSpecial(k)
                    Key.SPACER -> {}
                    else -> l.onSpecial(k)
                }
            }
        } else {
            hideAlts()
        }
        active = null
        activeId = -1
        invalidate()
    }

    private fun onLong() {
        val k = active ?: return
        longFired = true
        if (k.code == Key.SPACE) {
            l.onSpaceLong()
        } else if (k.alts.isNotEmpty()) {
            hidePreview()
            showAlts(k)
        }
    }

    private fun winLoc(): IntArray {
        val loc = IntArray(2)
        getLocationInWindow(loc)
        return loc
    }

    private fun popup(win: PopupWindow, x: Int, y: Int) {
        if (windowToken == null) return
        try {
            win.showAtLocation(this, Gravity.NO_GRAVITY, x, y)
        } catch (e: WindowManager.BadTokenException) {
            warn("key popup", e)
        }
    }

    private fun showPreview(k: Key) {
        val loc = winLoc()
        val pw = maxOf(k.kw * 1.15f, 44 * dp).toInt()
        val ph = (k.kh * 1.25f).toInt()
        val x = (loc[0] + k.x + k.kw / 2 - pw / 2).toInt()
        val y = (loc[1] + k.y - ph + 2 * dp).toInt()
        val win = previewWin ?: PopupWindow(context).also {
            val tv = TextView(context)
            tv.gravity = Gravity.CENTER
            tv.textSize = 26f
            tv.setTextColor(theme.text)
            tv.background = roundBg(theme.popup, radius)
            it.contentView = tv
            it.setBackgroundDrawable(null)
            it.isClippingEnabled = false
            it.isTouchable = false
            it.animationStyle = 0
            previewTv = tv
            previewWin = it
        }
        h.removeCallbacks(closePreview)
        previewTv?.text = display(k)
        previewTv?.visibility = VISIBLE
        if (win.isShowing) win.update(x, y, pw, ph) else {
            win.width = pw
            win.height = ph
            popup(win, x, y)
        }
    }

    private fun hidePreview() {
        if (previewWin?.isShowing != true) return
        previewTv?.visibility = INVISIBLE
        h.removeCallbacks(closePreview)
        h.postDelayed(closePreview, 500)
    }

    private fun showAlts(k: Key) {
        val items = k.alts.map { if (shift > 0 && isLetter(it)) it.uppercase() else it }
        altItems = items
        val loc = winLoc()
        altCols = minOf(items.size, 9)
        altRows = (items.size + altCols - 1) / altCols
        altCellW = maxOf(minOf(k.kw * 0.95f, (width - padH * 2) / altCols), 30 * dp)
        altCellH = k.kh * 0.95f
        val pw = (altCellW * altCols).toInt()
        val ph = (altCellH * altRows).toInt()
        var vx = k.x + k.kw / 2 - altCellW / 2
        vx = vx.coerceAtMost(width - pw - padH).coerceAtLeast(padH)
        altX0 = vx
        altY0 = k.y - ph + 2 * dp
        val grid = LinearLayout(context)
        grid.orientation = LinearLayout.VERTICAL
        grid.background = roundBg(theme.popup, radius)
        altCells.clear()
        repeat(items.size) { altCells.add(TextView(context)) }
        for (row in altRows - 1 downTo 0) {
            val line = LinearLayout(context)
            line.orientation = LinearLayout.HORIZONTAL
            for (col in 0 until altCols) {
                val idx = row * altCols + col
                val t: TextView
                if (idx < items.size) {
                    t = altCells[idx]
                    t.text = items[idx]
                    t.gravity = Gravity.CENTER
                    t.textSize = 20f * theme.fontScale
                    t.setTextColor(theme.text)
                } else {
                    t = TextView(context)
                }
                line.addView(t, LinearLayout.LayoutParams(altCellW.toInt(), altCellH.toInt()))
            }
            grid.addView(line)
        }
        val win = PopupWindow(grid, pw, ph, false)
        win.isClippingEnabled = false
        win.isTouchable = false
        win.animationStyle = 0
        altWin = win
        altSel = 0
        paintAlts()
        popup(win, (loc[0] + vx).toInt(), (loc[1] + altY0).toInt())
    }

    private fun selectAlt(x: Float, y: Float) {
        val col = ((x - altX0) / altCellW).toInt().coerceIn(0, altCols - 1)
        val rowFromTop = ((y - altY0) / altCellH).toInt().coerceIn(0, altRows - 1)
        val row = altRows - 1 - rowFromTop
        val i = (row * altCols + col).coerceIn(0, altItems.size - 1)
        if (i != altSel) {
            altSel = i
            paintAlts()
        }
    }

    private fun paintAlts() {
        altCells.forEachIndexed { i, t ->
            if (i == altSel) {
                t.background = roundBg(theme.select, radius)
                t.setTextColor(0xFFFFFFFF.toInt())
            } else {
                t.background = null
                t.setTextColor(theme.text)
            }
        }
    }

    private fun hideAlts() {
        altWin?.dismiss()
        altWin = null
    }

    fun cancelAll() {
        h.removeCallbacksAndMessages(null)
        previewWin?.dismiss()
        hideAlts()
        active = null
        activeId = -1
        invalidate()
    }

    override fun onDetachedFromWindow() {
        cancelAll()
        super.onDetachedFromWindow()
    }
}
