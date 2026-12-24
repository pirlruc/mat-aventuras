package pt.mataventuras.app.prize

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.BlockRule
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.FishBoard
import pt.mataventuras.domain.prize.FishMark
import pt.mataventuras.domain.prize.PaintColour
import pt.mataventuras.domain.prize.PaintPartName
import pt.mataventuras.domain.prize.PrizeAsk
import pt.mataventuras.domain.prize.PrizeDirection
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeSum
import pt.mataventuras.domain.prize.PrizeUiEvent
import pt.mataventuras.domain.prize.SumSign

/** The texts in each language and the small decisions of the drawings. */
@RunWith(RobolectricTestRunner::class)
class PrizeTextTest {
    private val base = ApplicationProvider.getApplicationContext<Context>()

    private fun speaking(tag: String): Context {
        val settings = Configuration(base.resources.configuration)
        settings.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(settings)
    }

    private fun asks(): List<PrizeAsk> {
        val rules =
            listOf(BlockRule.Even, BlockRule.Odd, BlockRule.MoreThan(7), BlockRule.LessThan(8), BlockRule.Makes(9))
        val paints = PaintPartName.entries.map { PrizeAsk.Paint(it, PaintColour.RED) }
        val colours = PaintColour.entries.map { PrizeAsk.Paint(PaintPartName.SAIL, it) }
        return FishMark.entries.map { PrizeAsk.Fish(it) } + (paints + colours).distinct() +
            SumSign.entries.map { PrizeAsk.Answer(PrizeSum(6, it, 2)) } + rules.map { PrizeAsk.Blocks(it) } +
            PrizeAsk.Balloon(5) + PrizeAsk.Count(listOf(3, 4), 1)
    }

    @Test
    fun everyLanguageAsksEveryQuestionInItsOwnWords() {
        val spoken = LANGUAGES.associateWith { tag -> asks().map { speaking(tag).prizeAsk(it) } }
        val cards = LANGUAGES.associateWith { tag -> ComposePrize.entries.map { speaking(tag).prizeCard(it) } }
        (spoken + cards.mapKeys { it.key + " cards" }).forEach { (tag, lines) ->
            assertEquals(tag, lines.size, lines.toSet().size)
            assertTrue(tag, lines.none { it.isBlank() || '%' in it })
        }
        listOf("en", "es", "fr").forEach { tag ->
            asks().indices.forEach { assertFalse(tag, spoken.getValue(tag)[it] == spoken.getValue("pt-PT")[it]) }
            ComposePrize.entries.indices.forEach {
                assertFalse(tag, cards.getValue(tag)[it] == cards.getValue("pt-PT")[it])
            }
        }
    }

    @Test
    fun everyLanguageHasEveryPrizeText() {
        val ids = R.string::class.java.fields.filter { it.name.startsWith("prize_") }
        assertTrue(ids.size > 60)
        LANGUAGES.forEach { tag ->
            val context = speaking(tag)
            ids.forEach { assertTrue("$tag ${it.name}", context.getText(it.getInt(null)).isNotBlank()) }
        }
    }

    @Test
    fun theCountStaysAtItsLastNumber() {
        assertEquals(0, nextStep(PrizeAsk.Count(listOf(1, 2, 3), 0)))
        assertEquals(2, nextStep(PrizeAsk.Count(listOf(1, 2, 3), 3)))
    }

    @Test
    fun aSwipeHasOneWayAndAShortOneHasNone() {
        assertNull(swipeDirection(Offset(3f, -4f), 10f))
        assertEquals(PrizeDirection.RIGHT, swipeDirection(Offset(20f, 5f), 10f))
        assertEquals(PrizeDirection.LEFT, swipeDirection(Offset(-20f, 5f), 10f))
        assertEquals(PrizeDirection.DOWN, swipeDirection(Offset(3f, 20f), 10f))
        assertEquals(PrizeDirection.UP, swipeDirection(Offset(3f, -20f), 10f))
        assertEquals(listOf(0f, 90f, 180f, 270f), PrizeDirection.entries.map { arrowTurn(it) }.sorted())
    }

    @Test
    fun theLayoutAndThePaletteFollowTheScreen() {
        assertTrue(sideBySide(700.dp, 300.dp))
        assertFalse(sideBySide(300.dp, 700.dp))
        assertSame(DarkPrizePalette, prizePaletteFor(Color.Black))
        assertSame(LightPrizePalette, prizePaletteFor(Color.White))
        assertEquals(DarkPrizePalette.bright(1), DarkPrizePalette.bright(7))
        assertEquals(YOUNG_TARGET, thingSize(200.dp))
        assertEquals(150.dp, thingSize(900.dp))
    }

    @Test
    fun theHookGoesDownToTheFishAndBringsTheRightOneUp() {
        val session = PrizeSession(ComposePrize.FISHING, Random(5))
        PrizeRobot.begin(session)
        val still = session.state.value.board as FishBoard
        assertEquals(0.5f, boatPlace(still), 0.001f)
        assertEquals(0f, hookDepth(still), 0.001f)
        assertEquals(still.spot(still.target), fishPlace(still, still.target))
        session.onEvent(PrizeMove.Choose(still.target))
        var deepest = 0f
        var highest = 1f
        while ((session.state.value.board as FishBoard).caught.isEmpty()) {
            val board = session.state.value.board as FishBoard
            deepest = maxOf(deepest, hookDepth(board))
            if (board.cast?.holds == true) highest = minOf(highest, fishPlace(board, still.target).y)
            session.onEvent(PrizeUiEvent.Tick(PrizeRobot.STEP_MS))
        }
        assertTrue("$deepest", deepest > 0.8f)
        assertTrue("$highest", highest < 0.1f)
    }

    private companion object {
        val LANGUAGES = listOf("pt-PT", "pt-BR", "en", "es", "fr")
    }
}
