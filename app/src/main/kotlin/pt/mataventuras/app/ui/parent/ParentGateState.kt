package pt.mataventuras.app.ui.parent

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pt.mataventuras.app.R
import pt.mataventuras.data.pin.PinKeyException
import pt.mataventuras.data.pin.PinRepository
import pt.mataventuras.domain.parent.PinGate
import pt.mataventuras.domain.parent.PinGateResult
import pt.mataventuras.domain.parent.PinNotice

/** What stands between a child and the parents' area. */
internal enum class GateStep {
    /** The stored PIN is being read. */
    LOADING,

    /** The stored PIN cannot be read. An adult may erase it. */
    RESET,

    /** There is no PIN yet. An adult has to pass a hold and a sum first. */
    HOLD,

    /** Asks for a PIN, or for a new one. */
    PIN,

    /** The area is open. */
    OPEN,
}

/** A line over the PIN fields. */
internal data class GateLine(
    @param:StringRes val text: Int,
    val remaining: Int = 0,
)

/** The lock of the parents' area. The PIN rules stay in [PinGate] and the store in [PinRepository]. */
internal class ParentGateState(
    private val pins: PinRepository,
    private val gate: PinGate,
) {
    /** What is on the screen. */
    var step by mutableStateOf(GateStep.LOADING)
        private set

    /** The line over the PIN fields. */
    var line by mutableStateOf(GateLine(R.string.pin_enter_ask))
        private set

    /** True while a PIN is being checked. */
    var busy by mutableStateOf(false)
        private set

    /** True when the parent is choosing a PIN. */
    var choosing by mutableStateOf(false)
        private set

    /** Finds out whether there is a PIN. */
    suspend fun load() =
        guarded {
            choosing = !pins.isSet()
            line = GateLine(if (choosing) R.string.pin_set_ask else R.string.pin_enter_ask)
            step = if (choosing) GateStep.HOLD else GateStep.PIN
        }

    /** The hold and the sum were right. */
    fun adultPassed() {
        step = GateStep.PIN
    }

    /** Erases an unreadable PIN and asks for a new one. */
    suspend fun reset() {
        pins.clear()
        choosing = true
        line = GateLine(R.string.pin_set_ask)
        step = GateStep.PIN
    }

    /** Checks [pin], or saves it when the parent is choosing one. */
    suspend fun submit(
        pin: String,
        again: String,
    ) {
        busy = true
        guarded {
            val result =
                pins.update { stored ->
                    when {
                        choosing && stored == null -> gate.setPin(pin, again)
                        stored == null -> PinGateResult.Stay(PinNotice.MISSING) to null
                        else -> gate.unlock(stored, pin)
                    }
                }
            when (result) {
                PinGateResult.Unlocked -> step = GateStep.OPEN
                is PinGateResult.Stay -> line = GateLine(NOTICES.getValue(result.notice), result.remaining)
            }
        }
        busy = false
    }

    /** Runs [work]. A broken key leads to the reset, and any other bad record asks to try again. */
    private suspend fun guarded(work: suspend () -> Unit) {
        try {
            work()
        } catch (_: PinKeyException) {
            step = GateStep.RESET
        } catch (_: IllegalArgumentException) {
            unreadable()
        } catch (error: IllegalStateException) {
            if (error is kotlin.coroutines.cancellation.CancellationException) throw error
            unreadable()
        }
    }

    private fun unreadable() {
        choosing = false
        line = GateLine(R.string.pin_missing)
        step = GateStep.PIN
    }

    private companion object {
        val NOTICES: Map<PinNotice, Int> =
            mapOf(
                PinNotice.MISMATCH to R.string.pin_mismatch,
                PinNotice.FORMAT to R.string.pin_four_digits,
                PinNotice.LOCKED to R.string.pin_locked,
                PinNotice.MISSING to R.string.pin_missing,
                PinNotice.WRONG to R.string.pin_wrong_remaining,
            )
    }
}
