package pt.mataventuras.domain.prize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.mataventuras.domain.model.AgeBand

class PrizeBandsTest {
    @Test
    fun eachAgeHasItsOwnFourPrizes() {
        val young = PrizeOffers.composePrizes(AgeBand.THREE_TO_FIVE)
        val older = PrizeOffers.composePrizes(AgeBand.SIX_TO_EIGHT)
        assertEquals(
            setOf(ComposePrize.BALLOONS, ComposePrize.FISHING, ComposePrize.COLOURING, ComposePrize.BUBBLES),
            young.toSet(),
        )
        assertEquals(
            setOf(ComposePrize.SNAKE, ComposePrize.BREAKOUT, ComposePrize.TOWER, ComposePrize.RUNNER),
            older.toSet(),
        )
        assertEquals(ComposePrize.entries.size, young.size + older.size)
    }

    @Test
    fun theLimitEndsAtItsTimeAndZeroMeansNoLimit() {
        val deadline = PrizeClock.deadlineMs(1_000L, 120)
        assertEquals(121_000L, deadline)
        assertFalse(PrizeClock.expired(deadline - 1, deadline, 120))
        assertTrue(PrizeClock.expired(deadline, deadline, 120))
        assertEquals(Long.MAX_VALUE, PrizeClock.deadlineMs(1_000L, 0))
        assertFalse(PrizeClock.expired(Long.MAX_VALUE, Long.MAX_VALUE, 0))
    }
}
