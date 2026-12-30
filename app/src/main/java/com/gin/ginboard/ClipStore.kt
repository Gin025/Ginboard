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

class ClipItem(val text: String, val pin: Boolean, val time: Long, val secret: Boolean = false)

object ClipStore {
    const val IMG = "\u0001img:"
    private val thumbs = object : android.util.LruCache<String, android.graphics.Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap) = value.byteCount
    }
    @Volatile private var items: MutableList<ClipItem>? = null
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val pics = java.util.concurrent.Executors.newFixedThreadPool(2)
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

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

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("ginboard_clips", Context.MODE_PRIVATE)

    fun addImage(c: Context, uri: android.net.Uri, mime: String, secret: Boolean = false): String? {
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
            if (!f.exists()) f.writeBytes(bytes) else f.setLastModified(System.currentTimeMillis())
            val key = IMG + f.name
            add(c, key, secret)
            key
        } catch (e: Throwable) {
            warn("clip image", e)
            null
        }
    }

    fun loadThumb(c: Context, t: String, done: (android.graphics.Bitmap?) -> Unit) {
        val hit = synchronized(thumbs) { thumbs.get(t) }
        if (hit != null) return done(hit)
        val app = c.applicationContext
        pics.execute {
            val b = thumb(app, t)
            main.post { done(b) }
        }
    }

    private fun thumb(c: Context, t: String): android.graphics.Bitmap? {
        synchronized(thumbs) { thumbs.get(t)?.let { return it } }
        return try {
            val f = imgFile(c, t)
            val o = android.graphics.BitmapFactory.Options()
            o.inJustDecodeBounds = true
            android.graphics.BitmapFactory.decodeFile(f.path, o)
            val target = (c.resources.displayMetrics.density * 150).toInt().coerceAtLeast(200)
            var s = 1
            while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= target) s *= 2
            val o2 = android.graphics.BitmapFactory.Options()
            o2.inSampleSize = s
            val b = android.graphics.BitmapFactory.decodeFile(f.path, o2) ?: return null
            synchronized(thumbs) { thumbs.put(t, b) }
            b
        } catch (e: Throwable) {
            warn("clip thumb", e)
            null
        }
    }

    private fun parse(json: String): MutableList<ClipItem> {
        val out = mutableListOf<ClipItem>()
        try {
            val a = JSONArray(json)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(ClipItem(o.getString("t"), o.optBoolean("p"), o.optLong("w"), o.optBoolean("s")))
            }
        } catch (e: org.json.JSONException) {
            warn("clip history", e)
        }
        return out
    }

    @Synchronized
    private fun list(c: Context): MutableList<ClipItem> {
        items?.let { return it }
        val own = sp(c)
        var json = own.getString("clips", null)
        if (json == null) {
            json = P.s(c, "clips", "[]")
            if (own.edit().putString("clips", json).commit()) {
                c.getSharedPreferences("ginboard", Context.MODE_PRIVATE).edit().remove("clips").apply()
                P.invalidate()
            }
        }
        return parse(json).also { items = it }
    }

    fun warm(c: Context) {
        val app = c.applicationContext
        io.execute {
            list(app)
            val main = app.getSharedPreferences("ginboard", Context.MODE_PRIVATE)
            if (main.contains("lastClip")) {
                main.edit().remove("lastClip").apply()
                P.invalidate()
            }
        }
    }

    @Synchronized
    fun newest(c: Context): ClipItem? = list(c).firstOrNull()

    @Synchronized
    fun load(c: Context): MutableList<ClipItem> = ArrayList(list(c))

    @Synchronized
    fun has(c: Context, text: String) = list(c).any { it.text == text }

    @Synchronized
    private fun save(c: Context, l: List<ClipItem>) {
        val copy = ArrayList(l)
        items = copy
        val app = c.applicationContext
        io.execute {
            if (items !== copy) return@execute
            val a = JSONArray()
            for (it in copy) a.put(JSONObject().put("t", it.text).put("p", it.pin).put("w", it.time).put("s", it.secret))
            sp(app).edit().putString("clips", a.toString()).commit()
            val used = copy.filter { isImg(it.text) }.map { it.text.removePrefix(IMG) }.toSet()
            synchronized(thumbs) {
                for (k in thumbs.snapshot().keys) if (k.removePrefix(IMG) !in used) thumbs.remove(k)
            }
            val now = System.currentTimeMillis()
            java.io.File(app.filesDir, "clips").listFiles()?.forEach {
                if (it.name !in used && now - it.lastModified() > 120_000 && !has(app, IMG + it.name)) it.delete()
            }
        }
    }

    @Synchronized
    fun isSecret(c: Context, text: String) = list(c).any { it.text == text && it.secret }

    @Synchronized
    fun add(c: Context, text: String, secret: Boolean = false) {
        if (text.isBlank()) return
        val l = ArrayList(list(c))
        val old = l.firstOrNull { it.text == text }
        l.remove(old)
        l.add(0, ClipItem(text, old?.pin ?: false, System.currentTimeMillis(), secret || old?.secret == true))
        save(c, l)
    }

    @Synchronized
    fun togglePin(c: Context, text: String) {
        val l = list(c).map { ClipItem(it.text, if (it.text == text) !it.pin else it.pin, it.time, it.secret) }
        save(c, l)
    }

    @Synchronized
    fun setPin(c: Context, texts: Set<String>, pin: Boolean) {
        save(c, list(c).map { ClipItem(it.text, if (it.text in texts) pin else it.pin, it.time, it.secret) })
    }

    @Synchronized
    fun remove(c: Context, text: String) = save(c, list(c).filter { it.text != text })

    @Synchronized
    fun removeMany(c: Context, texts: Set<String>) = save(c, list(c).filter { it.text !in texts })

    @Synchronized
    fun clearUnpinned(c: Context) = save(c, list(c).filter { it.pin })

    @Synchronized
    fun clearAll(c: Context) = save(c, emptyList())

    @Synchronized
    fun clearSecret(c: Context): Int {
        val l = list(c)
        val keep = l.filter { !it.secret || it.pin }
        val n = l.size - keep.size
        save(c, keep)
        return n
    }
}
