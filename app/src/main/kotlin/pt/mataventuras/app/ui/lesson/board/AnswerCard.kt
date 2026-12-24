package pt.mataventuras.app.ui.lesson.board

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.ui.art.isMotionReduced
import pt.mataventuras.domain.play.Board
import pt.mataventuras.domain.play.Face

/** How a card looks. */
internal enum class CardLook {
    PLAIN,

    /** Tried and wrong. It cannot be tapped again. */
    WRONG,
    RIGHT,

    /** The card to try after some mistakes. */
    HINT,

    /** The place the next answer goes to. */
    FOCUS,
}

/**
 * What a board needs from the lesson. [next] is a right tap, or null once the
 * question is solved. [hint] shows it to the child.
 */
internal class BoardView(
    val board: Board,
    val next: Int?,
    val hint: Boolean,
    val onTap: (Int) -> Unit,
    val onTrace: (List<Int>) -> Unit = {},
    val onFocus: (Int) -> Unit = {},
) {
    /** The look of a card that is not right or wrong yet. */
    fun lookOf(index: Int): CardLook = if (hint && index == next) CardLook.HINT else CardLook.PLAIN

    /** Test tag of the card [index]. */
    fun tagOf(index: Int): String = answerTag(index == next)
}

/** A large card to tap. */
@Composable
internal fun AnswerCard(
    face: Face,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    look: CardLook = CardLook.PLAIN,
) {
    val colours = MaterialTheme.colorScheme
    Surface(
        onClick = onTap,
        modifier =
            modifier
                .fillMaxSize()
                .scale(if (look == CardLook.HINT) pulse() else 1f)
                .alpha(if (look == CardLook.WRONG) FADED else 1f),
        enabled = look != CardLook.WRONG,
        shape = MaterialTheme.shapes.medium,
        color = colours.fill(look),
        contentColor = colours.onSurface,
        shadowElevation = if (look == CardLook.WRONG) 0.dp else 3.dp,
        border = BorderStroke(if (look == CardLook.PLAIN) 2.dp else 4.dp, colours.edge(look)),
    ) {
        FaceView(face, Modifier.padding(6.dp))
    }
}

private fun ColorScheme.fill(look: CardLook): Color =
    when (look) {
        CardLook.PLAIN -> surface
        CardLook.WRONG -> errorContainer
        CardLook.RIGHT -> secondaryContainer
        CardLook.HINT -> tertiaryContainer
        CardLook.FOCUS -> primaryContainer
    }

private fun ColorScheme.edge(look: CardLook): Color =
    when (look) {
        CardLook.PLAIN -> outlineVariant
        CardLook.WRONG -> error
        CardLook.RIGHT -> secondary
        CardLook.HINT -> tertiary
        CardLook.FOCUS -> primary
    }

/** A slow beat that points a card out. Still on a device with reduced motion. */
@Composable
private fun pulse(): Float {
    if (isMotionReduced()) return 1f
    val beat = rememberInfiniteTransition(label = "hint")
    val size by beat.animateFloat(1f, 1.06f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "hint")
    return size
}

private const val FADED = 0.5f
