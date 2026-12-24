package pt.mataventuras.app.prize

import androidx.lifecycle.ViewModel
import pt.mataventuras.domain.prize.PrizeSession

/**
 * Keeps the running game when the screen turns.
 */
internal class PrizeViewModel(
    val session: PrizeSession,
) : ViewModel()
