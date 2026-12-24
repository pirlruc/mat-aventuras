package pt.mataventuras.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.tokensFor

/**
 * Colour roles by day. Primary is an action, secondary is a right answer,
 * tertiary is a prize or a star, and error is a wrong answer.
 */
internal val LightColours: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF1F5FBF),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD9E6FF),
        onPrimaryContainer = Color(0xFF0B2A5B),
        secondary = Color(0xFF1E7A4B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCFF2DC),
        onSecondaryContainer = Color(0xFF07331C),
        tertiary = Color(0xFF8A5300),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFE3A8),
        onTertiaryContainer = Color(0xFF3A2200),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFBDAD6),
        onErrorContainer = Color(0xFF410E0B),
        background = Color(0xFFFFF7EA),
        onBackground = Color(0xFF2B2540),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF2B2540),
        surfaceVariant = Color(0xFFF1E7D8),
        onSurfaceVariant = Color(0xFF5B5470),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF),
        surfaceContainerHighest = Color(0xFFF1E7D8),
        outline = Color(0xFF7A728C),
        outlineVariant = Color(0xFFDDD3C4),
    )

/** The same roles at night. */
internal val DarkColours: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFA9C7FF),
        onPrimary = Color(0xFF062E6F),
        primaryContainer = Color(0xFF1D4382),
        onPrimaryContainer = Color(0xFFD9E6FF),
        secondary = Color(0xFF8FDCAE),
        onSecondary = Color(0xFF00391C),
        secondaryContainer = Color(0xFF17552F),
        onSecondaryContainer = Color(0xFFCFF2DC),
        tertiary = Color(0xFFFFC766),
        onTertiary = Color(0xFF432C00),
        tertiaryContainer = Color(0xFF5F4100),
        onTertiaryContainer = Color(0xFFFFE3A8),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF8C1D18),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF16142B),
        onBackground = Color(0xFFE9E5FF),
        surface = Color(0xFF23203F),
        onSurface = Color(0xFFE9E5FF),
        surfaceVariant = Color(0xFF322E55),
        onSurfaceVariant = Color(0xFFCBC5E3),
        surfaceContainerLow = Color(0xFF23203F),
        surfaceContainer = Color(0xFF23203F),
        surfaceContainerHigh = Color(0xFF2A2749),
        surfaceContainerHighest = Color(0xFF322E55),
        outline = Color(0xFF968FAF),
        outlineVariant = Color(0xFF474269),
    )

/** Soft corners for every surface. */
private val SoftShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(36.dp),
    )

/** The device's rounded face. A device without one uses its default face. */
private val Rounded: FontFamily =
    DeviceFontFamilyName("sans-serif-rounded").let { name ->
        FontFamily(
            Font(name, FontWeight.Medium),
            Font(name, FontWeight.Bold),
            Font(name, FontWeight.ExtraBold),
        )
    }

/** Type sizes for [age]. Younger children get larger letters. */
internal fun typographyFor(age: AgeBand): Typography {
    val tokens = tokensFor(age)
    val title = tokens.titleSp
    val body = tokens.bodySp
    return Typography(
        displaySmall = style(title + 10, FontWeight.ExtraBold),
        headlineLarge = style(title + 4, FontWeight.ExtraBold),
        headlineMedium = style(title, FontWeight.ExtraBold),
        headlineSmall = style(title - 4, FontWeight.Bold),
        titleLarge = style(body + 4, FontWeight.Bold),
        titleMedium = style(body, FontWeight.Bold),
        titleSmall = style(body - 2, FontWeight.Bold),
        bodyLarge = style(body, FontWeight.Medium),
        bodyMedium = style(body - 2, FontWeight.Medium),
        bodySmall = style(body - 4, FontWeight.Medium),
        labelLarge = style(body, FontWeight.Bold),
        labelMedium = style(body - 2, FontWeight.Bold),
        labelSmall = style(body - 4, FontWeight.Bold),
    )
}

private fun style(
    size: Int,
    weight: FontWeight,
): TextStyle =
    TextStyle(fontFamily = Rounded, fontWeight = weight, fontSize = size.sp, lineHeight = (size * LINE).sp)

private const val LINE = 1.25f

/** Theme of every screen. Letters follow [age]; colours follow the device. */
@Composable
fun MatAventurasTheme(
    age: AgeBand,
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (dark) DarkColours else LightColours,
        typography = typographyFor(age),
        shapes = SoftShapes,
        content = content,
    )
}
