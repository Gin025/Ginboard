package com.gin.ginboard

class Key(
    val label: String,
    val code: Int = CHAR,
    val w: Float = 1f,
    val hint: String? = null,
    val alts: List<String> = emptyList(),
    val icon: Int = 0
) {
    var x = 0f
    var y = 0f
    var kw = 0f
    var kh = 0f
    val special: Boolean get() = code != CHAR && code != SPACE

    companion object {
        const val CHAR = 0
        const val SHIFT = -1
        const val DEL = -2
        const val ENTER = -3
        const val SPACE = -4
        const val SYM = -5
        const val ABC = -6
        const val SYM2 = -7
        const val LANG = -8
        const val SPACER = -100
    }
}

object Layouts {
    const val LETTERS = 0
    const val SYM1 = 1
    const val SYM2 = 2

    private val ALTS = mapOf(
        "a" to "à á ả ã ạ â ă",
        "e" to "è é ẻ ẽ ẹ ê",
        "i" to "ì í ỉ ĩ ị",
        "o" to "ò ó ỏ õ ọ ô ơ",
        "u" to "ù ú ủ ũ ụ ư",
        "y" to "ỳ ý ỷ ỹ ỵ",
        "d" to "đ",
        "c" to "ç",
        "n" to "ñ",
        "s" to "ß $",
        "." to ", ? ! ' \" : ; - …",
        "," to "; : ' \"",
        "1" to "¹ ½ ⅓ ¼",
        "2" to "² ⅔",
        "3" to "³ ¾",
        "0" to "° ∅",
        "-" to "_ — –",
        "/" to "\\ |",
        "?" to "¿",
        "!" to "¡",
        "$" to "₫ € £ ¥ ¢",
        "%" to "‰",
        "(" to "[ { <",
        ")" to "] } >",
        "'" to "‘ ’ `",
        "\"" to "“ ” « »",
        "*" to "★ †",
        "=" to "≠ ≈ ±"
    )

    fun altsFor(label: String, hint: String?): List<String> {
        val l = ALTS[label.lowercase()]?.split(" ")?.filter { it.isNotEmpty() } ?: emptyList()
        return if (hint != null) listOf(hint) + l else l
    }

    private fun row(chars: String, hints: String? = null): MutableList<Key> {
        val parts = chars.split(" ").filter { it.isNotEmpty() }
        val h = hints?.split(" ")
        return parts.mapIndexed { i, c ->
            val hint = h?.getOrNull(i)
            Key(c, Key.CHAR, 1f, hint, altsFor(c, hint))
        }.toMutableList()
    }

    private fun bottom(firstLabel: String, firstCode: Int): List<Key> = listOf(
        Key(firstLabel, firstCode, 1.45f),
        Key(",", Key.CHAR, 1f, null, altsFor(",", null)),
        Key("", Key.LANG, 1f, icon = Icon.GLOBE),
        Key(" ", Key.SPACE, 4.1f),
        Key(".", Key.CHAR, 1f, null, altsFor(".", null)),
        Key("", Key.ENTER, 1.45f, icon = Icon.ENTER)
    )

    fun build(page: Int, numRow: Boolean): List<List<Key>> {
        val rows = ArrayList<List<Key>>()
        when (page) {
            LETTERS -> {
                if (numRow) rows.add(row("1 2 3 4 5 6 7 8 9 0"))
                rows.add(row("q w e r t y u i o p", if (numRow) null else "1 2 3 4 5 6 7 8 9 0"))
                val r2 = row("a s d f g h j k l", if (numRow) null else "@ # $ _ & - + ( )")
                r2.add(0, Key("", Key.SPACER, 0.5f))
                r2.add(Key("", Key.SPACER, 0.5f))
                rows.add(r2)
                val r3 = row("z x c v b n m", if (numRow) null else "* \" ' : ; ! ?")
                r3.add(0, Key("", Key.SHIFT, 1.5f, icon = Icon.SHIFT))
                r3.add(Key("", Key.DEL, 1.5f, icon = Icon.DEL))
                rows.add(r3)
                rows.add(bottom("!#1", Key.SYM))
            }
            SYM1 -> {
                rows.add(row("1 2 3 4 5 6 7 8 9 0"))
                rows.add(row("+ × ÷ = / _ < > [ ]"))
                rows.add(row("! @ # $ % ^ & * ( )"))
                val r3 = row("- ' \" : ; , ?")
                r3.add(0, Key("1/2", Key.SYM2, 1.5f))
                r3.add(Key("", Key.DEL, 1.5f, icon = Icon.DEL))
                rows.add(r3)
                rows.add(bottom("ABC", Key.ABC))
            }
            else -> {
                rows.add(row("` ~ \\ | { } € £ ¥ ₫"))
                rows.add(row("° • ○ ● □ ■ ♤ ♡ ◇ ♧"))
                rows.add(row("☆ ▪ ¤ 《 》 ¡ ¿ © ® ™"))
                val r3 = row("… ¶ § ✓ ∞ ≈ ≠")
                r3.add(0, Key("2/2", Key.SYM, 1.5f))
                r3.add(Key("", Key.DEL, 1.5f, icon = Icon.DEL))
                rows.add(r3)
                rows.add(bottom("ABC", Key.ABC))
            }
        }
        return rows
    }
}
