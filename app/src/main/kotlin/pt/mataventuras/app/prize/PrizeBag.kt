package pt.mataventuras.app.prize

import android.content.Context
import androidx.core.content.edit
import kotlin.random.Random
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.prize.PrizeOffer
import pt.mataventuras.domain.prize.PrizeOffers

/** Remembers which prizes were opened, so each one comes up before any comes twice. It holds nothing about a child. */
class PrizeBag(
    context: Context,
) {
    private val prefs = context.getSharedPreferences("prize_bag", Context.MODE_PRIVATE)

    /** The next prize for [age]. [special] is the prize of the day, which comes first. */
    fun draw(
        age: AgeBand,
        special: Int?,
        random: Random = Random.Default,
    ): PrizeOffer {
        val played = prefs.getString(age.name, "").orEmpty().split(SEPARATOR)
        val offer = PrizeOffers.next(age, played, special, random)
        val now = PrizeOffers.after(age, played, offer)
        prefs.edit { putString(age.name, now.joinToString(SEPARATOR)) }
        return offer
    }

    private companion object {
        const val SEPARATOR = ","
    }
}
