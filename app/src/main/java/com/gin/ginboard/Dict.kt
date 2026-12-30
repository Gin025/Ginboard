package com.gin.ginboard

import android.content.Context
import java.text.Normalizer

object Dict {
    @Volatile private var vi: Array<String> = emptyArray()
    @Volatile private var viKey: Array<String> = emptyArray()
    @Volatile private var en: Array<String> = emptyArray()
    @Volatile private var loading = false
    @Volatile private var fixerObj: AutoFix? = null

    @Volatile private var fixerLoading = false

    fun fixer(): AutoFix? {
        fixerObj?.let { return it }
        val v = vi
        if (v.isEmpty() || fixerLoading) return null
        fixerLoading = true
        Thread {
            fixerObj = AutoFix(v.toList(), en.toList())
            fixerLoading = false
        }.start()
        return null
    }

    fun load(c: Context) {
        if (loading || vi.isNotEmpty()) return
        loading = true
        val app = c.applicationContext
        Thread {
            try {
                val v = app.assets.open("vi.txt").bufferedReader().use { it.readLines() }.filter { it.isNotBlank() }.toTypedArray()
                val k = Array(v.size) { strip(v[it]) }
                val e = app.assets.open("en.txt").bufferedReader().use { it.readLines() }.filter { it.isNotBlank() }.toTypedArray()
                en = e
                viKey = k
                vi = v
                if (P.b(app, "autoFix", false)) fixer()
            } catch (ex: java.io.IOException) {
                warn("word list", ex)
            }
            loading = false
        }.start()
    }

    private val MARKS = Regex("\\p{Mn}+")

    fun strip(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(MARKS, "")
            .replace('đ', 'd')

    fun suggest(word: String, useVi: Boolean, n: Int = 3): List<String> {
        if (word.isEmpty()) return emptyList()
        val p = word.lowercase()
        val out = ArrayList<String>(n)
        if (useVi) {
            val list = vi
            val keys = viKey
            for (w in list) {
                if (w.startsWith(p) && w !in out) {
                    out.add(w)
                    if (out.size >= n) break
                }
            }
            if (out.size < n && list.size == keys.size) {
                val ps = strip(p)
                for (i in list.indices) {
                    if (keys[i].startsWith(ps) && list[i] !in out) {
                        out.add(list[i])
                        if (out.size >= n) break
                    }
                }
            }
        }
        if (out.size < n) {
            for (w in en) {
                if (w.startsWith(p) && w !in out) {
                    out.add(w)
                    if (out.size >= n) break
                }
            }
        }
        return out.map { matchCase(word, it) }
    }

    private fun matchCase(typed: String, w: String): String {
        if (typed.length > 1 && typed == typed.uppercase() && typed != typed.lowercase()) return w.uppercase()
        if (typed[0].isUpperCase()) return w.replaceFirstChar { it.uppercase() }
        return w
    }
}
