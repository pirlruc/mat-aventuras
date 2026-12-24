package pt.mataventuras.domain.play

import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.LearningModule

/** A way to play. Two questions with the same type look alike, so types alternate. */
enum class GameType {
    COUNT_PICTURES,
    COUNT_MATCH,
    COUNT_COMPARE,
    FIND_NUMBER,
    NEIGHBOUR,
    COMPARE_NUMBERS,
    ORDER_NUMBERS,
    NUMBER_LINE,
    NUMBER_GAP,
    HUNT,
    SORT_EVEN,
    SUM,
    SUM_PICTURE,
    MISSING_PART,
    CHECK_SUM,
    DIFFERENCE,
    TAKE_AWAY,
    STORY,
    PRODUCT,
    MISSING_FACTOR,
    ARRAY,
    QUOTIENT,
    SHARE,
    FIND_PART,
    PART_OF,
    COMPARE_PARTS,
    SUDOKU,
    PUZZLE,
    CIPHER,
    WORD_CIPHER,
    WORD_SOUP,
    PAIRS_SAME,
    PAIRS_QUANTITY,
    PAIRS_SHADOW,
    PAIRS_BELONG,
    PAIRS_LETTER,
    PAIRS_SUM,
    PAIRS_WORD,
    BELONG,
    FIND_SHAPE,
    COUNT_SIDES,
    COUNT_SHAPES,
    SHADOW,
    PIECE,
    FIND_COLOUR,
    SORT_COLOURS,
    SORT_SHAPES,
    PICK_SIZE,
    ORDER_SIZES,
    PATTERN,
    PATTERN_GAP,
    ODD_LOOK,
    ODD_KIND,
    READ_CLOCK,
    FIND_CLOCK,
    LATER,
    COUNT_MONEY,
    ENOUGH_MONEY,
    CHANGE,
    FIND_LETTER,
    SMALL_LETTER,
    FIRST_LETTER,
    NEXT_LETTER,
    LETTER_GAP,
    NAME_PICTURE,
    FIND_PICTURE,
    BUILD_WORD,
    FIRST_SYLLABLE,
    BUILD_SYLLABLES,
    CLAPS,
    COMPARE_CLAPS,
}

/** Which game types teach each skill. */
object GameCatalog {
    /** Game types for [skill] at [age]. Empty when the band does not teach the skill. */
    fun gamesFor(
        skill: LearningModule,
        age: AgeBand,
    ): List<GameType> = (if (age == AgeBand.THREE_TO_FIVE) young else older)[skill].orEmpty()

    /** Each game type of [category] with the skills that can use it. */
    fun gamesFor(category: PlayCategory): Map<GameType, List<LearningModule>> =
        category.skills
            .flatMap { skill -> gamesFor(skill, category.age).map { it to skill } }
            .groupBy({ it.first }, { it.second })

    private val young: Map<LearningModule, List<GameType>> =
        mapOf(
            LearningModule.COUNTING to
                listOf(
                    GameType.COUNT_PICTURES,
                    GameType.COUNT_MATCH,
                    GameType.COUNT_COMPARE,
                    GameType.HUNT,
                    GameType.CIPHER,
                    GameType.SUDOKU,
                ),
            LearningModule.NUMBERS to
                listOf(GameType.FIND_NUMBER, GameType.NEIGHBOUR, GameType.HUNT, GameType.SUDOKU),
            LearningModule.ADDITION to listOf(GameType.SUM_PICTURE, GameType.SUM),
            LearningModule.DOTS to listOf(GameType.ORDER_NUMBERS, GameType.NUMBER_GAP),
            LearningModule.SHAPES to
                listOf(
                    GameType.FIND_SHAPE,
                    GameType.HUNT,
                    GameType.COUNT_SIDES,
                    GameType.COUNT_SHAPES,
                    GameType.SUDOKU,
                ),
            LearningModule.SORT to listOf(GameType.FIND_COLOUR, GameType.SORT_COLOURS, GameType.SORT_SHAPES),
            LearningModule.SHADOW to listOf(GameType.SHADOW),
            LearningModule.SIZE to listOf(GameType.PICK_SIZE, GameType.ORDER_SIZES),
            LearningModule.LOGIC to
                listOf(GameType.NUMBER_LINE, GameType.COMPARE_NUMBERS, GameType.PUZZLE, GameType.SUDOKU),
            LearningModule.PATTERNS to listOf(GameType.PATTERN, GameType.PATTERN_GAP, GameType.PUZZLE),
            LearningModule.ODD_ONE to listOf(GameType.ODD_LOOK, GameType.ODD_KIND, GameType.BELONG),
            LearningModule.MEMORY to
                listOf(
                    GameType.PAIRS_SAME,
                    GameType.PAIRS_QUANTITY,
                    GameType.PAIRS_SHADOW,
                    GameType.PAIRS_BELONG,
                    GameType.BELONG,
                ),
            LearningModule.LETTERS to
                listOf(
                    GameType.FIND_LETTER,
                    GameType.SMALL_LETTER,
                    GameType.FIRST_LETTER,
                    GameType.PAIRS_LETTER,
                ),
            LearningModule.CLAPS to listOf(GameType.CLAPS, GameType.COMPARE_CLAPS),
        )

    private val older: Map<LearningModule, List<GameType>> =
        mapOf(
            LearningModule.NUMBERS to
                listOf(GameType.NEIGHBOUR, GameType.COMPARE_NUMBERS, GameType.SORT_EVEN, GameType.HUNT),
            LearningModule.ORDER to listOf(GameType.ORDER_NUMBERS, GameType.NUMBER_GAP, GameType.NUMBER_LINE),
            LearningModule.ADDITION to
                listOf(
                    GameType.SUM,
                    GameType.MISSING_PART,
                    GameType.CHECK_SUM,
                    GameType.CIPHER,
                    GameType.STORY,
                    GameType.SUDOKU,
                ),
            LearningModule.SUBTRACTION to
                listOf(GameType.DIFFERENCE, GameType.TAKE_AWAY, GameType.STORY, GameType.CHECK_SUM),
            LearningModule.MULTIPLICATION to
                listOf(
                    GameType.PRODUCT,
                    GameType.MISSING_FACTOR,
                    GameType.ARRAY,
                    GameType.STORY,
                    GameType.CIPHER,
                    GameType.PUZZLE,
                ),
            LearningModule.DIVISION to listOf(GameType.QUOTIENT, GameType.SHARE, GameType.STORY),
            LearningModule.FRACTION to listOf(GameType.FIND_PART, GameType.PART_OF, GameType.COMPARE_PARTS),
            LearningModule.CLOCK to listOf(GameType.READ_CLOCK, GameType.FIND_CLOCK, GameType.LATER),
            LearningModule.MONEY to listOf(GameType.COUNT_MONEY, GameType.ENOUGH_MONEY, GameType.CHANGE),
            LearningModule.WORD_PROBLEM to listOf(GameType.STORY),
            LearningModule.LOGIC to
                listOf(GameType.SUDOKU, GameType.PUZZLE, GameType.NUMBER_LINE, GameType.CIPHER),
            LearningModule.TANGRAM to
                listOf(GameType.PIECE, GameType.COUNT_SHAPES, GameType.COUNT_SIDES, GameType.SHADOW),
            LearningModule.MEMORY to
                listOf(GameType.PAIRS_SUM, GameType.PAIRS_SHADOW, GameType.PAIRS_QUANTITY),
            LearningModule.LETTERS to listOf(GameType.FIRST_LETTER, GameType.NEXT_LETTER, GameType.PAIRS_LETTER),
            LearningModule.WORDS to
                listOf(
                    GameType.NAME_PICTURE,
                    GameType.FIND_PICTURE,
                    GameType.LETTER_GAP,
                    GameType.WORD_SOUP,
                    GameType.WORD_CIPHER,
                    GameType.PAIRS_WORD,
                ),
            LearningModule.SPELL to
                listOf(GameType.FIRST_SYLLABLE, GameType.BUILD_SYLLABLES, GameType.BUILD_WORD),
        )
}
