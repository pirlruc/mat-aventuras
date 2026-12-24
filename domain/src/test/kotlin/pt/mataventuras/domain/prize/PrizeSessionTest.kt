package pt.mataventuras.domain.prize

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PrizeSessionTest {
    @Test
    fun everyPrizeIsWonAfterThreeRoundsInBothSpeeds() {
        ComposePrize.entries.forEach { prize ->
            listOf(false, true).forEach { calm ->
                (1..8).forEach { seed ->
                    val session = PrizeSession(prize, Random(seed), calm)
                    PrizeRobot.playToTheEnd(session)
                    val end = session.state.value
                    val name = "$prize calm=$calm seed=$seed"
                    assertEquals(name, PrizePhase.WON, end.phase)
                    assertEquals(name, PrizeSession.ROUNDS - 1, end.round)
                    assertTrue(name, end.stars >= 7)
                }
            }
        }
    }

    @Test
    fun anySequenceOfEventsKeepsTheRules() {
        ComposePrize.entries.forEach { prize ->
            (1..40).forEach { seed ->
                val random = Random(seed)
                val session = PrizeSession(prize, Random(seed + 1_000), calm = seed % 2 == 0)
                var before = session.state.value
                repeat(1_500) {
                    val event = anyEvent(random)
                    session.onEvent(event)
                    val after = session.state.value
                    checkStep("$prize seed=$seed $event", before, after, event)
                    before = after
                }
            }
        }
    }

    private fun anyEvent(random: Random): PrizeUiEvent =
        when (random.nextInt(24)) {
            0 -> PrizeUiEvent.Start
            1 -> PrizeUiEvent.Pause
            2, 3 -> PrizeUiEvent.Resume
            in 4..7 -> PrizeMove.Choose(random.nextInt(-1, 7))
            in 8..9 -> PrizeMove.Paint(random.nextInt(-1, 6))
            in 10..12 -> PrizeMove.Steer(PrizeDirection.entries[random.nextInt(4)])
            13 -> PrizeMove.SlideTo(random.nextFloat() * 3f - 1f)
            else -> PrizeUiEvent.Tick(random.nextLong(-20, 400))
        }

    private fun checkStep(
        name: String,
        before: PrizeUiState,
        after: PrizeUiState,
        event: PrizeUiEvent,
    ) {
        assertTrue(name, after.stars >= before.stars)
        assertTrue(name, after.misses >= before.misses)
        assertTrue(name, after.round in before.round..minOf(before.round + 1, PrizeSession.ROUNDS - 1))
        assertTrue(name, after.clockMs - before.clockMs in 0..PrizeSession.MAX_STEP_MS)
        assertTrue(name, after.cue.serial - before.cue.serial in 0..1)
        assertTrue(name, after.cueLeft in 0f..1f)
        val won = after.phase == PrizePhase.WON && before.phase != PrizePhase.WON
        if (won) {
            assertEquals(name, PrizePhase.ROUND_CLEAR, before.phase)
            assertEquals(name, PrizeSession.ROUNDS - 1, before.round)
        }
        if (after.misses > before.misses) assertEquals(name, PrizePhase.PLAYING, after.phase)
        if (before.phase != PrizePhase.PLAYING && event is PrizeMove) assertSame(name, before, after)
        if (before.phase == PrizePhase.PLAYING && before.round == after.round && after.stars > before.stars) {
            assertNotEquals(name, before.cue.serial, after.cue.serial)
        }
    }

    @Test
    fun theCountGoesThreeTwoOneBeforePlay() {
        val session = PrizeSession(ComposePrize.BALLOONS, Random(1))
        session.onEvent(PrizeUiEvent.Tick(50))
        assertEquals(PrizePhase.INTRO, session.state.value.phase)
        session.onEvent(PrizeUiEvent.Start)
        val seen = ArrayList<Int>()
        while (session.state.value.phase == PrizePhase.COUNTDOWN) {
            seen += session.state.value.countdown
            session.onEvent(PrizeUiEvent.Tick(50))
        }
        assertEquals(listOf(3, 2, 1), seen.distinct())
        assertEquals(PrizePhase.PLAYING, session.state.value.phase)
        session.onEvent(PrizeUiEvent.Start)
        assertEquals(PrizePhase.PLAYING, session.state.value.phase)
    }

    @Test
    fun pauseStopsTheGameAndResumeCountsInAgain() {
        val session = PrizeSession(ComposePrize.BALLOONS, Random(1))
        session.onEvent(PrizeUiEvent.Pause)
        assertEquals(PrizePhase.INTRO, session.state.value.phase)
        session.onEvent(PrizeUiEvent.Resume)
        assertEquals(PrizePhase.INTRO, session.state.value.phase)
        PrizeRobot.begin(session)
        session.onEvent(PrizeUiEvent.Pause)
        val paused = session.state.value
        session.onEvent(PrizeUiEvent.Tick(50))
        session.onEvent(PrizeUiEvent.Pause)
        session.onEvent(PrizeRobot.move(paused.board))
        assertSame(paused, session.state.value)
        session.onEvent(PrizeUiEvent.Resume)
        assertEquals(PrizePhase.COUNTDOWN, session.state.value.phase)
        assertEquals(paused.board, session.state.value.board)
    }

    @Test
    fun aPauseOnTheRoundBannerGoesBackToTheBanner() {
        val session = PrizeSession(ComposePrize.BUBBLES, Random(2))
        PrizeRobot.begin(session)
        while (session.state.value.phase == PrizePhase.PLAYING) {
            session.onEvent(PrizeRobot.move(session.state.value.board))
        }
        assertEquals(PrizePhase.ROUND_CLEAR, session.state.value.phase)
        session.onEvent(PrizeUiEvent.Pause)
        session.onEvent(PrizeUiEvent.Resume)
        assertEquals(PrizePhase.ROUND_CLEAR, session.state.value.phase)
        session.onEvent(PrizeUiEvent.Win)
        assertEquals(PrizePhase.WON, session.state.value.phase)
        session.onEvent(PrizeUiEvent.Pause)
        assertEquals(PrizePhase.WON, session.state.value.phase)
    }

    @Test
    fun theEffectOfACueFadesOnTheThingThatWasTouched() {
        val session = PrizeSession(ComposePrize.BALLOONS, Random(3))
        assertEquals(0f, session.state.value.cueLeft)
        PrizeRobot.begin(session)
        val right = (PrizeRobot.move(session.state.value.board) as PrizeMove.Choose).index
        val wrong = (right + 1) % 3
        session.onEvent(PrizeMove.Choose(wrong))
        assertEquals(1f, session.state.value.missOn(wrong))
        assertEquals(0f, session.state.value.missOn(right))
        assertEquals(0f, session.state.value.hitOn(wrong))
        session.onEvent(PrizeMove.Choose(right))
        assertEquals(1f, session.state.value.hitOn(right))
        assertEquals(0f, session.state.value.hitOn(wrong))
        assertEquals(0f, session.state.value.missOn(wrong))
        repeat(30) { session.onEvent(PrizeUiEvent.Tick(50)) }
        assertEquals(0f, session.state.value.hitOn(right))
    }

    @Test
    fun twoSeedsGiveTwoGames() {
        ComposePrize.entries.forEach { prize ->
            val boards = (1..12).map { PrizeSession(prize, Random(it)).state.value.board }
            assertTrue("$prize", boards.distinct().size > 6)
        }
    }
}
