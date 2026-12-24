package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.LearningModule

/**
 * What a child picks at home. Each one mixes several skills. The skills stay the
 * stored keys, so progress from earlier versions still counts.
 */
enum class PlayCategory(
    val age: AgeBand,
    val skills: List<LearningModule>,
) {
    /** Counting and first sums. */
    YOUNG_NUMBERS(
        AgeBand.THREE_TO_FIVE,
        listOf(LearningModule.COUNTING, LearningModule.NUMBERS, LearningModule.ADDITION, LearningModule.DOTS),
    ),

    /** Shapes, colours, and sizes. */
    YOUNG_SHAPES(
        AgeBand.THREE_TO_FIVE,
        listOf(LearningModule.SHAPES, LearningModule.SORT, LearningModule.SHADOW, LearningModule.SIZE),
    ),

    /** Patterns and odd ones out. */
    YOUNG_LOGIC(
        AgeBand.THREE_TO_FIVE,
        listOf(LearningModule.LOGIC, LearningModule.PATTERNS, LearningModule.ODD_ONE),
    ),

    /** Pairs. */
    YOUNG_MEMORY(AgeBand.THREE_TO_FIVE, listOf(LearningModule.MEMORY)),

    /** First letters and claps. */
    YOUNG_LETTERS(AgeBand.THREE_TO_FIVE, listOf(LearningModule.LETTERS, LearningModule.CLAPS)),

    /** Numbers up to one hundred, adding, and taking away. */
    OLDER_NUMBERS(
        AgeBand.SIX_TO_EIGHT,
        listOf(LearningModule.NUMBERS, LearningModule.ORDER, LearningModule.ADDITION, LearningModule.SUBTRACTION),
    ),

    /** Times tables, sharing, and fractions. */
    OLDER_TIMES(
        AgeBand.SIX_TO_EIGHT,
        listOf(LearningModule.MULTIPLICATION, LearningModule.DIVISION, LearningModule.FRACTION),
    ),

    /** Clock, money, and stories. */
    OLDER_LIFE(
        AgeBand.SIX_TO_EIGHT,
        listOf(LearningModule.CLOCK, LearningModule.MONEY, LearningModule.WORD_PROBLEM),
    ),

    /** Sudoku, shapes, and pairs. */
    OLDER_LOGIC(
        AgeBand.SIX_TO_EIGHT,
        listOf(LearningModule.LOGIC, LearningModule.TANGRAM, LearningModule.MEMORY),
    ),

    /** Reading and spelling. */
    OLDER_WORDS(
        AgeBand.SIX_TO_EIGHT,
        listOf(LearningModule.LETTERS, LearningModule.WORDS, LearningModule.SPELL),
    ),
    ;

    /** Looks categories up. */
    companion object {
        /** The five categories of [age], in the order they are shown. */
        fun forAge(age: AgeBand): List<PlayCategory> = entries.filter { it.age == age }
    }
}
