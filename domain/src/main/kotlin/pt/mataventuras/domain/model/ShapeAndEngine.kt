package pt.mataventuras.domain.model

import kotlin.random.Random

/**
 * Shapes the lessons use. [sides] is 0 for a shape with no straight side, and
 * null for one a child is not asked to count.
 */
enum class GeometricShape(
    val sides: Int?,
) {
    CIRCLE(0),
    SQUARE(4),
    TRIANGLE(3),
    RECTANGLE(4),
    STAR(null),
    HEART(null),
    DIAMOND(4),
    PENTAGON(5),
    HEXAGON(6),
    OVAL(0),
}

/**
 * Reward engine kind. Age 3 stays on the 2D platformer; age 7 mixes 2D and 3D.
 */
enum class EngineKind {
    TWO_D,
    THREE_D,
}

/**
 * Default reward engine for an age band (kart at seven, platformer at three).
 */
fun engineKindFor(age: AgeBand): EngineKind =
    when (age) {
        AgeBand.THREE_TO_FIVE -> EngineKind.TWO_D
        AgeBand.SIX_TO_EIGHT -> EngineKind.THREE_D
    }

/**
 * Engine launched for one reward. Age 7 picks the platformer or the kart at random.
 */
fun pickRewardKind(
    age: AgeBand,
    random: Random = Random.Default,
): EngineKind =
    when (age) {
        AgeBand.THREE_TO_FIVE -> EngineKind.TWO_D
        AgeBand.SIX_TO_EIGHT -> if (random.nextBoolean()) EngineKind.TWO_D else EngineKind.THREE_D
    }
