package pt.mataventuras.app.prize

import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import java.util.concurrent.TimeUnit
import org.robolectric.Shadows.shadowOf
import pt.mataventuras.domain.prize.BreakoutBoard
import pt.mataventuras.domain.prize.PrizeDirection
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeUiEvent

/** Sends the move of [PrizeRobot] to the session without a screen. */
internal object PrizeHand {
    fun play(session: PrizeSession) {
        val board = session.state.value.board
        if (board is BreakoutBoard) {
            session.onEvent(PrizeMove.SlideTo(board.ball.x))
            return
        }
        val tag = PrizeRobot.rightTag(board) ?: return
        session.onEvent(moveFor(tag))
    }

    private fun moveFor(tag: String): PrizeMove {
        val last = tag.substringAfterLast('-')
        return when {
            tag.startsWith("prize-steer") -> PrizeMove.Steer(PrizeDirection.valueOf(last.uppercase()))
            tag.startsWith("prize-part") -> PrizeMove.Paint(last.toInt())
            else -> PrizeMove.Choose(last.toInt())
        }
    }
}

/** Presses play on a real [host] and lets the count end. */
internal fun startPlay(host: ComposePrizeActivity) {
    val session = ViewModelProvider(host)[PrizeViewModel::class.java].session
    session.onEvent(PrizeUiEvent.Start)
    repeat(200) {
        if (session.state.value.phase != PrizePhase.PLAYING) {
            shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS)
        }
    }
    shadowOf(Looper.getMainLooper()).idleFor(32, TimeUnit.MILLISECONDS)
}
