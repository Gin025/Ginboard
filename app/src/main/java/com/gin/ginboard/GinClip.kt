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
    try {
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        val clipData = cm.primaryClip ?: return
        val desc = clipData.description
        val secret = Build.VERSION.SDK_INT >= 24 && desc?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
        if (secret && !P.clipSecret(this)) return
        if (clipData.itemCount == 0) return
        val item0 = clipData.getItemAt(0)
        val uri = item0.uri
        if (uri != null && (item0.text.isNullOrEmpty())) {
            val mime = contentResolver.getType(uri) ?: (0 until (desc?.mimeTypeCount ?: 0)).map { desc!!.getMimeType(it) }.firstOrNull { it.startsWith("image/") }
            if (mime != null && mime.startsWith("image/")) {
                val ikey = "${desc?.timestamp ?: 0L}:img:$uri"
                val pr = getSharedPreferences("ginboard", Context.MODE_PRIVATE)
                if (pr.getString("clipSeen", "") == ikey) return
                pr.edit().putString("clipSeen", ikey).apply()
                Thread {
                    val k = ClipStore.addImage(this, uri, mime, secret)
                    if (k != null) clipHandler.post {
                        lastClip = k
                        lastClipTime = System.currentTimeMillis()
                        clip?.refresh()
                        updateClipChip()
                    }
                }.start()
                return
            }
        }
        val t = item0.coerceToText(this)?.toString() ?: return
        if (t.isBlank()) return
        val key = "${desc?.timestamp ?: 0L}:${t.length}:${t.hashCode()}"
        val prefs = getSharedPreferences("ginboard", Context.MODE_PRIVATE)
        if (prefs.getString("clipSeen", "") == key) return
        prefs.edit().putString("clipSeen", key).apply()
        run {
            lastClip = t
            lastClipTime = System.currentTimeMillis()
            ClipStore.add(this, t, secret)
            updateClipChip()
        }
    } catch (e: Exception) {
    }
}

internal fun GinIME.pasteImage(key: String) {
    try {
        val f = ClipStore.imgFile(this, key)
        if (!f.exists()) return
        val mime = ClipStore.mimeOf(f.name)
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.clips", f)
        val ei = currentInputEditorInfo
        val accepts = ei?.contentMimeTypes?.any { ClipDescription.compareMimeTypes(mime, it) } == true
        var done = false
        if (accepts) {
            val info = android.view.inputmethod.InputContentInfo(uri, ClipDescription("image", arrayOf(mime)), null)
            done = currentInputConnection?.commitContent(info, android.view.inputmethod.InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null) == true
        }
        if (!done) {
            val cm = getSystemService(ClipboardManager::class.java) ?: return
            cm.setPrimaryClip(android.content.ClipData.newUri(contentResolver, "image", uri))
            android.widget.Toast.makeText(
                this,
                tr("Ô này không nhận ảnh trực tiếp. Đã chép ảnh, nhấn giữ ô nhập rồi chọn Dán.", "This field can't take images directly. Image copied, long-press the field and Paste."),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    } catch (e: Exception) {
    }
}

internal fun GinIME.fieldEmpty(): Boolean {
    val ic = currentInputConnection ?: return false
    val before = ic.getTextBeforeCursor(1, 0)
    val after = ic.getTextAfterCursor(1, 0)
    return before.isNullOrEmpty() && after.isNullOrEmpty()
}

internal fun GinIME.updateClipChip() {
    val age = System.currentTimeMillis() - lastClipTime
    if (lastClip.isNotEmpty() && lastClipTime > 0L && !ClipStore.has(this, lastClip)) lastClipTime = 0L
    val recent = lastClip.isNotEmpty() && lastClipTime > 0L && age < 3 * 60_000
    val show = recent && raw.isEmpty() && panel != "tools" && fieldEmpty()
    bar?.setClip(if (show) lastClip else null)
    clipHandler.removeCallbacks(clipExpire)
    if (recent) clipHandler.postDelayed(clipExpire, 3 * 60_000 - age + 100)
}
