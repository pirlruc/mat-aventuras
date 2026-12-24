package pt.mataventuras.app.prize

import android.content.Context
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.BlockRule
import pt.mataventuras.domain.prize.ColourBoard
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.FishMark
import pt.mataventuras.domain.prize.PaintColour
import pt.mataventuras.domain.prize.PaintPartName
import pt.mataventuras.domain.prize.PrizeAsk
import pt.mataventuras.domain.prize.PrizeDirection
import pt.mataventuras.domain.prize.PrizeOutcome
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSum
import pt.mataventuras.domain.prize.PrizeUiState
import pt.mataventuras.domain.prize.SnakeBoard
import pt.mataventuras.domain.prize.SumSign

private val CARDS: Map<ComposePrize, Int> =
    mapOf(
        ComposePrize.BALLOONS to R.string.prize_card_balloons,
        ComposePrize.FISHING to R.string.prize_card_fishing,
        ComposePrize.COLOURING to R.string.prize_card_colouring,
        ComposePrize.BUBBLES to R.string.prize_card_bubbles,
        ComposePrize.SNAKE to R.string.prize_card_snake,
        ComposePrize.BREAKOUT to R.string.prize_card_breakout,
        ComposePrize.TOWER to R.string.prize_card_tower,
        ComposePrize.RUNNER to R.string.prize_card_runner,
    )

/** The question and the name of a fish, for each drawing. */
private val FISH: Map<FishMark, Pair<Int, Int>> =
    mapOf(
        FishMark.CIRCLE to (R.string.prize_ask_fish_circle to R.string.prize_fish_circle),
        FishMark.TRIANGLE to (R.string.prize_ask_fish_triangle to R.string.prize_fish_triangle),
        FishMark.SQUARE to (R.string.prize_ask_fish_square to R.string.prize_fish_square),
        FishMark.STAR to (R.string.prize_ask_fish_star to R.string.prize_fish_star),
        FishMark.HEART to (R.string.prize_ask_fish_heart to R.string.prize_fish_heart),
        FishMark.MOON to (R.string.prize_ask_fish_moon to R.string.prize_fish_moon),
    )

private val PARTS: Map<PaintPartName, Int> =
    mapOf(
        PaintPartName.SAIL to R.string.prize_ask_paint_sail,
        PaintPartName.HULL to R.string.prize_ask_paint_hull,
        PaintPartName.SUN to R.string.prize_ask_paint_sun,
        PaintPartName.SCOOP to R.string.prize_ask_paint_scoop,
        PaintPartName.CONE to R.string.prize_ask_paint_cone,
        PaintPartName.ROOF to R.string.prize_ask_paint_roof,
        PaintPartName.WALL to R.string.prize_ask_paint_wall,
        PaintPartName.DOOR to R.string.prize_ask_paint_door,
        PaintPartName.TREE to R.string.prize_ask_paint_tree,
        PaintPartName.HEAD to R.string.prize_ask_paint_head,
        PaintPartName.BODY to R.string.prize_ask_paint_body,
        PaintPartName.TAIL to R.string.prize_ask_paint_tail,
        PaintPartName.FIN to R.string.prize_ask_paint_fin,
        PaintPartName.WING to R.string.prize_ask_paint_wing,
        PaintPartName.PETAL to R.string.prize_ask_paint_petal,
        PaintPartName.CENTRE to R.string.prize_ask_paint_centre,
    )

private val COLOURS: Map<PaintColour, Int> =
    mapOf(
        PaintColour.RED to R.string.prize_colour_red,
        PaintColour.BLUE to R.string.prize_colour_blue,
        PaintColour.YELLOW to R.string.prize_colour_yellow,
        PaintColour.GREEN to R.string.prize_colour_green,
        PaintColour.ORANGE to R.string.prize_colour_orange,
        PaintColour.PURPLE to R.string.prize_colour_purple,
    )

/** How a sum is written and how it is said. */
private val SUMS: Map<SumSign, Pair<Int, Int>> =
    mapOf(
        SumSign.PLUS to (R.string.prize_sum_plus to R.string.prize_ask_plus),
        SumSign.MINUS to (R.string.prize_sum_minus to R.string.prize_ask_minus),
        SumSign.TIMES to (R.string.prize_sum_times to R.string.prize_ask_times),
    )

private val STEERS: Map<PrizeDirection, Int> =
    mapOf(
        PrizeDirection.UP to R.string.prize_steer_up,
        PrizeDirection.DOWN to R.string.prize_steer_down,
        PrizeDirection.LEFT to R.string.prize_steer_left,
        PrizeDirection.RIGHT to R.string.prize_steer_right,
    )

/** What to do in [prize], for the intro card. */
internal fun Context.prizeCard(prize: ComposePrize): String = getString(CARDS.getValue(prize))

/** The question of [ask] as a sentence. The speech and the screen reader use it. */
internal fun Context.prizeAsk(ask: PrizeAsk): String =
    when (ask) {
        is PrizeAsk.Balloon -> getString(R.string.prize_ask_balloon, ask.number)
        is PrizeAsk.Fish -> getString(FISH.getValue(ask.mark).first)
        is PrizeAsk.Paint -> getString(PARTS.getValue(ask.part), paintName(ask.colour))
        is PrizeAsk.Count -> getString(R.string.prize_ask_count, ask.numbers[nextStep(ask)])
        is PrizeAsk.Answer -> getString(SUMS.getValue(ask.sum.sign).second, ask.sum.left, ask.sum.right)
        is PrizeAsk.Blocks -> blockLine(ask.rule)
    }

/** The place of the number to pop. After the last one it stays there. */
internal fun nextStep(ask: PrizeAsk.Count): Int = ask.step.coerceAtMost(ask.numbers.lastIndex)

private fun Context.blockLine(rule: BlockRule): String =
    when (rule) {
        BlockRule.Even -> getString(R.string.prize_ask_even)
        BlockRule.Odd -> getString(R.string.prize_ask_odd)
        is BlockRule.MoreThan -> getString(R.string.prize_ask_more, rule.number)
        is BlockRule.LessThan -> getString(R.string.prize_ask_less, rule.number)
        is BlockRule.Makes -> getString(R.string.prize_ask_makes, rule.number)
    }

/** What the ask card of ages 6–8 shows: the sum with its signs, or the sentence. */
internal fun Context.prizeAskShown(ask: PrizeAsk): String =
    if (ask is PrizeAsk.Answer) getString(R.string.prize_sum_open, sumShown(ask.sum)) else prizeAsk(ask)

/** [sum] with its signs. */
internal fun Context.sumShown(sum: PrizeSum): String =
    getString(SUMS.getValue(sum.sign).first, sum.left, sum.right)

/** The name of a paint. */
internal fun Context.paintName(colour: PaintColour): String = getString(COLOURS.getValue(colour))

/** The name of a fish. */
internal fun Context.fishName(mark: FishMark): String = getString(FISH.getValue(mark).second)

/** The name of an arrow. */
internal fun Context.steerName(direction: PrizeDirection): String = getString(STEERS.getValue(direction))

/** The name of the part [index]. It says when the part shines and when it is ready. */
internal fun Context.partName(
    board: ColourBoard,
    index: Int,
): String {
    val id =
        when (index) {
            in board.painted -> R.string.prize_part_done
            board.part -> R.string.prize_part_asked
            else -> R.string.prize_part
        }
    return getString(id, index + 1)
}

/** Where the snake and the apples are, for a screen reader. */
internal fun Context.gardenLine(board: SnakeBoard): String {
    val head = board.body.first()
    val snake = getString(R.string.prize_garden, head.column + 1, head.row + 1)
    val apples =
        board.apples.map { (index, cell) ->
            getString(R.string.prize_apple, board.round.options[index], cell.column + 1, cell.row + 1)
        }
    return (listOf(snake) + apples).joinToString(" ")
}

/** What the game says now. It is empty when there is nothing to say. */
internal fun Context.prizeLine(
    prize: ComposePrize,
    state: PrizeUiState,
): String =
    when (state.phase) {
        PrizePhase.INTRO -> prizeCard(prize)
        PrizePhase.COUNTDOWN, PrizePhase.PAUSED -> ""
        PrizePhase.PLAYING -> if (state.cue.outcome == PrizeOutcome.MISS) missLine(state) else prizeAsk(state.board.ask)
        PrizePhase.ROUND_CLEAR -> getString(R.string.prize_round_clear)
        PrizePhase.WON -> getString(R.string.prize_win_title)
    }

private fun Context.missLine(state: PrizeUiState): String =
    getString(R.string.prize_cue_miss) + " " + prizeAsk(state.board.ask)

/** The short message over the field after a cue. */
internal fun cueText(outcome: PrizeOutcome): Int =
    if (outcome == PrizeOutcome.MISS) R.string.prize_cue_miss else R.string.prize_cue_hit
