package pt.mataventuras.app.prize

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.rememberTextMeasurer
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.ComposeHostActivity
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.prize.BalloonBoard
import pt.mataventuras.domain.prize.BalloonFace
import pt.mataventuras.domain.prize.BreakoutBoard
import pt.mataventuras.domain.prize.ColourBoard
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PaintColour
import pt.mataventuras.domain.prize.PaintPicture
import pt.mataventuras.domain.prize.PrizeCue
import pt.mataventuras.domain.prize.PrizeOutcome
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeSum
import pt.mataventuras.domain.prize.PrizeUiState
import pt.mataventuras.domain.prize.SumSign
import pt.mataventuras.domain.prize.TowerBoard

/** Draws the boards that a play seldom shows and looks at the pixels. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "pt-rPT-w411dp-h560dp-xhdpi")
class PrizeDrawTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeHostActivity>()

    private var state by mutableStateOf(start(ComposePrize.COLOURING))

    private fun start(prize: ComposePrize): PrizeUiState =
        PrizeSession(prize, Random(5)).state.value.copy(phase = PrizePhase.PLAYING)

    private fun show() {
        compose.setContent {
            val brush = PrizeBrush(LightPrizePalette, rememberTextMeasurer())
            MatAventurasTheme(ageFor(ComposePrize.COLOURING)) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { PrizeStage(state, StageLook(brush, YOUNG_TARGET)) {} }
                    PrizeControls(state, StageLook(brush, YOUNG_TARGET)) {}
                }
            }
        }
    }

    private fun picture(
        next: PrizeUiState,
        name: String,
    ): Bitmap {
        state = next
        compose.waitForIdle()
        val folder = File("build/prize-pictures").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(folder, "draw-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    private fun cue(
        outcome: PrizeOutcome,
        item: Int,
    ): PrizeCue = PrizeCue(outcome, item, serial = 1, atMs = 0L)

    @Test
    fun everyPictureShowsThePaintOfEachPart() {
        show()
        PaintPicture.entries.forEach { sheet ->
            val order = sheet.parts.indices.toList()
            val board = ColourBoard(sheet, order, PaintColour.RED, PaintColour.entries.take(3), PaintColour.RED)
            val miss = state.copy(board = board, cue = cue(PrizeOutcome.MISS, 1), clockMs = 100L)
            val empty = picture(miss, "${sheet.name.lowercase()}-empty")
            val paints = order.associateWith { PaintColour.entries[it] }
            val done = picture(state.copy(board = board.copy(painted = paints)), "${sheet.name.lowercase()}-done")
            order.forEach { index ->
                val paint = LightPrizePalette.paints.getValue(PaintColour.entries[index]).toArgb()
                val area = compose.onNodeWithTag("prize-part-$index").fetchSemanticsNode().boundsInRoot
                val seen = { on: Bitmap ->
                    (0..400).count { at ->
                        val x = area.left + area.width * (at % 20 + 0.5f) / 21
                        val y = area.top + area.height * (at / 20 + 0.5f) / 21
                        on.getPixel(x.toInt(), y.toInt()) == paint
                    }
                }
                assertTrue("$sheet $index before", seen(empty) < 40)
                assertTrue("$sheet $index after ${seen(done)}", seen(done) > 60)
            }
        }
    }

    @Test
    fun balloonsShowNumbersDotsOrBoth() {
        show()
        val board = start(ComposePrize.BALLOONS).board as BalloonBoard
        val looks =
            BalloonFace.entries.map { face ->
                pixels(picture(state.copy(board = board.copy(face = face)), "balloons-${face.name.lowercase()}"))
            }
        assertEquals(looks.size, looks.map { it.contentHashCode() }.toSet().size)
        (1..6).forEach { assertEquals(it, diePlaces(it).distinct().size) }
    }

    @Test
    fun theWallShowsABrokenBlockABumpAndAHelpedBall() {
        show()
        val board = start(ComposePrize.BREAKOUT).board as BreakoutBoard
        val plain = pixels(picture(state.copy(board = board), "wall-plain"))
        val blocks = board.blocks.mapIndexed { index, one -> one.copy(broken = index == 0) }
        val hit = state.copy(cue = cue(PrizeOutcome.HIT, 0), clockMs = 200L)
        val broken = pixels(picture(hit.copy(board = board.copy(blocks = blocks)), "wall-broken"))
        val bumped = pixels(picture(state.copy(board = board.copy(bumped = 1)), "wall-bumped"))
        val ball = board.ball.copy(aimed = true)
        val helped = pixels(picture(state.copy(board = board.copy(ball = ball)), "wall-helped"))
        listOf(broken, bumped, helped).forEach { assertFalse(plain.contentEquals(it)) }
    }

    @Test
    fun theTowerThinksAfterAMissAndShowsLongSums() {
        show()
        val board = start(ComposePrize.TOWER).board as TowerBoard
        val sums = listOf(PrizeSum(12, SumSign.PLUS, 15), PrizeSum(12, SumSign.PLUS, 3))
        val visitors = board.visitors.mapIndexed { index, one -> one.copy(sum = sums[index % 2], y = 0.3f) }
        val long = state.copy(board = board.copy(visitors = visitors))
        val calm = pixels(picture(long, "tower-long"))
        val miss = long.copy(cue = cue(PrizeOutcome.MISS, 1), clockMs = 100L)
        assertFalse(calm.contentEquals(pixels(picture(miss, "tower-miss"))))
    }

    private fun pixels(bitmap: Bitmap): IntArray {
        val all = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(all, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return all
    }
}
