package pt.mataventuras.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.mataventuras.domain.model.AgeBand

class ThemeTest {
    private fun contrast(
        ink: Color,
        paper: Color,
    ): Float {
        val (dark, light) = listOf(ink.luminance(), paper.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun pairs(colours: ColorScheme): Map<String, Pair<Color, Color>> =
        with(colours) {
            mapOf(
                "primary" to (onPrimary to primary),
                "secondary" to (onSecondary to secondary),
                "tertiary" to (onTertiary to tertiary),
                "error" to (onError to error),
                "primary card" to (onSurface to primaryContainer),
                "right card" to (onSurface to secondaryContainer),
                "hint card" to (onSurface to tertiaryContainer),
                "wrong card" to (onSurface to errorContainer),
                "background" to (onBackground to background),
                "surface" to (onSurface to surface),
                "surface variant" to (onSurface to surfaceVariant),
                "small print" to (onSurfaceVariant to background),
                "own answer" to (primary to surface),
            )
        }

    @Test
    fun lettersCanBeReadByDayAndByNight() {
        listOf(LightColours, DarkColours).forEach { colours ->
            pairs(colours).forEach { (name, pair) ->
                val ratio = contrast(pair.first, pair.second)
                assertTrue("$name has a contrast of $ratio", ratio >= 4.5f)
            }
        }
    }

    @Test
    fun youngerChildrenGetLargerLetters() {
        val young = typographyFor(AgeBand.THREE_TO_FIVE)
        val older = typographyFor(AgeBand.SIX_TO_EIGHT)
        assertTrue(young.bodyLarge.fontSize.value > older.bodyLarge.fontSize.value)
        assertTrue(older.bodySmall.fontSize.value >= 12f)
    }
}
