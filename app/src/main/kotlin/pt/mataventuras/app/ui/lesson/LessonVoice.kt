package pt.mataventuras.app.ui.lesson

import android.content.res.Resources
import kotlinx.coroutines.delay
import pt.mataventuras.app.R
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.text.phrase
import pt.mataventuras.domain.play.TapResult

/** Everything a lesson says and plays, and the pause after an answer. */
internal class LessonVoice(
    private val state: LessonState,
    private val speaker: Speaker,
    private val resources: Resources,
) {
    /** The child asked to hear the question again. */
    val listen: () -> Unit = { speaker.say(question()) }

    /** Says the question after what is being said now. */
    fun read() = speaker.queue(question())

    /** Marks the last answer with [chime] and a voice, and goes on after a pause. */
    suspend fun react(chime: (Boolean) -> Unit) {
        val cue = state.cue ?: return
        chime(cue.result != TapResult.MISS)
        if (cue.result == TapResult.STEP) return
        speaker.say(resources.getString(cueLine(cue, state.number)))
        delay(if (cue.result == TapResult.SOLVED) RIGHT_MS else WRONG_MS)
        state.advance()
    }

    private fun question(): String = resources.phrase(state.exercise.spoken)
}

/** Praise changes from question to question. */
internal fun cueLine(
    cue: Cue,
    number: Int,
): Int = if (cue.result == TapResult.SOLVED) PRAISE[number % PRAISE.size] else R.string.lesson_wrong

private val PRAISE = listOf(R.string.lesson_right, R.string.lesson_right_2, R.string.lesson_right_3)
private const val RIGHT_MS = 1_300L
private const val WRONG_MS = 1_000L
