package pt.mataventuras.app.ui.parent

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.R
import pt.mataventuras.app.ui.container
import pt.mataventuras.data.pin.PinKeyException
import pt.mataventuras.domain.parent.PinGate

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34])
class ParentGateStateTest {
    private val container = container()

    private fun state() = ParentGateState(container.pinRepository, PinGate(container.pinPolicy))

    @After
    fun clear() = runBlocking { container.pinRepository.clear() }

    @Test
    fun theFirstPinNeedsAnAdultAndTheSamePinTwice() =
        runBlocking {
            val gate = state()
            assertEquals(GateStep.LOADING, gate.step)
            gate.load()
            assertEquals(GateStep.HOLD, gate.step)
            gate.adultPassed()
            assertEquals(GateLine(R.string.pin_set_ask), gate.line)
            gate.submit("12", "12")
            assertEquals(R.string.pin_four_digits, gate.line.text)
            gate.submit("1234", "4321")
            assertEquals(R.string.pin_mismatch, gate.line.text)
            assertEquals(GateStep.PIN, gate.step)
            gate.submit("1234", "1234")
            assertEquals(GateStep.OPEN, gate.step)
            assertFalse(gate.busy)
        }

    @Test
    fun aKnownPinOpensAndWrongOnesRunOut() =
        runBlocking {
            state().run {
                load()
                adultPassed()
                submit("1234", "1234")
            }
            val gate = state()
            gate.load()
            assertEquals(GateStep.PIN, gate.step)
            assertFalse(gate.choosing)
            gate.submit("0000", "")
            assertEquals(R.string.pin_wrong_remaining, gate.line.text)
            val left = gate.line.remaining
            assertTrue(left > 0)
            repeat(left) { gate.submit("0000", "") }
            assertEquals(R.string.pin_locked, gate.line.text)
            gate.submit("1234", "")
            assertEquals("a locked gate does not take the right PIN", GateStep.PIN, gate.step)
        }

    @Test
    fun aPinThatDisappearedIsNotAnOpenDoor() =
        runBlocking {
            state().run {
                load()
                adultPassed()
                submit("1234", "1234")
            }
            val gate = state()
            gate.load()
            container.pinRepository.clear()
            gate.submit("1234", "")
            assertEquals(GateStep.PIN, gate.step)
            assertEquals(R.string.pin_missing, gate.line.text)
        }

    @Test
    fun aLostKeyLeadsToANewPin() =
        runBlocking {
            container.pinRepository.failNextRead(PinKeyException(IllegalStateException("gone")))
            val gate = state()
            gate.load()
            assertEquals(GateStep.RESET, gate.step)
            gate.reset()
            assertTrue(gate.choosing)
            gate.submit("4321", "4321")
            assertEquals(GateStep.OPEN, gate.step)
        }

    @Test
    fun aBadRecordNeverOpensTheDoor() =
        runBlocking {
            listOf(IllegalArgumentException("bad"), IllegalStateException("bad")).forEach { error ->
                container.pinRepository.failNextRead(error)
                val gate = state()
                gate.load()
                assertEquals(GateStep.PIN, gate.step)
                assertEquals(R.string.pin_missing, gate.line.text)
                assertFalse(gate.choosing)
            }
        }

    @Test
    fun aPinSavedMeanwhileIsNotReplaced() =
        runBlocking {
            val gate = state()
            gate.load()
            gate.adultPassed()
            state().run {
                load()
                adultPassed()
                submit("1234", "1234")
            }
            gate.submit("4321", "4321")
            assertEquals(GateStep.PIN, gate.step)
            gate.submit("1234", "1234")
            assertEquals(GateStep.OPEN, gate.step)
        }

    @Test
    fun leavingThePageWhileItReadsIsNotABadRecord() {
        container.pinRepository.failNextRead(CancellationException("left"))
        val gate = state()
        assertThrows(CancellationException::class.java) { runBlocking { gate.load() } }
        assertEquals(GateStep.LOADING, gate.step)
    }
}
