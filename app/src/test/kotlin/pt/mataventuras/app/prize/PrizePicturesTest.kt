package pt.mataventuras.app.prize

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.ComposeHostActivity
import pt.mataventuras.app.debugInstantWin
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.prize.ColourBoard
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession
import pt.mataventuras.domain.prize.PrizeUiEvent

/**
 * Draws every game to `build/prize-pictures`, so a person can look at it. The test itself
 * only checks that each picture has many colours, which a blank or broken field has not.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class PrizePicturesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeHostActivity>()

    private var session by mutableStateOf(PrizeSession(ComposePrize.BALLOONS, Random(1)))
    private var dark by mutableStateOf(false)

    @Test
    fun youngGamesOnAPhone() = drawAll("phone", ComposePrize.entries.take(4))

    @Test
    fun olderGamesOnAPhone() = drawAll("phone", ComposePrize.entries.drop(4))

    @Test
    @Config(qualifiers = "pt-rPT-w320dp-h568dp-xhdpi")
    fun allGamesOnASmallPhone() = drawAll("small", ComposePrize.entries, themes = listOf(false), cards = false)

    @Test
    @Config(qualifiers = "pt-rPT-w740dp-h360dp-land-xhdpi")
    fun allGamesOnItsSide() = drawAll("side", ComposePrize.entries, themes = listOf(false), cards = false)

    @Test
    @Config(qualifiers = "fr-w320dp-h568dp-xhdpi", fontScale = 1.5f)
    fun allGamesWithBigText() = drawAll("big-text", ComposePrize.entries, themes = listOf(true))

    @Test
    fun theFrameOnAPhone() {
        debugInstantWin = false
        show()
        listOf(false, true).forEach { night ->
            dark = night
            val name = "frame-${if (night) "dark" else "light"}"
            val game = PrizeSession(ComposePrize.FISHING, Random(5))
            session = game
            game.onEvent(PrizeUiEvent.Start)
            PrizeRobot.pass(game, 900)
            save("$name-1-count")
            PrizeRobot.begin(game)
            game.onEvent(PrizeUiEvent.Pause)
            save("$name-2-pause")
            game.onEvent(PrizeUiEvent.Resume)
            finishRound(game)
            save("$name-3-round")
        }
    }

    private fun finishRound(game: PrizeSession) {
        while (game.state.value.phase != PrizePhase.ROUND_CLEAR) {
            PrizeHand.play(game)
            game.onEvent(PrizeUiEvent.Tick(PrizeRobot.STEP_MS))
        }
        PrizeRobot.pass(game, 400)
    }

    private fun drawAll(
        device: String,
        prizes: List<ComposePrize>,
        themes: List<Boolean> = listOf(false, true),
        cards: Boolean = true,
    ) {
        debugInstantWin = false
        show()
        prizes.forEach { prize ->
            themes.forEach { night ->
                dark = night
                val name = "$device-${prize.name.lowercase()}-${if (night) "dark" else "light"}"
                draw(prize, name, cards)
            }
        }
    }

    private fun show() {
        compose.setContent {
            if (dark) {
                MaterialTheme(colorScheme = darkColorScheme()) { PrizeScreen(session, PrizeCallbacks()) }
            } else {
                MatAventurasTheme(ageFor(session.prize)) { PrizeScreen(session, PrizeCallbacks()) }
            }
        }
    }

    private fun draw(
        prize: ComposePrize,
        name: String,
        cards: Boolean,
    ) {
        val game = PrizeSession(prize, Random(5))
        session = game
        PrizeRobot.pass(game, 1_000)
        if (cards) save("$name-1-card")
        PrizeRobot.begin(game)
        PrizeRobot.pass(game, 1_500)
        save("$name-2-play")
        nearEnd(game)
        save("$name-3-later")
        if (!cards) return
        game.onEvent(PrizeUiEvent.Win)
        save("$name-4-won")
    }

    /** Plays some right moves, so the picture shows a later round with an effect. */
    private fun nearEnd(game: PrizeSession) {
        var guard = 0
        while (game.state.value.round < 2 && guard < 4_000) {
            PrizeHand.play(game)
            game.onEvent(PrizeUiEvent.Tick(PrizeRobot.STEP_MS))
            guard += 1
        }
        PrizeRobot.pass(game, 700)
        PrizeHand.play(game)
        val board = game.state.value.board
        if (board is ColourBoard) game.onEvent(PrizeMove.Paint(board.part))
        PrizeRobot.pass(game, 150)
    }

    private fun save(name: String) {
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val folder = File("build/prize-pictures").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val colours = HashSet<Int>()
        for (x in 0 until bitmap.width step 9) for (y in 0 until bitmap.height step 9) colours += bitmap.getPixel(x, y)
        assertTrue("$name has ${colours.size} colours", colours.size > 40)
    }
}
