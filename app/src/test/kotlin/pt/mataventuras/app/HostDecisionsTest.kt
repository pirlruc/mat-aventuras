package pt.mataventuras.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.mataventuras.app.di.pinIterationsFor
import pt.mataventuras.app.di.roomAllowsMainThread
import pt.mataventuras.app.engine.OffroadRacerLoop
import pt.mataventuras.app.engine.Platformer2dLoop
import pt.mataventuras.app.engine.kartHoldControls
import pt.mataventuras.app.engine.kartKeepsTicking
import pt.mataventuras.app.engine.noteRunnerJump
import pt.mataventuras.app.engine.runnerHoldControls
import pt.mataventuras.app.engine.runnerKeepsTicking
import pt.mataventuras.domain.parent.PinPolicy

class HostDecisionsTest {
    @Test
    fun hostDecisionsCoverBothSides() {
        assertFalse(runnerKeepsTicking(finished = true, alive = true, frames = 0, limit = 2))
        assertFalse(runnerKeepsTicking(finished = false, alive = false, frames = 0, limit = 2))
        assertFalse(runnerKeepsTicking(finished = false, alive = true, frames = 2, limit = 2))
        assertTrue(runnerKeepsTicking(finished = false, alive = true, frames = 0, limit = 2))
        assertFalse(kartKeepsTicking(finished = true, frames = 0, limit = 2))
        assertFalse(kartKeepsTicking(finished = false, frames = 2, limit = 2))
        assertTrue(kartKeepsTicking(finished = false, frames = 0, limit = 2))

        val loop = Platformer2dLoop()
        noteRunnerJump(loop, flickX = 0f, flickY = -10f)
        assertFalse(loop.jumping)
        noteRunnerJump(loop, flickX = 0f, flickY = -80f)
        assertTrue(loop.jumping)
    }

    @Test
    fun holdButtonsSetAndClearTheNativeLoops() {
        val runner = Platformer2dLoop()
        runnerHoldControls(runner).forEach { control ->
            control.onPress()
            control.onRelease()
        }
        assertEquals(0f, runner.moveX)
        assertFalse(runner.jumping)

        val kart = OffroadRacerLoop()
        assertEquals(3, kartHoldControls(kart).map { it.label }.toSet().size)
        kartHoldControls(kart).forEach { control ->
            control.onPress()
            control.onRelease()
        }
    }

    @Test
    fun onlyTestsGetAFastPinAndAPlainDatabase() {
        val phone = "google/panther/panther:16/user/release-keys"
        assertEquals(PinPolicy.ITERATIONS, pinIterationsFor(phone))
        assertFalse(roomAllowsMainThread(phone))
        assertTrue(pinIterationsFor("robolectric") < PinPolicy.ITERATIONS)
        assertTrue(roomAllowsMainThread("robolectric"))
    }
}
