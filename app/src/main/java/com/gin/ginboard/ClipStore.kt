package com.gin.ginboard

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

class ClipItem(val text: String, var pin: Boolean, val time: Long, val secret: Boolean = false)

object ClipStore {
    const val IMG = "\u0001img:"
    private val thumbs = HashMap<String, android.graphics.Bitmap>()

    fun isImg(t: String) = t.startsWith(IMG)

    fun imgFile(c: Context, t: String) = java.io.File(java.io.File(c.filesDir, "clips"), t.removePrefix(IMG))

    fun mimeOf(t: String): String {
        val n = t.lowercase()
        return when {
            n.endsWith(".png") -> "image/png"
            n.endsWith(".gif") -> "image/gif"
            n.endsWith(".webp") -> "image/webp"
            else -> "image/jpeg"
        }
    }

    fun addImage(c: Context, uri: android.net.Uri, mime: String): String? {
        return try {
            val bytes = c.contentResolver.openInputStream(uri)?.use { inp ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16384)
                var total = 0
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > 20 * 1024 * 1024) return null
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: return null
            val md = java.security.MessageDigest.getInstance("MD5").digest(bytes)
            val hex = md.joinToString("") { "%02x".format(it) }
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("gif") -> "gif"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val dir = java.io.File(c.filesDir, "clips")
            dir.mkdirs()
            val f = java.io.File(dir, "$hex.$ext")
            if (!f.exists()) f.writeBytes(bytes)
            val key = IMG + f.name
            add(c, key)
            key
        } catch (e: Exception) {
            null
        }
    }

    fun thumb(c: Context, t: String): android.graphics.Bitmap? {
        thumbs[t]?.let { return it }
        return try {
            val f = imgFile(c, t)
            val o = android.graphics.BitmapFactory.Options()
            o.inJustDecodeBounds = true
            android.graphics.BitmapFactory.decodeFile(f.path, o)
            var s = 1
            while (o.outWidth / (s * 2) >= 300 && o.outHeight / (s * 2) >= 300) s *= 2
            val o2 = android.graphics.BitmapFactory.Options()
            o2.inSampleSize = s
            val b = android.graphics.BitmapFactory.decodeFile(f.path, o2) ?: return null
            if (thumbs.size > 60) thumbs.clear()
            thumbs[t] = b
            b
        } catch (e: Exception) {
            null
        }
    }

    fun load(c: Context): MutableList<ClipItem> {
        val out = mutableListOf<ClipItem>()
        try {
            val a = JSONArray(P.s(c, "clips", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val it = ClipItem(o.getString("t"), o.optBoolean("p"), o.optLong("w"), o.optBoolean("s"))
                out.add(it)
            }
        } catch (e: Exception) {
        }
        return out
    }

    private fun save(c: Context, list: List<ClipItem>) {
        val a = JSONArray()
        for (it in list) a.put(JSONObject().put("t", it.text).put("p", it.pin).put("w", it.time).put("s", it.secret))
        P.putRaw(c, "clips", a.toString())
        try {
            val used = list.filter { isImg(it.text) }.map { it.text.removePrefix(IMG) }.toSet()
            java.io.File(c.filesDir, "clips").listFiles()?.forEach { if (it.name !in used) it.delete() }
            thumbs.keys.retainAll(list.map { it.text }.toSet())
        } catch (e: Exception) {
        }
    }

    fun isSecret(c: Context, text: String) = load(c).any { it.text == text && it.secret }

    fun add(c: Context, text: String, secret: Boolean = false) {
        if (text.isBlank()) return
        val list = load(c)
        val old = list.firstOrNull { it.text == text }
        list.remove(old)
        list.add(0, ClipItem(text, old?.pin ?: false, System.currentTimeMillis(), secret || old?.secret == true))
        save(c, list)
    }

    fun togglePin(c: Context, text: String) {
        val list = load(c)
        list.firstOrNull { it.text == text }?.let { it.pin = !it.pin }
        save(c, list)
    }

    fun remove(c: Context, text: String) = save(c, load(c).filter { it.text != text })

    fun removeMany(c: Context, texts: Set<String>) = save(c, load(c).filter { it.text !in texts })

    fun clearUnpinned(c: Context) = save(c, load(c).filter { it.pin })

    fun clearAll(c: Context) = save(c, emptyList())

    fun clearSecret(c: Context): Int {
        val list = load(c)
        val keep = list.filter { !it.secret || it.pin }
        save(c, keep)
        return list.size - keep.size
    }
}
