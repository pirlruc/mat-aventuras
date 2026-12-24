package pt.mataventuras.domain.play

import io.kotest.property.Arb
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.LearningModule
import pt.mataventuras.domain.model.modulesFor

class GameMakerTest {
    private val deals: List<Triple<AgeBand, LearningModule, GameType>> =
        AgeBand.entries.flatMap { age ->
            modulesFor(age).flatMap { skill -> GameCatalog.gamesFor(skill, age).map { Triple(age, skill, it) } }
        }

    private fun all(check: (Exercise) -> Unit) =
        runBlocking<Unit> {
            checkAll(150, Arb.enum<PlayLanguage>(), Arb.int(0..3), Arb.long()) { language, level, seed ->
                val random = Random(seed)
                deals.forEach { (age, skill, game) ->
                    val exercise = GameMaker.make(game, skill, Deal(random, age, level, language))
                    assertEquals(game, exercise.game)
                    assertEquals(skill, exercise.skill)
                    check(exercise)
                }
            }
        }

    @Test
    fun `every skill of an age has a game and a category`() {
        AgeBand.entries.forEach { age ->
            assertEquals(modulesFor(age).toSet(), PlayCategory.forAge(age).flatMap { it.skills }.toSet())
            modulesFor(age).forEach { assertTrue("$it", GameCatalog.gamesFor(it, age).isNotEmpty()) }
            assertEquals(5, PlayCategory.forAge(age).size)
        }
        assertTrue(GameCatalog.gamesFor(LearningModule.COUNTING, AgeBand.SIX_TO_EIGHT).isEmpty())
        assertEquals(GameType.entries.toSet(), deals.map { it.third }.toSet())
    }

    @Test
    fun `every question can be solved without a mistake`() =
        all { exercise ->
            assertTrue("$exercise", solve(exercise.play))
        }

    @Test
    fun `answers are different and never negative`() =
        all { exercise ->
            val options = (exercise.play as? Play.Choice)?.options.orEmpty()
            if (exercise.game != GameType.ODD_LOOK) assertEquals("$exercise", options.size, options.toSet().size)
            assertTrue("$exercise", options.isEmpty() || options.size >= 2)
            assertTrue("$exercise", options.filterIsInstance<Face.Number>().all { it.value >= 0 })
        }

    @Test
    fun `sums shown to the child are right`() =
        all { exercise ->
            val shown =
                exercise.prompt.args
                    .firstOrNull()
                    .orEmpty()
            val parts = Regex("(\\d+) ([+−×÷]) (\\d+) = \\?").matchEntire(shown)?.destructured
            if (parts != null) {
                val (a, sign, b) = parts
                assertEquals(shown, calculate(a.toInt(), sign, b.toInt()), answer(exercise))
            }
        }

    @Test
    fun `stories and shares have one right answer`() =
        all { exercise ->
            val numbers = exercise.prompt.args.mapNotNull { it.toIntOrNull() }
            if (exercise.game == GameType.STORY) {
                val (first, second) = numbers
                val kind =
                    exercise.prompt.id.name
                        .split('_')[1]
                val sign = mapOf("ADD" to "+", "SUB" to "−", "MUL" to "×", "DIV" to "÷").getValue(kind)
                assertEquals(calculate(first, sign, second), answer(exercise))
                assertTrue("$exercise", numbers.all { it >= 2 })
            }
        }

    @Test
    fun `money and clocks agree with the scene`() =
        all { exercise ->
            val coins = (exercise.scene as? Scene.Coins)?.cents
            if (exercise.game == GameType.COUNT_MONEY) {
                val prices = PlayLanguage.entries.map { Face.Text(it.price(requireNotNull(coins).sum())) }
                assertTrue("$exercise", chosen(exercise) in prices)
            }
            if (exercise.game == GameType.READ_CLOCK) {
                val clock = (exercise.scene as Scene.Big).face as Face.Clock
                assertTrue(
                    "$exercise",
                    chosen(exercise) in PlayLanguage.entries.map { Face.Text(it.time(clock.minutes)) },
                )
            }
        }

    @Test
    fun `a sudoku has one solution`() =
        all { exercise ->
            val sudoku = exercise.play as? Play.Sudoku
            if (sudoku != null) {
                val shown = sudoku.solution.mapIndexed { i, s -> if (i in sudoku.blanks) Sudokus.EMPTY else s }
                assertEquals(1, Sudokus.solutions(shown, sudoku.size))
                val cells = sudoku.solution.indices
                val clash =
                    cells.any { a ->
                        cells.any { b ->
                            a < b && sudoku.solution[a] == sudoku.solution[b] && Sudokus.sees(a, b, sudoku.size)
                        }
                    }
                assertTrue("$exercise", !clash)
            }
        }

    @Test
    fun `a soup hides each target once`() =
        all { exercise ->
            val soup = exercise.play as? Play.Soup
            if (soup != null) {
                assertTrue("$exercise", soup.paths.size >= 2)
                assertEquals(soup.columns * soup.columns, soup.cells.size)
            }
            if (exercise.game == GameType.WORD_SOUP) {
                val words = (exercise.scene as Scene.Grid).cells.map { (it as Face.Text).value }
                val read =
                    requireNotNull(soup).paths.map { p ->
                        p.joinToString("") { (soup.cells[it] as Face.Text).value }
                    }
                assertEquals(words, read)
            }
        }

    private fun calculate(
        a: Int,
        sign: String,
        b: Int,
    ): Int =
        when (sign) {
            "+" -> a + b
            "−" -> a - b
            "×" -> a * b
            else -> a / b
        }

    private fun chosen(exercise: Exercise): Face = (exercise.play as Play.Choice).let { it.options[it.answer] }

    private fun answer(exercise: Exercise): Int = (chosen(exercise) as Face.Number).value

    /** Plays the right taps and reports whether they finish the board. */
    private fun solve(play: Play): Boolean {
        var board = play.start()
        repeat(200) {
            val soup = play as? Play.Soup
            val tapped = soup?.trace(board, soup.nextPath(board)) ?: play.tap(board, play.nextTap(board))
            assertTrue("$play $board", tapped.result != TapResult.MISS)
            if (tapped.result == TapResult.SOLVED) return true
            board = tapped.board
        }
        return false
    }
}
