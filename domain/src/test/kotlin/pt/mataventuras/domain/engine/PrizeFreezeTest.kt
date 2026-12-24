package pt.mataventuras.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrizeFreezeTest {
    @Test
    fun runnerIgnoresButtonsUntilTheFreezeEndsAndTheHoldLifts() {
        val engine = Platformer2dEngine()
        val frozen = engine.initial().copy(freeze = 1f, x = 10f, vx = 4f)
        val held = engine.step(frozen, 0.2f, jumping = true, moveX = 1f)
        assertEquals(0f, held.vx, 0f)
        assertTrue(held.freeze < 1f)
        assertTrue(held.awaitRelease)
        val stillHeld = engine.step(held.copy(freeze = 0f), 0.05f, jumping = true, moveX = 1f)
        assertEquals(0f, stillHeld.vx, 0f)
        assertTrue(stillHeld.awaitRelease)
        val released = engine.step(stillHeld, 0.05f, jumping = false, moveX = 0f)
        assertFalse(released.awaitRelease)
        val dead = engine.step(engine.initial().copy(alive = false, freeze = 1f), 0.1f, true, 1f)
        assertFalse(dead.awaitRelease)
        val done = engine.step(engine.initial().copy(finished = true), 0.1f, false, 0f)
        assertTrue(done.finished)
    }

    @Test
    fun enemyHitFreezesUntilTheHoldLifts() {
        val level =
            PlatformerWorld.DEFAULT.copy(
                enemies = listOf(PlatformerEnemy(0f, 1f, 1f)),
                powerups = emptyList(),
            )
        val engine = Platformer2dEngine(level = level)
        val hit =
            engine.step(
                engine.initial().copy(x = 0.2f, onGround = true, form = 0, elapsed = 0.1f),
                0.05f,
                jumping = false,
                moveX = 0f,
            )
        assertEquals(PrizeTuning.rules.runner.freeze, hit.freeze, 0.001f)
        assertTrue(hit.awaitRelease)
        val held = engine.step(hit, 0.05f, jumping = true, moveX = 1f)
        assertEquals(0f, held.vx, 0f)
        assertTrue(held.awaitRelease)
    }

    @Test
    fun climbIgnoresButtonsDuringTheFreeze() {
        val engine = ClimbEngine()
        val frozen = engine.initial().copy(freeze = 1f)
        val next = engine.step(frozen, 0.1f, moveX = 1f, jumping = true)
        assertEquals(0f, next.vy, 0f)
        assertTrue(next.freeze < 1f)
        assertTrue(next.awaitRelease)
        val dead = engine.step(engine.initial().copy(alive = false), 0.1f, 1f, true)
        assertFalse(dead.awaitRelease)
        val lettingGo = engine.step(next.copy(freeze = 0f), 0.05f, moveX = 0f, jumping = false)
        assertFalse(lettingGo.awaitRelease)
    }

    @Test
    fun composeRunnerIsTheNumberGate() {
        assertEquals("RUNNER_GATE", PrizeBrief.composeKey("RUNNER"))
        assertEquals("SNAKE", PrizeBrief.composeKey("SNAKE"))
    }
}
