package pt.mataventuras.app.prize

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Dp
import pt.mataventuras.domain.prize.ComposePrize

/**
 * What every drawing needs: the colours and a way to write numbers.
 */
internal class PrizeBrush(
    val colours: PrizePalette,
    val measurer: TextMeasurer,
)

/** How a game is drawn: the brush and the size of a thing the child taps. */
internal class StageLook(
    val brush: PrizeBrush,
    val thing: Dp,
)

/** What a card needs from the screen. [target] is the smallest button for this age. */
internal class CardLook(
    val prize: ComposePrize,
    val brush: PrizeBrush,
    val target: Dp,
)

/** One button of a card. */
internal class CardButton(
    val tag: String,
    val text: Int,
    val icon: Int,
    val onTap: () -> Unit,
)
