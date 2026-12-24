package pt.mataventuras.app.engine

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope

/** One run of a fallback prize, frame by frame while [going]. */
internal class PrizeRun(
    private val going: (Int) -> Boolean,
    private val tick: () -> Unit,
    private val won: () -> Boolean,
    private val onDone: (Boolean) -> Unit,
) {
    /** True once the result was given. It is given only once. */
    var done by mutableStateOf(false)
        private set

    /** Runs a frame at a time until the game is over. */
    suspend fun play() {
        var frames = 0
        while (going(frames)) {
            withFrameNanos { tick() }
            frames += 1
        }
        end(won())
    }

    /** The child pressed back. */
    val leave: () -> Unit = { end(false) }

    private fun end(finished: Boolean) {
        if (done) return
        done = true
        onDone(finished)
    }
}

/** Keeps the [make] run going while its screen is open. */
@Composable
internal fun PrizeClock(make: () -> PrizeRun) {
    val run = remember { make() }
    LaunchedEffect(run) { run.play() }
    BackHandler(enabled = !run.done, onBack = run.leave)
}

/** Follows one finger from its touch until it is lifted or taken away. [onMove] gets the start and the place now. */
internal suspend fun PointerInputScope.followFinger(
    onDown: (Offset) -> Unit,
    onMove: (Offset, Offset) -> Unit,
    onUp: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown()
    onDown(down.position)
    try {
        drag(down.id) {
            it.consume()
            onMove(down.position, it.position)
        }
    } finally {
        onUp()
    }
}
