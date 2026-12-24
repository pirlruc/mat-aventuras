package pt.mataventuras.domain.prize

import kotlin.random.Random

/**
 * A place on the game field. Both axes go from 0 to 1, from the top left corner.
 */
data class PrizePoint(
    val x: Float,
    val y: Float,
)

/**
 * A rectangle on the game field, in the units of [PrizePoint].
 */
data class PrizeRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * Where the child steers.
 */
enum class PrizeDirection(
    val dx: Int,
    val dy: Int,
) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0),
}

/**
 * Everything the screen can tell a [PrizeSession].
 */
sealed interface PrizeUiEvent {
    /** The child read the card and wants to play. */
    data object Start : PrizeUiEvent

    /** Stops the game until [Resume]. */
    data object Pause : PrizeUiEvent

    /** Leaves the pause card. */
    data object Resume : PrizeUiEvent

    /** Goes to the win card. Only a debug build sends it. */
    data object Win : PrizeUiEvent

    /** [deltaMs] passed since the last frame. */
    data class Tick(
        val deltaMs: Long,
    ) : PrizeUiEvent
}

/**
 * A move inside a game. It counts only while the game is running.
 */
sealed interface PrizeMove : PrizeUiEvent {
    /** A tap on the thing at [index]. */
    data class Choose(
        val index: Int,
    ) : PrizeMove

    /** A tap on the part [index] of the picture. */
    data class Paint(
        val index: Int,
    ) : PrizeMove

    /** One step to [direction]. */
    data class Steer(
        val direction: PrizeDirection,
    ) : PrizeMove

    /** A drag to the place [x] of the field. */
    data class SlideTo(
        val x: Float,
    ) : PrizeMove
}

/**
 * What a move or a tick did.
 */
enum class PrizeOutcome {
    NONE,
    HIT,
    MISS,
    CLEARED,
}

/**
 * What the game asks for. The screen turns it into a picture, a text, and speech.
 */
sealed interface PrizeAsk {
    /** Pop the balloon with [number]. */
    data class Balloon(
        val number: Int,
    ) : PrizeAsk

    /** Catch the fish with [mark]. */
    data class Fish(
        val mark: FishMark,
    ) : PrizeAsk

    /** Paint [part] with [colour]. */
    data class Paint(
        val part: PaintPartName,
        val colour: PaintColour,
    ) : PrizeAsk

    /** Pop [numbers] in order. The next one is at [step]. */
    data class Count(
        val numbers: List<Int>,
        val step: Int,
    ) : PrizeAsk

    /** Find the result of [sum]. */
    data class Answer(
        val sum: PrizeSum,
    ) : PrizeAsk

    /** Break the blocks that follow [rule]. */
    data class Blocks(
        val rule: BlockRule,
    ) : PrizeAsk
}

/**
 * One game field. Each game has its own class.
 */
sealed interface PrizeBoard {
    val ask: PrizeAsk
}

/**
 * The [board] after a move. [item] is the thing that was touched.
 */
internal data class PrizeTurn<B : PrizeBoard>(
    val board: B,
    val outcome: PrizeOutcome = PrizeOutcome.NONE,
    val item: Int = NO_ITEM,
    val stars: Int = 0,
)

/** No thing was touched. */
internal const val NO_ITEM: Int = -1

/**
 * The rules of one game. They hold no state: every function returns a new board.
 */
internal interface PrizeRules<B : PrizeBoard> {
    /** The field for [round]. [previous] is the last field, so its question is not asked again. */
    fun deal(
        round: Int,
        previous: B?,
    ): B

    /** The field [seconds] later. */
    fun tick(
        board: B,
        seconds: Float,
    ): PrizeTurn<B>

    /** The field after [move]. */
    fun play(
        board: B,
        move: PrizeMove,
    ): PrizeTurn<B>
}

/**
 * One of [items], and never [last] when there is another one.
 */
internal fun <T> Random.other(
    items: List<T>,
    last: T?,
): T {
    val fresh = items.filter { it != last }.ifEmpty { items }
    return fresh[nextInt(fresh.size)]
}
