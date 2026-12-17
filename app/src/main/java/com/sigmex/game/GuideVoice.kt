package com.sigmex.game

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

/**
 * v189 AI GIRL VOICE of the training mission: the phone's own text-to-speech engine reads the mission lines (no audio file is copied from anywhere).
 * It picks a female-sounding voice when the phone offers one (name contains "female", or a known Google female id), a slightly higher pitch makes it
 * sound like a girl guide even when only one voice is installed. Respects Settings > SOUND (Prefs.sfx). Nothing is said if the phone has no TTS engine.
 */
class GuideVoice(ctx: Context) {
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    private var queued: String? = null
    private var last = ""

    init {
        try {
            tts = TextToSpeech(ctx.applicationContext) { status ->
                val t = tts
                if (status != TextToSpeech.SUCCESS || t == null) { ready = false; return@TextToSpeech }
                try {
                    t.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    var lang = t.setLanguage(Locale("en", "IN"))
                    if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) lang = t.setLanguage(Locale.US)
                    if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) { ready = false; return@TextToSpeech }
                    pickFemale(t)
                    t.setPitch(1.25f); t.setSpeechRate(0.95f)
                    ready = true
                    queued?.let { q -> queued = null; say(q, true) }
                } catch (_: Throwable) { ready = false }
            }
        } catch (_: Throwable) { tts = null }
    }

    private fun pickFemale(t: TextToSpeech) {
        try {
            val lang = t.voice?.locale?.language ?: "en"
            val list = t.voices?.filter { it.locale.language == lang && !it.isNetworkConnectionRequired && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) } ?: return
            fun score(v: Voice): Int {
                val n = v.name.lowercase()
                var s = 0
                if (n.contains("female")) s += 10
                if (n.contains("-male") || n.contains("_male") || n.endsWith("male") && !n.contains("female")) s -= 10
                if (v.locale.country.equals("IN", true)) s += 2
                if (n.contains("x-ena") || n.contains("x-ahp") || n.contains("x-sfg") || n.contains("x-tpf")) s += 3   // Google female ids
                return s
            }
            val best = list.maxByOrNull { score(it) }
            if (best != null && score(best) > 0) t.voice = best
        } catch (_: Throwable) { }
    }

    /** reads a line (a new line cuts the old one off). The same line twice in a row is not repeated unless [force]. */
    fun say(text: String, force: Boolean = false) {
        if (!Prefs.sfx || text.isEmpty()) return
        if (!force && text == last) return
        last = text
        val t = tts ?: return
        if (!ready) { queued = text; return }
        try { t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "guide" + System.nanoTime()) } catch (_: Throwable) { }
    }

    fun stop() { try { tts?.stop() } catch (_: Throwable) { }; queued = null }
    fun release() { try { tts?.stop(); tts?.shutdown() } catch (_: Throwable) { }; tts = null; ready = false }
}
