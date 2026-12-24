package pt.mataventuras.app.ui.parts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import pt.mataventuras.app.speech.Speaker

/** Reads [line] aloud when a page opens, and again when the page is about another [child]. */
@Composable
internal fun SayOnce(
    speaker: Speaker,
    line: String,
    child: Long,
) {
    LaunchedEffect(child) { speaker.say(line) }
}
