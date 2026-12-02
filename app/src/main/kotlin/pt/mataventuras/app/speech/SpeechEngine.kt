package pt.mataventuras.app.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale
import pt.mataventuras.app.entitlement.FamilySettings
import pt.mataventuras.app.ui.languageSupported
import pt.mataventuras.app.ui.packLine
import pt.mataventuras.app.ui.shouldSpeak

/**
 * On-device read-aloud for the selected language pack. A network voice is never used.
 */
class SpeechEngine(
    context: Context,
    private val voiceLookup: (() -> Set<Voice>?)? = null,
    private val languageResult: ((TextToSpeech) -> Int)? = null,
) : TextToSpeech.OnInitListener {
    private val lines = context.applicationContext
    private var tts = TextToSpeech(lines, this)
    private var utterance = 0
    private var locale = Locale.forLanguageTag(FamilySettings(context.applicationContext).language())
    private var ready = false
    private var released = false
    private var pending: String? = null

    override fun onInit(status: Int) {
        if (released || status != TextToSpeech.SUCCESS) {
            pending = null
            return
        }
        val result = languageResult?.invoke(tts) ?: tts.setLanguage(locale)
        val voices = if (voiceLookup != null) voiceLookup.invoke() else voicesOrNull { tts.voices }
        ready = canSpeakOffline(languageSupported(result), offlineVoice(voices, locale))
        tts.setSpeechRate(0.92f)
        val queued = pending
        pending = null
        if (!ready) return
        if (queued != null) speak(queued)
    }

    /**
     * Marks the engine ready (unit tests).
     */
    internal fun markReadyForTest() {
        ready = true
    }

    /**
     * Speaks [text] when an offline voice for the pack is ready.
     */
    fun speak(text: String) {
        refreshLanguage()
        val spoken = lines.packLine(text)
        if (released) return
        if (!ready) {
            if (spoken.isNotBlank()) pending = spoken
            return
        }
        if (!shouldSpeak(ready, spoken)) return
        tts.speak(spoken, TextToSpeech.QUEUE_ADD, null, "mat-${utterance++}")
    }

    /**
     * Builds a new engine when the parent changes the language pack.
     */
    private fun refreshLanguage() {
        val next = Locale.forLanguageTag(FamilySettings(lines).language())
        if (next == locale) return
        locale = next
        ready = false
        pending = null
        tts.stop()
        tts.shutdown()
        tts = TextToSpeech(lines, this)
    }

    /**
     * Stops playback without shutting the engine down.
     */
    fun stop() {
        if (released) return
        tts.stop()
    }

    /**
     * Releases the TTS engine.
     */
    fun release() {
        released = true
        ready = false
        pending = null
        tts.stop()
        tts.shutdown()
    }
}

/**
 * Voices from [read], or null when the engine cannot list them.
 */
internal fun voicesOrNull(read: () -> Set<Voice>?): Set<Voice>? =
    try {
        read()
    } catch (_: Exception) {
        null
    }

/**
 * True when [voices] contains an installed offline voice for [locale]'s language.
 */
internal fun offlineVoice(
    voices: Set<Voice>?,
    locale: Locale,
): Boolean {
    if (voices == null) return false
    return voices.any { voice -> voiceMatches(voice, locale) }
}

/**
 * Speak only when the language is installed and an offline voice exists.
 */
internal fun canSpeakOffline(
    languageOk: Boolean,
    offline: Boolean,
): Boolean = languageOk && offline

private fun voiceMatches(
    voice: Voice,
    locale: Locale,
): Boolean {
    if (voice.locale.language != locale.language) return false
    if (voice.isNetworkConnectionRequired) return false
    return !voice.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
}
