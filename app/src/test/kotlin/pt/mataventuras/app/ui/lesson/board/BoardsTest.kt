package pt.mataventuras.app.ui.lesson.board

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.GeometricShape
import pt.mataventuras.domain.play.Board
import pt.mataventuras.domain.play.Face
import pt.mataventuras.domain.play.Paint
import pt.mataventuras.domain.play.Play
import pt.mataventuras.domain.play.Scene
import pt.mataventuras.domain.play.TapResult

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class BoardsTest {
    @get:Rule
    val compose = createComposeRule()

    private val taps = mutableListOf<Int>()
    private val traces = mutableListOf<List<Int>>()
    private var board by mutableStateOf(Board())
    private val area = DpSize(360.dp, 480.dp)

    @Before
    fun tags() {
        debugAnswerTags = true
    }

    private fun view(
        play: Play,
        hint: Boolean = false,
    ) = BoardView(
        board,
        play.nextTap(board),
        hint,
        onTap = {
            taps += it
            board = play.tap(board, it).board
        },
        onTrace = { traces += it },
        onFocus = { board = (play as Play.Sudoku).focus(board, it) },
    )

    private fun soup() =
        Play.Soup(
            "SOLXUAXXA".map { Face.Text("$it") },
            columns = 3,
            paths = listOf(listOf(0, 1, 2), listOf(0, 4, 8)),
        )

    @Test
    fun aFingerDrawsALineOverAWord() {
        val play = soup()
        compose.setContent { MatAventurasTheme(AgeBand.SIX_TO_EIGHT) { SoupBoard(play, view(play), area) } }
        val first = compose.onNodeWithTag("correct-answer").getUnclippedBoundsInRoot()
        val side = first.right - first.left
        compose.onNodeWithTag("correct-answer").performTouchInput {
            down(center)
            repeat(4) { moveBy(Offset(side.toPx() / 2, 0f)) }
            up()
        }
        assertEquals(listOf(listOf(0, 1, 2)), traces)
    }

    @Test
    fun aCrookedLineKeepsTheLastStraightOne() {
        val play = soup()
        compose.setContent { MatAventurasTheme(AgeBand.SIX_TO_EIGHT) { SoupBoard(play, view(play), area) } }
        val first = compose.onNodeWithTag("correct-answer").getUnclippedBoundsInRoot()
        val side = first.right - first.left
        compose.onNodeWithTag("correct-answer").performTouchInput {
            down(center)
            moveBy(Offset(side.toPx(), 0f))
            moveBy(Offset(side.toPx(), 0f))
            moveBy(Offset(0f, side.toPx()))
            up()
        }
        assertEquals(listOf(listOf(0, 1, 2)), traces)
    }

    @Test
    fun aLineThatIsTakenAwayScoresNothing() {
        val play = soup()
        compose.setContent { MatAventurasTheme(AgeBand.SIX_TO_EIGHT) { SoupBoard(play, view(play), area) } }
        compose.onNodeWithTag("correct-answer").performTouchInput {
            down(center)
            moveBy(Offset(200f, 0f))
            cancel()
        }
        assertEquals(emptyList<List<Int>>(), traces)
    }

    @Test
    fun twoTapsDrawTheSameLineAndTheSameLetterTwiceForgetsIt() {
        val play = soup()
        compose.setContent {
            MatAventurasTheme(
                AgeBand.SIX_TO_EIGHT,
            ) { SoupBoard(play, view(play, hint = true), area) }
        }
        compose.onNodeWithTag("correct-answer").performClick()
        compose.onNodeWithTag("correct-answer").performClick()
        compose.onNodeWithTag("soup-end").performClick()
        assertEquals("a line starts at the last letter", emptyList<List<Int>>(), traces)
        compose.onNodeWithTag("correct-answer").performClick()
        assertEquals(listOf(listOf(2, 1, 0)), traces)
    }

    @Test
    fun aThingCanBeDraggedToItsBasketAndAMissedDropGoesBack() {
        val play =
            Play.Sort(
                baskets = listOf(Face.Swatch(Paint.RED), Face.Swatch(Paint.BLUE)),
                items = listOf(Face.Picture("🍎"), Face.Picture("🐳")),
                home = listOf(0, 1),
            )
        compose.setContent {
            MatAventurasTheme(AgeBand.SIX_TO_EIGHT) {
                Box(Modifier.size(area.width, area.height)) { SortBoard(play, view(play), area) }
            }
        }
        val item = compose.onNodeWithTag("sort-item")
        item.performTouchInput {
            down(center)
            repeat(3) { moveBy(Offset(0f, 12f)) }
            up()
        }
        assertEquals(emptyList<Int>(), taps)
        val from = item.getUnclippedBoundsInRoot()
        val to = compose.onNodeWithTag("correct-answer").getUnclippedBoundsInRoot()
        item.performTouchInput {
            down(center)
            cancel()
            down(center)
            repeat(10) {
                moveBy(
                    Offset(
                        middle(to.left, to.right, from.left, from.right).toPx() / 10,
                        (to.top - from.top).toPx() / 10,
                    ),
                )
            }
            up()
        }
        assertEquals(listOf(0), taps)
        compose.onNodeWithTag("correct-answer").performClick()
        assertEquals(listOf(0, 1), taps)
    }

    private fun middle(
        left: Dp,
        right: Dp,
        from: Dp,
        to: Dp,
    ): Dp = (left + right) / 2 - (from + to) / 2

    @Test
    fun aSudokuCellIsChosenByTouchAndNamedByItsPlace() {
        val play =
            Play.Sudoku(
                List(4) {
                    Face.Number(it + 1)
                },
                listOf(0, 1, 2, 3, 2, 3, 0, 1, 1, 0, 3, 2, 3, 2, 1, 0),
                setOf(0, 5),
            )
        board = play.start()
        compose.setContent { MatAventurasTheme(AgeBand.SIX_TO_EIGHT) { SudokuBoard(play, view(play), area) } }
        val cells = compose.onAllNodesWithTag("sudoku-cell").assertCountEquals(16)
        cells[0].assertIsSelected()
        cells[5].performClick()
        cells[5].assertIsSelected()
        compose.onNodeWithTag("correct-answer").performClick()
        assertEquals(setOf(5), board.done)
    }

    @Test
    fun aWrongCardIsClosedAndTheHintPointsAtTheRightOne() {
        val play = Play.Choice(List(4) { Face.Number(it) }, answer = 2)
        compose.setContent {
            MatAventurasTheme(
                AgeBand.SIX_TO_EIGHT,
            ) { ChoiceBoard(play, view(play, hint = true), area) }
        }
        compose.onAllNodesWithTag("distractor").onFirst().performClick()
        compose.onAllNodesWithTag("distractor").onFirst().assertIsNotEnabled()
        assertEquals(CardLook.HINT, view(play, hint = true).lookOf(2))
        assertEquals(CardLook.PLAIN, view(play, hint = true).lookOf(1))
        assertEquals(CardLook.PLAIN, view(play).lookOf(2))
    }

    @Test
    fun aReleaseBuildDoesNotTagTheRightAnswer() {
        assertEquals("option", answerTag(right = true, debug = false))
        assertEquals("option", answerTag(right = false, debug = false))
        assertEquals("correct-answer", answerTag(right = true, debug = true))
        assertEquals("distractor", answerTag(right = false, debug = true))
    }

    @Test
    fun fourCardsMakeASquareAndEveryPlanFits() {
        assertEquals(2, planCells(4, area).columns)
        (1..36).forEach { count ->
            listOf(1f, 2.4f).forEach { ratio ->
                val plan = planCells(count, area, ratio)
                assertTrue(plan.rows * plan.columns >= count)
                assertTrue("$count", plan.cell.width * plan.columns <= area.width)
            }
        }
    }

    @Test
    fun aFingerOutsideTheBoardIsOnTheNearestCell() {
        assertEquals(0, cellAt(Offset(-5f, -5f), 10f, 3))
        assertEquals(4, cellAt(Offset(15f, 15f), 10f, 3))
        assertEquals(8, cellAt(Offset(99f, 99f), 10f, 3))
    }

    @Test
    fun boxesOfASudokuAlternate() {
        assertEquals(listOf(0, 1, 1, 2), listOf(0, 2, 8, 10).map { boxOf(it, 4) })
        assertEquals(listOf(0, 1, 1, 2), listOf(0, 3, 12, 15).map { boxOf(it, 6) })
    }

    @Test
    fun everyFaceHasANameAndAClockDoesNotTellTheTime() {
        val resources = RuntimeEnvironment.getApplication().resources
        val faces =
            listOf(
                Face.Number(7),
                Face.Text("casa"),
                Face.Picture("🐶"),
                Face.Picture("🐶", 0.5f),
                Face.Dots(3),
                Face.Swatch(Paint.RED),
                Face.Shape(GeometricShape.CIRCLE, Paint.RED),
                Face.Shape(GeometricShape.CIRCLE, Paint.RED, shadow = true),
                Face.Clock(195),
                Face.Pie(4, 1),
            )
        val names = faces.map { resources.faceName(it) }
        assertEquals(names.size, names.toSet().size)
        assertTrue(names.none { it.isBlank() || "3:15" in it })
        assertEquals("12", shortHand(0))
        assertEquals("12–1", shortHand(30))
        assertEquals("3–4", shortHand(195))
        assertEquals(listOf(12, 3, 6), listOf(0, 15, 30).map(::longHand))
    }

    @Test
    fun aGroupIsNamedOneByOne() {
        val resources = RuntimeEnvironment.getApplication().resources
        assertEquals("🍎 🍎 ✗", resources.groupName(Scene.Group(Face.Picture("🍎"), 3, crossed = 1)))
        assertEquals("● ●", resources.groupName(Scene.Group(Face.Dots(1), 2)))
        assertEquals("1 ponto", resources.faceName(Face.Dots(1)))
        assertEquals("3 pontos", resources.faceName(Face.Dots(3)))
    }

    @Test
    fun aFoundPairStaysOnTheTable() {
        val play = Play.Pairs(List(4) { Face.Number(it / 2) }, listOf(0, 0, 1, 1))
        compose.setContent { MatAventurasTheme(AgeBand.SIX_TO_EIGHT) { PairsBoard(play, view(play), area) } }
        repeat(4) { compose.onAllNodesWithTag("correct-answer").onFirst().performClick() }
        assertEquals(setOf(0, 1, 2, 3), board.done)
        assertEquals(TapResult.NONE, play.tap(board, 0).result)
    }

    @Test
    fun theFirstLetterTouchedTwiceIsForgotten() {
        val play = soup()
        compose.setContent { MatAventurasTheme(AgeBand.SIX_TO_EIGHT) { SoupBoard(play, view(play), area) } }
        repeat(2) { compose.onNodeWithTag("correct-answer").performClick() }
        compose.onNodeWithTag("soup-end").performClick()
        compose.onNodeWithTag("soup-end").performClick()
        assertEquals(emptyList<List<Int>>(), traces)
        debugAnswerTags = false
        board = play.trace(board, listOf(0, 1, 2)).board
        compose.waitForIdle()
        compose.onAllNodesWithTag("soup-end").assertCountEquals(0)
    }
}
