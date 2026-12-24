package pt.mataventuras.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.home.HomeActions
import pt.mataventuras.app.ui.home.HomeScreen
import pt.mataventuras.app.ui.lesson.LessonActions
import pt.mataventuras.app.ui.lesson.LessonScreen
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.play.GameType

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun clear() = container().database.clearAllTables()

    private fun shot(
        name: String,
        age: AgeBand = AgeBand.THREE_TO_FIVE,
        content: @Composable () -> Unit,
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MatAventurasTheme(age) { Surface(color = MaterialTheme.colorScheme.background, content = content) }
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun game(
        game: GameType,
        age: AgeBand,
    ) {
        val child = child(age = age)
        shot("game-${game.name.lowercase()}-${age.ordinal}", age) {
            LessonScreen(lessonWith(child, game), child, SpokenLines(), LessonActions({}, {}))
        }
    }

    @Test
    fun home() = shot("home") { HomeScreen(child(), SpokenLines(), HomeActions({}, {}, {}, {})) }

    @Test
    @Config(qualifiers = "+night")
    fun homeOlderAtNight() =
        shot("home-older-night", AgeBand.SIX_TO_EIGHT) {
            HomeScreen(child(age = AgeBand.SIX_TO_EIGHT), SpokenLines(), HomeActions({}, {}, {}, {}))
        }

    @Test fun g1() = game(GameType.COUNT_PICTURES, AgeBand.THREE_TO_FIVE)

    @Test fun g2() = game(GameType.COUNT_MATCH, AgeBand.THREE_TO_FIVE)

    @Test fun g3() = game(GameType.HUNT, AgeBand.THREE_TO_FIVE)

    @Test fun g4() = game(GameType.SUDOKU, AgeBand.THREE_TO_FIVE)

    @Test fun g5() = game(GameType.SUDOKU, AgeBand.SIX_TO_EIGHT)

    @Test fun g6() = game(GameType.WORD_SOUP, AgeBand.SIX_TO_EIGHT)

    @Test fun g7() = game(GameType.PAIRS_SAME, AgeBand.THREE_TO_FIVE)

    @Test fun g8() = game(GameType.SORT_COLOURS, AgeBand.THREE_TO_FIVE)

    @Test fun g9() = game(GameType.ORDER_NUMBERS, AgeBand.SIX_TO_EIGHT)

    @Test fun g10() = game(GameType.STORY, AgeBand.SIX_TO_EIGHT)

    @Test fun g11() = game(GameType.READ_CLOCK, AgeBand.SIX_TO_EIGHT)

    @Test fun g12() = game(GameType.COUNT_MONEY, AgeBand.SIX_TO_EIGHT)

    @Test fun g13() = game(GameType.CIPHER, AgeBand.SIX_TO_EIGHT)

    @Test fun g14() = game(GameType.BUILD_WORD, AgeBand.SIX_TO_EIGHT)

    @Test fun g15() = game(GameType.FIND_PART, AgeBand.SIX_TO_EIGHT)

    @Test fun g16() = game(GameType.PATTERN, AgeBand.THREE_TO_FIVE)

    @Test fun g17() = game(GameType.COUNT_SHAPES, AgeBand.SIX_TO_EIGHT)

    @Test fun g18() = game(GameType.LETTER_GAP, AgeBand.SIX_TO_EIGHT)

    @Test fun g19() = game(GameType.SUM_PICTURE, AgeBand.THREE_TO_FIVE)

    @Test fun g20() = game(GameType.PICK_SIZE, AgeBand.THREE_TO_FIVE)

    @Test fun g21() = game(GameType.PUZZLE, AgeBand.SIX_TO_EIGHT)

    @Test fun g22() = game(GameType.PIECE, AgeBand.SIX_TO_EIGHT)

    @Suppress("unused")
    private val environment = RuntimeEnvironment.getApplication()
}
