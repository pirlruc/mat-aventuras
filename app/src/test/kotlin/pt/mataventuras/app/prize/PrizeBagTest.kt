package pt.mataventuras.app.prize

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.prize.PrizeOffers

@RunWith(RobolectricTestRunner::class)
class PrizeBagTest {
    @Test
    fun theBagIsRememberedAfterTheAppIsClosed() {
        val context = RuntimeEnvironment.getApplication()
        AgeBand.entries.forEach { age ->
            val all = PrizeOffers.offers(age).toSet()
            val seen = List(all.size) { PrizeBag(context).draw(age, special = 1) }
            assertEquals(PrizeOffers.pickAt(age, 1), seen.first())
            assertEquals(all, seen.toSet())
        }
    }
}
