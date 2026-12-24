package com.gin.ginboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LightingColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import java.io.File

object KbBg {
    private const val MAX_SIDE = 1600
    private var key = ""
    private var cache: Bitmap? = null
    private var srcKey = 0L
    private var srcBm: Bitmap? = null

    fun dim(c: Context) = P.i(c, "bgDim", 30).coerceIn(0, 80)

    @Synchronized
    fun release() {
        key = ""
        cache = null
        srcKey = 0L
        srcBm = null
    }

    fun file(c: Context) = File(c.filesDir, "kb_bg.jpg")

    fun on(c: Context) = P.b(c, "bgImg", false) && file(c).exists()

    fun save(c: Context, uri: Uri): Boolean = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        if (o.outWidth <= 0 || o.outHeight <= 0) false else {
            var sample = 1
            while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
            val src = c.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
            if (src == null) false else {
                val deg = try {
                    c.contentResolver.openInputStream(uri)?.use {
                        BgImage.exifDegrees(android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1))
                    } ?: 0
                } catch (e: Exception) {
                    0
                }
                val src = if (deg != 0) Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(deg.toFloat()) }, true) else src
                val big = maxOf(src.width, src.height)
                val bm = if (big > MAX_SIDE) {
                    val k = MAX_SIDE.toFloat() / big
                    Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true)
                } else src
                val tmp = File(c.filesDir, "kb_bg.tmp")
                tmp.outputStream().use { bm.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                val ok = tmp.renameTo(file(c))
                synchronized(this) {
                    key = ""
                    cache = null
                    srcKey = 0L
                    srcBm = null
                }
                ok
            }
        }
    } catch (e: Throwable) {
        false
    }

    @Synchronized
    fun bitmap(c: Context, w: Int, h: Int): Bitmap? {
        if (w <= 0 || h <= 0) return null
        val f = file(c)
        if (!f.exists()) return null
        val blur = P.i(c, "bgBlur", 0).coerceIn(0, 25)
        val mt = f.lastModified()
        val k = "$w,$h,$blur,$mt"
        if (k == key && cache != null) return cache
        return try {
            val src = if (srcKey == mt && srcBm != null) srcBm!! else (BitmapFactory.decodeFile(f.path) ?: return null).also {
                srcKey = mt
                srcBm = it
            }
            val r = BgImage.cropRect(src.width, src.height, w, h)
            val crop = Bitmap.createBitmap(src, r[0], r[1], r[2], r[3])
            val out = if (blur > 0) {
                val sw = (w / 4).coerceAtLeast(1)
                val sh = (h / 4).coerceAtLeast(1)
                val small = Bitmap.createScaledBitmap(crop, sw, sh, true).copy(Bitmap.Config.ARGB_8888, true)
                val px = IntArray(sw * sh)
                small.getPixels(px, 0, sw, 0, 0, sw, sh)
                BgImage.blur(px, sw, sh, blur)
                small.setPixels(px, 0, sw, 0, 0, sw, sh)
                Bitmap.createScaledBitmap(small, w, h, true)
            } else Bitmap.createScaledBitmap(crop, w, h, true)
            key = k
            cache = out
            out
        } catch (e: Throwable) {
            null
        }
    }
}

class BgDrawable(private val c: Context, private val fallback: Int) : Drawable() {
    private var bm: Bitmap? = null
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        val d = KbBg.dim(c)
        if (d > 0) colorFilter = LightingColorFilter(BgImage.dimMul(d), 0)
    }

    override fun onBoundsChange(b: Rect) {
        bm = KbBg.bitmap(c, b.width(), b.height())
    }

    override fun draw(cv: Canvas) {
        val b = bm
        if (b == null) cv.drawColor(fallback) else cv.drawBitmap(b, null, bounds, paint)
    }

    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
