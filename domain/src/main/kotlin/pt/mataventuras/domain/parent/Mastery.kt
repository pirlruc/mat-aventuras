package pt.mataventuras.domain.parent

import pt.mataventuras.domain.model.LearningModule

/** Band shown on the mastery map. */
enum class MasteryBand {
    /** Accuracy under 50%. */
    BELOW_50,

    /** Accuracy from 50% up to, but not including, 80%. */
    FROM_50_TO_79,

    /** Accuracy of 80% or more. */
    FROM_80,
}

/** Topics of the Portuguese primary curriculum (Aprendizagens Essenciais, 1.º ciclo). */
enum class EssentialTopic(
    val modules: Set<LearningModule>,
) {
    NATURAL_NUMBERS(setOf(LearningModule.COUNTING, LearningModule.NUMBERS, LearningModule.ORDER)),
    ADDITION(setOf(LearningModule.ADDITION)),
    SUBTRACTION(setOf(LearningModule.SUBTRACTION)),
    MULTIPLICATION(setOf(LearningModule.MULTIPLICATION)),
    DIVISION(setOf(LearningModule.DIVISION)),
    FRACTIONS(setOf(LearningModule.FRACTION)),
    SHAPES(setOf(LearningModule.SHAPES, LearningModule.SORT, LearningModule.SHADOW, LearningModule.TANGRAM)),
    LENGTH(setOf(LearningModule.SIZE)),
    TIME(setOf(LearningModule.CLOCK)),
    MONEY(setOf(LearningModule.MONEY)),
    GEOMETRY(setOf(LearningModule.DOTS)),
    PATTERNS(setOf(LearningModule.PATTERNS)),
    SOUNDS(setOf(LearningModule.LETTERS, LearningModule.SPELL, LearningModule.CLAPS)),
    READING(setOf(LearningModule.WORDS)),
    PROBLEMS(
        setOf(LearningModule.LOGIC, LearningModule.WORD_PROBLEM, LearningModule.ODD_ONE, LearningModule.MEMORY),
    ),
}

/**
 * One module cell of the map.
 */
data class MasteryCell(
    val module: LearningModule,
    val topic: EssentialTopic,
    val band: MasteryBand,
    val hits: Int,
    val misses: Int,
)

/** Topic that [module] practises. */
fun essentialTopic(module: LearningModule): EssentialTopic = EssentialTopic.entries.first { module in it.modules }

/**
 * Band for an accuracy in 0..1. Callers with no attempts omit the cell instead.
 */
fun masteryBand(accuracy: Double): MasteryBand =
    when {
        accuracy >= HIGH_FROM -> MasteryBand.FROM_80
        accuracy >= MID_FROM -> MasteryBand.FROM_50_TO_79
        else -> MasteryBand.BELOW_50
    }

/**
 * Module rows for [summary]. An empty history returns an empty list.
 */
fun masteryGrid(summary: ParentSummary): List<MasteryCell> =
    summary.byModule.map { row ->
        MasteryCell(
            module = row.module,
            topic = essentialTopic(row.module),
            band = masteryBand(row.accuracy),
            hits = row.hits,
            misses = row.misses,
        )
    }

private const val MID_FROM: Double = 0.5
private const val HIGH_FROM: Double = 0.8
