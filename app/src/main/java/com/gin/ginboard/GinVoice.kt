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

internal fun GinIME.startVoice() {
    commitComposing()
    showPanel("kb")
    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        toast(tr("Cho phép Ginboard dùng micro để nhập bằng giọng nói", "Allow Ginboard to use the microphone"))
        val i = Intent(this, SettingsActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("askMic", true)
        startActivity(i)
        return
    }
    if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
        toast(tr("Máy chưa có dịch vụ nhận giọng nói (cần ứng dụng Google)", "No speech recognition service (needs the Google app)"))
        return
    }
    stopVoice(false)
    val sr = android.speech.SpeechRecognizer.createSpeechRecognizer(this)
    recognizer = sr
    bar?.showListening(tr("Đang nghe…", "Listening…"))
    sr.setRecognitionListener(object : android.speech.RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            bar?.showListening(tr("Đang nghe… hãy nói", "Listening… speak now"))
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            bar?.showListening(tr("Đang xử lý…", "Processing…"))
        }
        override fun onError(error: Int) {
            val msg = when (error) {
                android.speech.SpeechRecognizer.ERROR_NO_MATCH, android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    tr("Không nghe rõ, thử lại nhé", "Didn't catch that, try again")
                android.speech.SpeechRecognizer.ERROR_NETWORK, android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    tr("Lỗi mạng khi nhận giọng nói", "Network error")
                android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    tr("Chưa cho phép micro", "Microphone permission missing")
                else -> tr("Không nhận được giọng nói", "Voice input failed")
            }
            toast(msg)
            stopVoice(false)
        }
        override fun onResults(results: Bundle?) {
            val t = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!t.isNullOrBlank()) {
                val ic = currentInputConnection
                val before = ic?.getTextBeforeCursor(1, 0)?.toString() ?: ""
                val pre = if (before.isNotEmpty() && !before.endsWith(" ") && !before.endsWith("\n")) " " else ""
                commitComposing()
                ic?.commitText(pre + t, 1)
                track(pre.length + t.length)
            }
            stopVoice(false)
            updateAutoCap()
        }
        override fun onPartialResults(partialResults: Bundle?) {
            val t = partialResults?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!t.isNullOrBlank()) bar?.showListening(t)
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    })
    val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (vi) "vi-VN" else "en-US")
        .putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(android.speech.RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
    try {
        sr.startListening(intent)
    } catch (e: SecurityException) {
        warn("voice start", e)
        toast(tr("Không bật được micro", "Could not start microphone"))
        stopVoice(false)
    }
}

internal fun GinIME.stopVoice(finish: Boolean) {
    val sr = recognizer ?: run {
        bar?.showListening(null)
        return
    }
    if (finish) {
        sr.stopListening()
        bar?.showListening(tr("Đang xử lý…", "Processing…"))
        return
    }
    recognizer = null
    sr.cancel()
    try {
        sr.destroy()
    } catch (e: IllegalArgumentException) {
        warn("voice service", e)
    }
    bar?.showListening(null)
}
