package pt.mataventuras.app.engine

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.domain.engine.OffroadCircuit
import pt.mataventuras.domain.engine.PlatformerWorld
import pt.mataventuras.domain.model.Mascot

/** The plain games that stand in when the engine does not start. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT")
class CanvasHostTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val results = mutableListOf<Boolean>()

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun theKartIsSteeredByTouchAndBackLeaves() {
        val circuit = OffroadCircuit(4)
        val loop = OffroadRacerLoop(circuit)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            NativeKartHost.KartPlay(loop, circuit, Mascot.SPEEDY_HEDGEHOG, frameLimit = 30) {
                results +=
                    it
            }
        }
        compose.mainClock.advanceTimeBy(100)
        assertTrue(compose.onRoot().captureToImage().width > 0)
        compose.onNodeWithTag("kart-course").performTouchInput {
            down(center)
            down(1, centerRight)
            moveBy(Offset(30f, 0f))
            up()
            up(1)
        }
        compose.onNodeWithTag("kart-course").performTouchInput {
            down(centerLeft)
            cancel()
        }
        back()
        compose.mainClock.advanceTimeBy(100)
        compose.waitForIdle()
        assertEquals(listOf(false), results)
    }

    @Test
    fun theRunnerJumpsOnAFlickAndBackLeaves() {
        val level = PlatformerWorld.random(2)
        val loop = Platformer2dLoop(level = level, ringsTarget = level.coins.size)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            NativeRunnerHost.RunnerPlay(
                loop,
                level,
                Mascot.HERO_PUP,
                frameLimit = 30,
            ) { results += it }
        }
        compose.mainClock.advanceTimeBy(100)
        assertTrue(compose.onRoot().captureToImage().width > 0)
        val course = compose.onNodeWithTag("runner-course")
        course.performTouchInput {
            down(center)
            moveBy(Offset(8f, -70f))
        }
        assertTrue(loop.jumping)
        course.performTouchInput { up() }
        for ((place, side) in listOf(0.9f to 1f, 0.1f to -1f)) {
            course.performTouchInput { down(percentOffset(place, 0.5f)) }
            assertEquals(side, loop.moveX)
            course.performTouchInput { up() }
            assertEquals("a lifted finger stops the runner", 0f, loop.moveX)
        }
        course.performTouchInput { down(percentOffset(0.9f, 0.5f)) }
        course.performTouchInput { cancel() }
        assertEquals("a lost finger stops the runner", 0f, loop.moveX)
        back()
        assertEquals(listOf(false), results)
    }

    @Test
    fun theRaceLineWarnsAboutTheEdgeAndTheBoost() {
        val resources = compose.activity.resources
        val state = OffroadRacerLoop(OffroadCircuit(4)).state.copy(offTrack = false, boostTimer = 0f)
        val plain = resources.kartHud(state, 480f)
        val off = resources.kartHud(state.copy(offTrack = true), 480f)
        val boost = resources.kartHud(state.copy(boostTimer = 1f), 480f)
        val done = resources.kartHud(state.copy(offTrack = true, finished = true, laps = state.lapsTarget), 480f)
        assertEquals(3, setOf(plain, off, boost).size)
        assertTrue("$done", "${state.lapsTarget} de ${state.lapsTarget}" in done)
    }

    @Test
    fun aRunGivesItsResultOnce() {
        val results = mutableListOf<Boolean>()
        val run = PrizeRun(going = { false }, tick = {}, won = { true }, onDone = { results += it })
        run.leave()
        runBlocking { run.play() }
        assertEquals(listOf(false), results)
        assertTrue(run.done)
    }
}
