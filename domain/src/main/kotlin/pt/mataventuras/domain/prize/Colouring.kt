package pt.mataventuras.domain.prize

import kotlin.random.Random

/**
 * The paints. The screen gives each one a sign too, so the colour is not the only cue.
 */
enum class PaintColour {
    RED,
    BLUE,
    YELLOW,
    GREEN,
    ORANGE,
    PURPLE,
}

/**
 * The parts a picture can have.
 */
enum class PaintPartName {
    SAIL,
    HULL,
    SUN,
    SCOOP,
    CONE,
    ROOF,
    WALL,
    DOOR,
    TREE,
    HEAD,
    BODY,
    TAIL,
    FIN,
    WING,
    PETAL,
    CENTRE,
}

/**
 * One part of a picture. [touch] is where the child taps, in the square of the picture.
 */
data class PaintPart(
    val name: PaintPartName,
    val touch: PrizeRect,
)

/**
 * The pictures. No part is smaller than 0.3 of the picture, so a small finger can hit it.
 */
enum class PaintPicture(
    val round: Int,
    val parts: List<PaintPart>,
) {
    BOAT(
        0,
        listOf(
            PaintPart(PaintPartName.SAIL, PrizeRect(0.12f, 0.02f, 0.62f, 0.62f)),
            PaintPart(PaintPartName.HULL, PrizeRect(0.08f, 0.65f, 0.92f, 0.97f)),
            PaintPart(PaintPartName.SUN, PrizeRect(0.66f, 0.02f, 0.98f, 0.34f)),
        ),
    ),
    ICE_CREAM(
        0,
        listOf(
            PaintPart(PaintPartName.SCOOP, PrizeRect(0.26f, 0.01f, 0.74f, 0.32f)),
            PaintPart(PaintPartName.SCOOP, PrizeRect(0.18f, 0.33f, 0.82f, 0.64f)),
            PaintPart(PaintPartName.CONE, PrizeRect(0.24f, 0.66f, 0.76f, 0.99f)),
        ),
    ),
    HOUSE(
        1,
        listOf(
            PaintPart(PaintPartName.ROOF, PrizeRect(0.02f, 0.04f, 0.68f, 0.40f)),
            PaintPart(PaintPartName.WALL, PrizeRect(0.06f, 0.42f, 0.36f, 0.94f)),
            PaintPart(PaintPartName.DOOR, PrizeRect(0.37f, 0.50f, 0.67f, 0.94f)),
            PaintPart(PaintPartName.TREE, PrizeRect(0.69f, 0.14f, 0.99f, 0.94f)),
        ),
    ),
    FISH(
        1,
        listOf(
            PaintPart(PaintPartName.TAIL, PrizeRect(0.00f, 0.32f, 0.30f, 0.86f)),
            PaintPart(PaintPartName.BODY, PrizeRect(0.31f, 0.34f, 0.67f, 0.88f)),
            PaintPart(PaintPartName.HEAD, PrizeRect(0.68f, 0.34f, 1.00f, 0.86f)),
            PaintPart(PaintPartName.FIN, PrizeRect(0.32f, 0.02f, 0.68f, 0.33f)),
        ),
    ),
    BUTTERFLY(
        2,
        listOf(
            PaintPart(PaintPartName.WING, PrizeRect(0.01f, 0.06f, 0.34f, 0.49f)),
            PaintPart(PaintPartName.WING, PrizeRect(0.66f, 0.06f, 0.99f, 0.49f)),
            PaintPart(PaintPartName.WING, PrizeRect(0.03f, 0.52f, 0.34f, 0.92f)),
            PaintPart(PaintPartName.WING, PrizeRect(0.66f, 0.52f, 0.97f, 0.92f)),
            PaintPart(PaintPartName.BODY, PrizeRect(0.35f, 0.12f, 0.65f, 0.92f)),
        ),
    ),
    FLOWER(
        2,
        listOf(
            PaintPart(PaintPartName.PETAL, PrizeRect(0.33f, 0.01f, 0.67f, 0.33f)),
            PaintPart(PaintPartName.PETAL, PrizeRect(0.67f, 0.34f, 0.99f, 0.66f)),
            PaintPart(PaintPartName.PETAL, PrizeRect(0.33f, 0.67f, 0.67f, 0.99f)),
            PaintPart(PaintPartName.PETAL, PrizeRect(0.01f, 0.34f, 0.33f, 0.66f)),
            PaintPart(PaintPartName.CENTRE, PrizeRect(0.34f, 0.34f, 0.66f, 0.66f)),
        ),
    ),
}

/**
 * Ages 3–5. Take the paint the game asks for and tap the part that shines.
 * [order] is the order in which the parts are asked.
 */
data class ColourBoard(
    val picture: PaintPicture,
    val order: List<Int>,
    val colour: PaintColour,
    val pots: List<PaintColour>,
    val held: PaintColour? = null,
    val painted: Map<Int, PaintColour> = emptyMap(),
) : PrizeBoard {
    /** The part that shines. When the picture is ready it is the last one. */
    val part: Int get() = order[painted.size.coerceAtMost(order.lastIndex)]

    override val ask: PrizeAsk get() = PrizeAsk.Paint(picture.parts[part].name, colour)
}

internal class ColourRules(
    private val random: Random,
) : PrizeRules<ColourBoard> {
    override fun deal(
        round: Int,
        previous: ColourBoard?,
    ): ColourBoard {
        val picture = random.other(PaintPicture.entries.filter { it.round == round }, null)
        val colour = random.other(PaintColour.entries, previous?.colour)
        return ColourBoard(picture, picture.parts.indices.shuffled(random), colour, potsWith(colour))
    }

    private fun potsWith(colour: PaintColour): List<PaintColour> {
        val others = PaintColour.entries.filter { it != colour }.shuffled(random)
        return (others.take(POTS - 1) + colour).shuffled(random)
    }

    /** The picture waits for the child. */
    override fun tick(
        board: ColourBoard,
        seconds: Float,
    ): PrizeTurn<ColourBoard> = PrizeTurn(board)

    override fun play(
        board: ColourBoard,
        move: PrizeMove,
    ): PrizeTurn<ColourBoard> =
        when (move) {
            is PrizeMove.Choose -> PrizeTurn(board.copy(held = board.pots.getOrNull(move.index) ?: board.held))
            is PrizeMove.Paint -> paint(board, move.index)
            else -> PrizeTurn(board)
        }

    private fun paint(
        board: ColourBoard,
        index: Int,
    ): PrizeTurn<ColourBoard> {
        if (index != board.part || board.held != board.colour) return PrizeTurn(board, PrizeOutcome.MISS, index)
        val next = board.copy(painted = board.painted + (index to board.colour), held = null)
        if (next.painted.size == board.order.size) return PrizeTurn(next, PrizeOutcome.CLEARED, index, 1)
        val colour = random.other(PaintColour.entries, board.colour)
        return PrizeTurn(next.copy(colour = colour, pots = potsWith(colour)), PrizeOutcome.HIT, index, 1)
    }

    private companion object {
        const val POTS: Int = 3
    }
}
