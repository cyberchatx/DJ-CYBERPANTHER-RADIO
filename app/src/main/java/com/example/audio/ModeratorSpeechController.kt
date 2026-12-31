package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class ModeratorSpeechController(
    context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit,
) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isAvailable = MutableStateFlow(false)
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ready = false
            _isAvailable.value = false
            return
        }
        val chLocale = Locale("de", "CH")
        val result = tts.setLanguage(chLocale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            val deResult = tts.setLanguage(Locale.GERMAN)
            ready = deResult != TextToSpeech.LANG_MISSING_DATA && deResult != TextToSpeech.LANG_NOT_SUPPORTED
        } else {
            ready = true
        }
        tts.setSpeechRate(1.03f)
        tts.setPitch(0.95f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
                onSpeakingChanged(true)
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                onSpeakingChanged(false)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                onSpeakingChanged(false)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                onSpeakingChanged(false)
            }
        })
        _isAvailable.value = ready
    }

    fun speak(text: String) {
        if (!ready || text.isBlank()) return
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }

    fun stop() {
        try {
            tts.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
        onSpeakingChanged(false)
    }

    fun release() {
        stop()
        try {
            tts.shutdown()
        } catch (_: Exception) {
        }
    }
}
