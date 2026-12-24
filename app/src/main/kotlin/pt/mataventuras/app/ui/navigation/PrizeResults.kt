package pt.mataventuras.app.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Prizes opened from a lesson. The activity writes it when one closes. */
internal class PrizeResults {
    /** Number of prizes that have closed, won or not. */
    var closed by mutableIntStateOf(0)
        private set

    /** True while the win card is on the screen. */
    var won by mutableStateOf(false)
        private set

    /** A prize closed. */
    fun close(finished: Boolean) {
        closed += 1
        if (finished) won = true
    }

    /** The child has seen the win card. */
    val onSeen: () -> Unit = { won = false }
}
