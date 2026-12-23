package com.gin.ginboard

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout

object EmojiAll {
    val list: List<String> by lazy {
        val base = EmojiData.CATS.flatMap { it.second }.filter { it.isNotEmpty() }
        val seen = base.map { EmojiSearch.norm(it) }.toHashSet()
        val extra = EmojiWords.VI.map { it.substringBefore('\t') }.filter { seen.add(EmojiSearch.norm(it)) }
        base + extra
    }
}

fun recentEmoji(c: Context): List<String> =
    P.s(c, "recentEmoji", "").split(" ").filter { it.isNotEmpty() }

fun addRecentEmoji(c: Context, e: String) {
    val l = recentEmoji(c).toMutableList()
    l.remove(e)
    l.add(0, e)
    P.putRaw(c, "recentEmoji", l.take(32).joinToString(" "))
}

class EmojiSearchBar(
    c: Context,
    private val th: Theme,
    private val onPick: (String) -> Unit,
    private val onClose: () -> Unit
) : LinearLayout(c) {
    private val query = c.tv("", 15f, th.text)
    private val row = LinearLayout(c)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(th.bar)
        addView(IconView(c, Icon.SEARCH, th.sub, 18f), lp(c.dp(40), MATCH))
        query.maxLines = 1
        query.ellipsize = TextUtils.TruncateAt.START
        query.maxWidth = c.dp(120)
        addView(query, lp(WRAP, WRAP))
        row.orientation = HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val hs = HorizontalScrollView(c)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(row, lp(WRAP, MATCH))
        addView(hs, lp(0, MATCH, 1f).apply { leftMargin = c.dp(8) })
        val close = c.centerText("✕", 18f, th.text)
        close.setOnClickListener { onClose() }
        addView(close, lp(c.dp(44), MATCH))
    }

    fun update(q: String) {
        if (q.isEmpty()) {
            query.text = context.tr("Tìm emoji…", "Search emoji…")
            query.setTextColor(th.sub)
        } else {
            query.text = q
            query.setTextColor(th.text)
        }
        row.removeAllViews()
        val res = if (q.isBlank()) recentEmoji(context) else EmojiSearch.search(q, EmojiAll.list, 40)
        if (res.isEmpty() && q.isNotBlank()) {
            row.addView(context.tv(context.tr("Không thấy", "No match"), 14f, th.sub))
            return
        }
        for (e in res) {
            val t = context.centerText(e, 24f, th.text)
            t.setOnClickListener { onPick(e) }
            row.addView(t, lp(context.dp(44), MATCH))
        }
    }
}
