package pt.mataventuras.app.ui.lesson

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.view.HapticFeedbackConstants

/** Short chime for an answer. The voice still says the line. */
class AnswerCuePlayer(
    private val playTone: (Int, Int) -> Unit,
    private val releaseTone: () -> Unit = {},
) {
    /** Plays the chime, then runs [haptic] with the Android haptic code. */
    fun play(
        correct: Boolean,
        haptic: (Int) -> Unit = {},
    ) {
        try {
            if (correct) {
                playTone(
                    ToneGenerator.TONE_PROP_ACK,
                    HIT_MS,
                )
            } else {
                playTone(ToneGenerator.TONE_PROP_BEEP, MISS_MS)
            }
        } catch (_: RuntimeException) {
            // Host tests and muted devices have no tone generator.
        }
        try {
            haptic(answerHaptic(correct))
        } catch (_: RuntimeException) {
            // Some views ignore unknown haptic codes.
        }
    }

    /** Releases the native tone generator, if any. */
    fun release() {
        try {
            releaseTone()
        } catch (_: RuntimeException) {
            // Already released.
        }
    }

    companion object {
        /** Tone generator for a real device. Null generator becomes a silent player. */
        fun device(): AnswerCuePlayer = wrapGenerator(createGenerator())

        internal fun wrapGenerator(generator: ToneGenerator?): AnswerCuePlayer =
            AnswerCuePlayer(
                playTone = { tone, ms -> generator?.startTone(tone, ms) },
                releaseTone = { generator?.release() },
            )

        internal fun createGenerator(): ToneGenerator? =
            try {
                ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME_PERCENT)
            } catch (_: RuntimeException) {
                null
            }

        private const val VOLUME_PERCENT: Int = 80
        private const val HIT_MS: Int = 180
        private const val MISS_MS: Int = 140
    }
}

/** View haptic code. The clear ones need API 30; older devices get a click or a long press. */
internal fun answerHaptic(
    correct: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT,
): Int =
    if (sdkInt >= Build.VERSION_CODES.R) {
        if (correct) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
    } else {
        if (correct) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.LONG_PRESS
    }
