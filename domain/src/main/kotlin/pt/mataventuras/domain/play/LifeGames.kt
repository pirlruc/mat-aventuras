package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.text.Phrase
import pt.mataventuras.domain.text.TextId

/** Clock and money. */
internal object LifeGames {
    private const val HOUR = 60
    private const val HALF_DAY = 12 * HOUR
    private const val EURO = 100

    /** Whole hours first, then halves, then quarters, then every five minutes. */
    private fun time(deal: Deal): Int {
        val step = listOf(HOUR, HOUR / 2, HOUR / 4, 5)[deal.level]
        return deal.roll(0 until HALF_DAY / step) * step
    }

    /** Three other times. One has the same minutes and another hour, which is the usual mistake. */
    private fun otherTimes(
        deal: Deal,
        time: Int,
    ): List<Int> {
        val shifts = listOf(HOUR, -HOUR, HOUR / 2, 2 * HOUR, HOUR * 3 / 2, 6 * HOUR)
        return deal.some(shifts.map { (time + it).mod(HALF_DAY) }.distinct(), 3)
    }

    fun readClock(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val time = time(deal)
        return Exercise(
            skill = skill,
            game = GameType.READ_CLOCK,
            key = "$time",
            prompt = Phrase(TextId.CLOCK_READ),
            play = deal.choice(written(deal, time), otherTimes(deal, time).map { written(deal, it) }),
            scene = Scene.Big(Face.Clock(time)),
        )
    }

    fun findClock(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val time = time(deal)
        return Exercise(
            skill = skill,
            game = GameType.FIND_CLOCK,
            key = "$time",
            prompt = Phrase(TextId.CLOCK_FIND, deal.language.time(time)),
            play = deal.choice(Face.Clock(time), otherTimes(deal, time).map { Face.Clock(it) }),
        )
    }

    fun later(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val time = time(deal)
        val hour = deal.level == 0 || deal.coin()
        val answer = (time + if (hour) HOUR else HOUR / 2).mod(HALF_DAY)
        return Exercise(
            skill = skill,
            game = GameType.LATER,
            key = "$hour$time",
            prompt = Phrase(if (hour) TextId.CLOCK_HOUR_LATER else TextId.CLOCK_HALF_LATER),
            play = deal.choice(written(deal, answer), otherTimes(deal, answer).map { written(deal, it) }),
            scene = Scene.Big(Face.Clock(time)),
        )
    }

    private fun written(
        deal: Deal,
        time: Int,
    ): Face = Face.Text(deal.language.time(time))

    /** Two to six coins. Small coins wait for the higher levels. */
    private fun coins(deal: Deal): List<Int> {
        val known = deal.language.coins.drop(if (deal.level < 2) 2 else 0)
        return List(deal.roll(2..3 + deal.level)) { deal.pick(known) }.sortedDescending()
    }

    private fun prices(
        deal: Deal,
        answer: Int,
    ): Play.Choice {
        val step = if (answer % 10 == 0) 10 else 5
        val wrong = deal.some(listOf(-2, -1, 1, 2, 5).map { answer + it * step }.filter { it > 0 }, 3)
        return deal.choice(priced(deal, answer), wrong.map { priced(deal, it) })
    }

    private fun priced(
        deal: Deal,
        cents: Int,
    ): Face = Face.Text(deal.language.price(cents))

    fun countMoney(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val coins = coins(deal)
        return Exercise(
            skill = skill,
            game = GameType.COUNT_MONEY,
            key = "$coins",
            prompt = Phrase(TextId.MONEY_TOTAL),
            play = prices(deal, coins.sum()),
            scene = Scene.Coins(coins),
        )
    }

    fun enoughMoney(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val coins = coins(deal)
        val price = coins.sum() + deal.pick(listOf(-20, -10, 0, 10, 20))
        return Exercise(
            skill = skill,
            game = GameType.ENOUGH_MONEY,
            key = "$coins$price",
            prompt = Phrase(TextId.MONEY_ENOUGH, deal.language.price(price)),
            play = deal.yesNo(coins.sum() >= price),
            scene = Scene.Coins(coins),
        )
    }

    fun change(
        skill: LearningModule,
        deal: Deal,
    ): Exercise {
        val paid = deal.pick(listOf(2, 5, 10).take(1 + deal.level.coerceAtLeast(1))) * EURO
        val step = if (deal.level < 2) EURO / 2 else EURO / 10
        val price = deal.roll(1 until paid / step) * step
        return Exercise(
            skill = skill,
            game = GameType.CHANGE,
            key = "$price/$paid",
            prompt = Phrase(TextId.MONEY_CHANGE, deal.language.price(price), deal.language.price(paid)),
            play = prices(deal, paid - price),
        )
    }
}
