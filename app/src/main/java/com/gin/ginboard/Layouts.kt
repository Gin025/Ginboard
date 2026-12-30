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
    val special = code != CHAR && code != SPACE
    val upper = if (label.length == 1 && label[0].isLetter()) label.uppercase() else label
    val first = label.substringBefore('\n')
    val second = label.substringAfter('\n', "")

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
        const val EMOJI = -9
        const val NUM = -10
        const val SPACER = -100
    }
}

object Layouts {
    const val LETTERS = 0
    const val SYM1 = 1
    const val SYM2 = 2
    const val NUMPAD = 3

    private val ALTS = mapOf(
        "a" to "à á ả ã ạ ă ằ ắ ẳ ẵ ặ â ầ ấ ẩ ẫ ậ",
        "e" to "è é ẻ ẽ ẹ ê ề ế ể ễ ệ",
        "i" to "ì í ỉ ĩ ị",
        "o" to "ò ó ỏ õ ọ ô ồ ố ổ ỗ ộ ơ ờ ớ ở ỡ ợ",
        "u" to "ù ú ủ ũ ụ ư ừ ứ ử ữ ự",
        "y" to "ỳ ý ỷ ỹ ỵ",
        "d" to "đ",
        "c" to "ç",
        "n" to "ñ",
        "s" to "ß $",
        "." to ", ? ! ' \" : ; - …",
        "!" to "? , ' \" : ; - … ¡",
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

    private fun bottom(firstLabel: String, firstCode: Int, comma: String, style: String, emojiKey: Boolean, third: Key?): List<Key> {
        if (style == "samsung") {
            val punct = if (comma != ",") comma else "!"
            return listOf(
                Key(firstLabel, firstCode, 1.5f),
                Key(punct, Key.CHAR, 1f, null, altsFor(if (punct == "!") "!" else ",", null)),
                Key(" ", Key.SPACE, 5f),
                Key(".", Key.CHAR, 1f, null, altsFor(".", null)),
                Key("", Key.ENTER, 1.5f, icon = Icon.ENTER)
            )
        }
        val l = mutableListOf(
            Key(firstLabel, firstCode, 1.5f),
            Key(comma, Key.CHAR, 1f, null, altsFor(",", null))
        )
        if (third != null) l.add(third)
        if (emojiKey) l.add(Key("", Key.EMOJI, 1f, icon = Icon.EMOJI))
        l.add(Key(" ", Key.SPACE, if (emojiKey) 4f else 5f))
        l.add(Key(".", Key.CHAR, 1f, null, altsFor(".", null)))
        l.add(Key("", Key.ENTER, 1.5f, icon = Icon.ENTER))
        return l
    }

    const val HINT1 = "+ × ÷ = / _ < > [ ]"
    const val HINT2 = "! @ # $ % ^ & * ("
    const val HINT3 = "- ' \" : ; , ?"

    fun build(
        page: Int, numRow: Boolean, comma: String = ",", emojiKey: Boolean = true,
        style: String = "samsung", hints: Boolean = true
    ): List<List<Key>> {
        val rows = ArrayList<List<Key>>()
        val symLabel = if (style == "samsung") "!#1" else "?123"
        when (page) {
            LETTERS -> {
                if (numRow) rows.add(row("1 2 3 4 5 6 7 8 9 0"))
                val h1 = if (!numRow) "1 2 3 4 5 6 7 8 9 0" else if (hints) HINT1 else null
                rows.add(row("q w e r t y u i o p", h1))
                val r2 = row("a s d f g h j k l", if (hints) HINT2 else null)
                r2.add(0, Key("", Key.SPACER, 0.5f))
                r2.add(Key("", Key.SPACER, 0.5f))
                rows.add(r2)
                val r3 = row("z x c v b n m", if (hints) HINT3 else null)
                r3.add(0, Key("", Key.SHIFT, 1.5f, icon = Icon.SHIFT))
                r3.add(Key("", Key.DEL, 1.5f, icon = Icon.DEL))
                rows.add(r3)
                rows.add(bottom(symLabel, Key.SYM, comma, style, emojiKey, null))
            }
            SYM1 -> if (true) {
                rows.add(row("1 2 3 4 5 6 7 8 9 0"))
                rows.add(row("+ × ÷ = / _ < > [ ]"))
                rows.add(row("! @ # đ % ^ & * ( )"))
                val r3 = row("- ' \" : ; , ?")
                r3.add(0, Key("=\\<", Key.SYM2, 1.5f))
                r3.add(Key("", Key.DEL, 1.5f, icon = Icon.DEL))
                rows.add(r3)
                rows.add(listOf(
                    Key("ABC", Key.ABC, 1.5f), k(","), Key("12\n34", Key.NUM, 1f),
                    Key(" ", Key.SPACE, 4f), k("."), Key("", Key.ENTER, 1.5f, icon = Icon.ENTER)
                ))
            } else {
                rows.add(row("1 2 3 4 5 6 7 8 9 0"))
                rows.add(row("@ # $ % & - + ( ) /"))
                val r3 = row("* \" ' : ; ! ?")
                r3.add(0, Key("=\\<", Key.SYM2, 1.5f))
                r3.add(Key("", Key.DEL, 1.5f, icon = Icon.DEL))
                rows.add(r3)
                rows.add(bottom("ABC", Key.ABC, ",", "floris", emojiKey, Key("1234", Key.NUM, 1f)))
            }
            SYM2 -> if (true) {
                rows.add(row("` ~ \\ | { } $ ¢ £ ¥"))
                rows.add(row("° • ○ ● □ ■ ♤ ♡ ◇ ♧"))
                val r3 = row("☆ ▪ ¤ 《 》 ¡ ¿")
                r3.add(0, Key(symLabel, Key.SYM, 1.5f))
                r3.add(Key("", Key.DEL, 1.5f, icon = Icon.DEL))
                rows.add(r3)
                rows.add(listOf(
                    Key("ABC", Key.ABC, 1.5f), k("<"), Key("12\n34", Key.NUM, 1f),
                    Key(" ", Key.SPACE, 4f), k(">"), Key("", Key.ENTER, 1.5f, icon = Icon.ENTER)
                ))
            } else {
                rows.add(row("~ ` | • √ π ÷ × ¶ ∆"))
                rows.add(row("£ ¥ € ¢ ^ ° = { } \\"))
                val r3 = row("_ © ® ™ ✓ [ ]")
                r3.add(0, Key(symLabel, Key.SYM, 1.5f))
                r3.add(Key("", Key.DEL, 1.5f, icon = Icon.DEL))
                rows.add(r3)
                rows.add(bottom("ABC", Key.ABC, ",", "floris", emojiKey, Key("1234", Key.NUM, 1f)))
            }
            else -> {
                rows.add(listOf(k("+"), k("1"), k("2"), k("3"), k("%")))
                rows.add(listOf(k("-"), k("4"), k("5"), k("6"), k(",")))
                rows.add(listOf(k("*"), k("7"), k("8"), k("9"), Key("", Key.DEL, 1f, icon = Icon.DEL)))
                rows.add(listOf(k("/"), Key("ABC", Key.ABC, 1f), k("0"), k("."), Key("", Key.ENTER, 1f, icon = Icon.ENTER)))
                rows.add(listOf(k("("), k(")"), Key(" ", Key.SPACE, 2f), k("=")))
            }
        }
        return rows
    }

    private fun k(c: String) = Key(c, Key.CHAR, 1f, null, altsFor(c, null))
}
