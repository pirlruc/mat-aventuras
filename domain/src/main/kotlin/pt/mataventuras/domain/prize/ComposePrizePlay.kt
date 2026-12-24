package pt.mataventuras.domain.prize

import kotlin.random.Random
import pt.mataventuras.domain.engine.RewardCatalog
import pt.mataventuras.domain.engine.RewardGame
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.EngineKind

/**
 * Compose prize. Balloons are tap-only. The snake eats the right answer.
 */
enum class ComposePrize {
    BALLOONS,
    FISHING,
    COLOURING,
    BUBBLES,
    SNAKE,
    BREAKOUT,
    TOWER,
    RUNNER,
}

/**
 * A reward the child is about to open.
 */
sealed class PrizeOffer {
    /** Name that does not change between versions. */
    abstract val id: String

    /**
     * Godot or Canvas prize already in the catalog.
     */
    data class Godot(
        val game: RewardGame,
    ) : PrizeOffer() {
        override val id: String get() = "godot-${game.name}"
    }

    /**
     * Compose prize for this age band.
     */
    data class Compose(
        val prize: ComposePrize,
    ) : PrizeOffer() {
        override val id: String get() = "compose-${prize.name}"
    }
}

/**
 * Mixes the Godot prizes for an age with that band's Compose prize.
 */
object PrizeOffers {
    /**
     * A prize that is not in [played], the ids opened since every prize was last offered. The
     * prize at [special] comes first. When all were played, any but the last one can come.
     */
    fun next(
        age: AgeBand,
        played: List<String>,
        special: Int? = null,
        random: Random = Random.Default,
    ): PrizeOffer {
        val all = offers(age)
        val left = all.filter { it.id !in played }.ifEmpty { all.filter { it.id != played.last() } }
        return special?.let { pickAt(age, it) }?.takeIf { it in left } ?: left.random(random)
    }

    /** What was [played] once [offer] is open. The list starts again when every prize was played. */
    fun after(
        age: AgeBand,
        played: List<String>,
        offer: PrizeOffer,
    ): List<String> {
        val known = offers(age).map { it.id }
        val before = played.filter { it in known }
        return if (before.toSet().size == known.size) listOf(offer.id) else before + offer.id
    }

    /**
     * Prize at [index] for [age]. The same index always returns the same prize.
     */
    fun pickAt(
        age: AgeBand,
        index: Int,
    ): PrizeOffer {
        val list = offers(age)
        return list[index.mod(list.size)]
    }

    /**
     * Every prize [age] can open, Godot first and then Compose.
     */
    fun offers(age: AgeBand): List<PrizeOffer> {
        val godot = RewardCatalog.gamesFor(age, EngineKind.TWO_D).map { PrizeOffer.Godot(it) }
        val kart = kartOffers(age)
        val compose = composePrizes(age).map { PrizeOffer.Compose(it) }
        return godot + kart + compose
    }

    private fun kartOffers(age: AgeBand): List<PrizeOffer> {
        if (age != AgeBand.SIX_TO_EIGHT) return emptyList()
        return RewardCatalog.gamesFor(age, EngineKind.THREE_D).map { PrizeOffer.Godot(it) }
    }

    /**
     * Compose prizes for [age]. Ages 3–5 fish, colour, and pop. Ages 6–8 keep the snake.
     */
    fun composePrizes(age: AgeBand): List<ComposePrize> =
        if (age == AgeBand.THREE_TO_FIVE) {
            listOf(ComposePrize.BALLOONS, ComposePrize.FISHING, ComposePrize.COLOURING, ComposePrize.BUBBLES)
        } else {
            listOf(ComposePrize.SNAKE, ComposePrize.BREAKOUT, ComposePrize.TOWER, ComposePrize.RUNNER)
        }
}
