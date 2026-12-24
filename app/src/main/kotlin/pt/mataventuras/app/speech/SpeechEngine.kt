package pt.mataventuras.app.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale
import pt.mataventuras.app.entitlement.FamilySettings

/**
 * On-device read-aloud for the selected language pack. A network voice is never used.
 */
class SpeechEngine(
    context: Context,
    private val voiceLookup: (() -> Set<Voice>?)? = null,
    private val languageResult: ((TextToSpeech) -> Int)? = null,
) : TextToSpeech.OnInitListener,
    Speaker {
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
        if (queued != null) say(queued)
    }

    /**
     * Marks the engine ready (unit tests).
     */
    internal fun markReadyForTest() {
        ready = true
    }

    override fun say(text: String) = send(text, TextToSpeech.QUEUE_FLUSH)

    override fun queue(text: String) = send(text, TextToSpeech.QUEUE_ADD)

    /** A line sent before the voice is ready waits. Only the newest one does. */
    private fun send(
        text: String,
        mode: Int,
    ) {
        refreshLanguage()
        if (released || text.isBlank()) return
        if (ready) tts.speak(text, mode, null, "mat-${utterance++}") else pending = text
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

    override fun stop() {
        pending = null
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

/** True when the voice engine has the language on the device. */
internal fun languageSupported(result: Int): Boolean =
    result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED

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
