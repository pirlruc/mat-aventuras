package pt.mataventuras.app.prize

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PaintColour

/**
 * The scenery of one game, from the top of the field to the bottom.
 */
internal data class SceneColours(
    val top: Color,
    val bottom: Color,
    val far: Color,
    val near: Color,
)

/**
 * The colours of the games. Cards, buttons, and texts use the colour scheme of the theme.
 * [tag] is the plate behind a number and [ink] is the number, so a number never sits on a
 * game colour. [bright] paints balloons, fish, and confetti. [night] shows a moon and not a sun.
 */
internal data class PrizePalette(
    val scenes: Map<ComposePrize, SceneColours>,
    val bright: List<Color>,
    val paints: Map<PaintColour, Color>,
    val tag: Color,
    val ink: Color,
    val outline: Color,
    val star: Color,
    val starEmpty: Color,
    val light: Color,
    val cloud: Color,
    val leaf: Color,
    val leafDark: Color,
    val wood: Color,
    val woodDark: Color,
    val stone: Color,
    val stoneDark: Color,
    val cream: Color,
    val night: Boolean,
) {
    /** One of the bright colours. Any [index] works. */
    fun bright(index: Int): Color = bright[index.mod(bright.size)]
}

private val PAINTS: Map<PaintColour, Color> =
    mapOf(
        PaintColour.RED to Color(0xFFE53935),
        PaintColour.BLUE to Color(0xFF1E88E5),
        PaintColour.YELLOW to Color(0xFFFFD600),
        PaintColour.GREEN to Color(0xFF43A047),
        PaintColour.ORANGE to Color(0xFFFB8C00),
        PaintColour.PURPLE to Color(0xFF8E24AA),
    )

internal val LightPrizePalette: PrizePalette =
    PrizePalette(
        scenes =
            mapOf(
                ComposePrize.BALLOONS to scene(0xFF64C8FF, 0xFFE3F7FF, 0xFFA5DB8B, 0xFF6CBF59),
                ComposePrize.FISHING to scene(0xFF4FC3F7, 0xFF01579B, 0xFFBCEBFF, 0xFFF3D9A2),
                ComposePrize.COLOURING to scene(0xFFFFE3EC, 0xFFFFF6E0, 0xFFFFC9DA, 0xFFE0A96D),
                ComposePrize.BUBBLES to scene(0xFFB2F0E8, 0xFFE0FBF7, 0xFF8ADFD4, 0xFFFFFFFF),
                ComposePrize.SNAKE to scene(0xFF9CDB6E, 0xFF8ED25F, 0xFFA9E27C, 0xFF3E8E41),
                ComposePrize.BREAKOUT to scene(0xFF7E6BE0, 0xFFF39AC7, 0xFFFFD1E8, 0xFF5C4BC0),
                ComposePrize.TOWER to scene(0xFF5B4FC4, 0xFFFFB199, 0xFF8B7BE0, 0xFF5AAE6A),
                ComposePrize.RUNNER to scene(0xFFFFC36B, 0xFFFFF0C9, 0xFF8CCB7E, 0xFF5FB35A),
            ),
        bright =
            listOf(
                Color(0xFFFF5A5F),
                Color(0xFFFFB300),
                Color(0xFF2EB872),
                Color(0xFF3D8BFD),
                Color(0xFFB05CE6),
                Color(0xFFFF7AB6),
            ),
        paints = PAINTS,
        tag = Color(0xFFFFFFFF),
        ink = Color(0xFF2B2350),
        outline = Color(0xFF2B2350),
        star = Color(0xFFFFC107),
        starEmpty = Color(0x552B2350),
        light = Color(0xFFFFE27A),
        cloud = Color(0xFFFFFFFF),
        leaf = Color(0xFF55B65A),
        leafDark = Color(0xFF2E7D32),
        wood = Color(0xFFC98B4E),
        woodDark = Color(0xFF8D5A2B),
        stone = Color(0xFFD9D3EE),
        stoneDark = Color(0xFFA99FCB),
        cream = Color(0xFFFFF3E0),
        night = false,
    )

internal val DarkPrizePalette: PrizePalette =
    PrizePalette(
        scenes =
            mapOf(
                ComposePrize.BALLOONS to scene(0xFF141B4D, 0xFF3B4A8C, 0xFF2F5A4B, 0xFF1F4336),
                ComposePrize.FISHING to scene(0xFF0E4A6B, 0xFF041B33, 0xFF1B2A55, 0xFF6E6145),
                ComposePrize.COLOURING to scene(0xFF3A2B4F, 0xFF4A3557, 0xFF523E69, 0xFF6B4A2E),
                ComposePrize.BUBBLES to scene(0xFF0F4249, 0xFF1C6169, 0xFF17535B, 0xFFB9D9DC),
                ComposePrize.SNAKE to scene(0xFF2C5A33, 0xFF27512E, 0xFF34683B, 0xFF16361C),
                ComposePrize.BREAKOUT to scene(0xFF1B1545, 0xFF4F2A5E, 0xFF6A4C8C, 0xFF2D2466),
                ComposePrize.TOWER to scene(0xFF110E33, 0xFF43305F, 0xFF2C2557, 0xFF23512F),
                ComposePrize.RUNNER to scene(0xFF1C2452, 0xFF6B4A6E, 0xFF2C4F3B, 0xFF1F3D2C),
            ),
        bright =
            listOf(
                Color(0xFFFF7478),
                Color(0xFFFFC23D),
                Color(0xFF45CE89),
                Color(0xFF5FA3FF),
                Color(0xFFC27BF2),
                Color(0xFFFF93C5),
            ),
        paints = PAINTS,
        tag = Color(0xFFFFF7E6),
        ink = Color(0xFF241C47),
        outline = Color(0xFF17122F),
        star = Color(0xFFFFCA28),
        starEmpty = Color(0x66FFFFFF),
        light = Color(0xFFFFF1B8),
        cloud = Color(0xFF55639F),
        leaf = Color(0xFF3F8F4C),
        leafDark = Color(0xFF1F5A2A),
        wood = Color(0xFF9A6A3C),
        woodDark = Color(0xFF5F3C1D),
        stone = Color(0xFF8F86B5),
        stoneDark = Color(0xFF5F5788),
        cream = Color(0xFFF3E6CF),
        night = true,
    )

private fun scene(
    top: Long,
    bottom: Long,
    far: Long,
    near: Long,
): SceneColours = SceneColours(Color(top), Color(bottom), Color(far), Color(near))

/** The palette for a theme with this [background]. */
internal fun prizePaletteFor(background: Color): PrizePalette =
    if (background.luminance() < 0.5f) DarkPrizePalette else LightPrizePalette

/** Follows the theme, so a dark theme needs no change here. */
@Composable
@ReadOnlyComposable
internal fun prizePalette(): PrizePalette = prizePaletteFor(MaterialTheme.colorScheme.background)
