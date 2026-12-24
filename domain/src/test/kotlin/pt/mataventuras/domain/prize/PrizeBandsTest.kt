package pt.mataventuras.domain.prize

import kotlin.random.Random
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

    @Test
    fun everyPrizeComesBeforeAnyComesTwice() {
        AgeBand.entries.forEach { age ->
            val all = PrizeOffers.offers(age).toSet()
            repeat(50) { seed ->
                val random = Random(seed)
                var played = listOf("a-prize-of-an-old-version")
                val seen =
                    List(all.size * 3) {
                        PrizeOffers.next(age, played, random = random).also {
                            played =
                                PrizeOffers.after(age, played, it)
                        }
                    }
                seen.chunked(all.size).forEach { round -> assertEquals("$age $seed", all, round.toSet()) }
                assertTrue("$age $seed", seen.zipWithNext().none { (one, two) -> one == two })
            }
        }
    }

    @Test
    fun thePrizeOfTheDayComesOnceAndNotAllDay() {
        val age = AgeBand.SIX_TO_EIGHT
        val special = PrizeOffers.pickAt(age, 3)
        val first = PrizeOffers.next(age, emptyList(), special = 3)
        assertEquals(special, first)
        val played = PrizeOffers.after(age, emptyList(), first)
        assertFalse(special == PrizeOffers.next(age, played, special = 3))
    }
}
