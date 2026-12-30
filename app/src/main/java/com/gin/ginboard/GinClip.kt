package com.gin.ginboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar

internal fun GinIME.readClip() {
    if (!P.clipOn(this)) return
    val cm = getSystemService(ClipboardManager::class.java) ?: return
    val clipData = try {
        cm.primaryClip
    } catch (e: RuntimeException) {
        warn("primaryClip", e)
        null
    } ?: return
    if (clipData.itemCount == 0) return
    val desc = clipData.description
    val secret = desc?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
    if (secret && !P.clipSecret(this)) return
    val item = clipData.getItemAt(0)
    val uri = item.uri
    val prefs = getSharedPreferences("ginboard", Context.MODE_PRIVATE)
    fun fresh(key: String): Boolean {
        val k = "${desc?.timestamp ?: 0L}:$key"
        if (prefs.getString("clipSeen", "") == k) return false
        prefs.edit().putString("clipSeen", k).apply()
        return true
    }
    if (uri != null && item.text.isNullOrEmpty()) {
        if (!fresh("img:$uri")) return
        val app = applicationContext
        Thread {
            val saved = try {
                val mime = app.contentResolver.getType(uri)
                    ?: (0 until (desc?.mimeTypeCount ?: 0)).map { desc!!.getMimeType(it) }.firstOrNull { it.startsWith("image/") }
                if (mime?.startsWith("image/") == true) ClipStore.addImage(app, uri, mime, secret) != null
                else item.coerceToText(app)?.toString()?.takeIf { it.isNotBlank() }?.let { ClipStore.add(app, it, secret) } != null
            } catch (e: RuntimeException) {
                warn("clip uri", e)
                false
            }
            if (saved) clipHandler.post { clipSaved() }
        }.start()
        return
    }
    val t = item.coerceToText(this)?.toString() ?: return
    if (t.isBlank() || !fresh("${t.length}:${t.hashCode()}")) return
    ClipStore.add(this, t, secret)
    clipSaved()
}

private fun GinIME.clipSaved() {
    lastClipTime = ClipStore.newest(this)?.time ?: 0L
    if (panel == "clip") clip?.refresh()
    updateClipChip()
}

internal fun GinIME.pasteImage(key: String) {
    val f = ClipStore.imgFile(this, key)
    if (!f.exists()) {
        toast(tr("Ảnh này không còn trên máy", "This picture is no longer on the phone"))
        return
    }
    val mime = ClipStore.mimeOf(f.name)
    val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.clips", f)
    val accepts = currentInputEditorInfo?.contentMimeTypes?.any { ClipDescription.compareMimeTypes(mime, it) } == true
    if (accepts) {
        val info = android.view.inputmethod.InputContentInfo(uri, ClipDescription("image", arrayOf(mime)), null)
        val flag = android.view.inputmethod.InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
        if (currentInputConnection?.commitContent(info, flag, null) == true) return
    }
    val cm = getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(android.content.ClipData.newUri(contentResolver, "image", uri))
    android.widget.Toast.makeText(
        this,
        tr("Ô này không nhận ảnh trực tiếp. Đã chép ảnh, nhấn giữ ô nhập rồi chọn Dán.", "This field can't take images directly. Image copied, long-press the field and Paste."),
        android.widget.Toast.LENGTH_LONG
    ).show()
}

internal fun GinIME.fieldEmpty(): Boolean {
    val ic = currentInputConnection ?: return false
    val before = ic.getTextBeforeCursor(1, 0)
    val after = ic.getTextAfterCursor(1, 0)
    return before.isNullOrEmpty() && after.isNullOrEmpty()
}

internal fun GinIME.updateClipChip() {
    val t = lastClipTime
    val left = (t + CHIP_MS - System.currentTimeMillis()).coerceAtMost(CHIP_MS)
    val text = if (t > 0L && left > 0L) lastClip else ""
    val show = text.isNotEmpty() && raw.isEmpty() && panel != "tools" && fieldEmpty()
    bar?.setClip(if (show) text else null)
    clipHandler.removeCallbacks(clipExpire)
    if (text.isNotEmpty()) clipHandler.postDelayed(clipExpire, left + 100)
}

private const val CHIP_MS = 3 * 60_000L
