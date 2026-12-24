package pt.mataventuras.app.ui.lesson.board

import android.content.res.Resources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import pt.mataventuras.domain.play.Face
import pt.mataventuras.domain.play.PlayLanguage
import pt.mataventuras.domain.play.Scene

/**
 * The picture above the answers. [found] marks the cells of a list, such as the
 * words of a soup, that the child has done.
 */
@Composable
internal fun SceneView(
    scene: Scene,
    area: DpSize,
    language: PlayLanguage,
    modifier: Modifier = Modifier,
    found: Set<Int> = emptySet(),
) {
    Box(modifier.size(area), contentAlignment = Alignment.Center) {
        when (scene) {
            is Scene.None -> Unit
            is Scene.Big -> BigScene(scene.face, area)
            is Scene.Groups -> GroupsScene(scene, area)
            is Scene.Grid -> GridScene(scene, area, found)
            is Scene.Search -> SearchScene(scene, area)
            is Scene.Word -> WordScene(scene, area)
            is Scene.Cipher -> CipherScene(scene, area)
            is Scene.Coins -> CoinsScene(scene.cents, area, language)
        }
    }
}

@Composable
private fun BigScene(
    face: Face,
    area: DpSize,
) {
    FaceView(face, Modifier.size(area.width, min(area.height, 220.dp)))
}

@Composable
private fun GroupsScene(
    scene: Scene.Groups,
    area: DpSize,
) {
    val resources = LocalResources.current
    val room = DpSize((area.width - GROUP_GAP * scene.groups.size) / scene.groups.size, area.height - GROUP_GAP)
    Row(horizontalArrangement = Arrangement.spacedBy(GROUP_GAP), verticalAlignment = Alignment.CenterVertically) {
        scene.groups.forEach { group ->
            val name = resources.groupName(group)
            Surface(
                Modifier.clearAndSetSemantics { contentDescription = name },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                EvenGrid(planCells(group.count, room, gap = 2.dp), Modifier.padding(6.dp)) { index ->
                    val gone = index >= group.count - group.crossed
                    FaceView(group.face, Modifier.alpha(if (gone) GONE else 1f))
                    if (gone) CrossedOut()
                }
            }
        }
    }
}

/** Each thing of [group] one by one, so that it can be counted by ear. */
internal fun Resources.groupName(group: Scene.Group): String {
    val one = if (group.face is Face.Dots) "●" else faceName(group.face)
    return List(group.count) { if (it >= group.count - group.crossed) "✗" else one }.joinToString(" ")
}

@Composable
private fun CrossedOut() {
    val colour = MaterialTheme.colorScheme.error
    Canvas(Modifier.fillMaxSize().padding(4.dp)) {
        val line = size.minDimension * 0.1f
        drawLine(colour, Offset.Zero, Offset(size.width, size.height), line, StrokeCap.Round)
        drawLine(colour, Offset(size.width, 0f), Offset(0f, size.height), line, StrokeCap.Round)
    }
}

@Composable
private fun GridScene(
    scene: Scene.Grid,
    area: DpSize,
    found: Set<Int>,
) {
    val ratio = faceRatio(scene.cells.filterNotNull())
    val plan = planCells(scene.cells.size, area, ratio, scene.columns, 6.dp)
    EvenGrid(plan) { index ->
        val face = scene.cells[index]
        Tile(focus = face == null, done = index in found) { FaceView(face ?: HOLE, Modifier.padding(2.dp)) }
    }
}

/** Width over height that suits [faces]: long words need wide cells. */
internal fun faceRatio(faces: List<Face>): Float {
    val longest = faces.filterIsInstance<Face.Text>().maxOfOrNull { it.value.length } ?: 1
    return (longest * 0.42f).coerceIn(1f, 5f)
}

/** A flat cell of a picture. It cannot be tapped. */
@Composable
internal fun Tile(
    modifier: Modifier = Modifier,
    focus: Boolean = false,
    done: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val fill =
        when {
            done -> colours.secondaryContainer
            focus -> colours.primaryContainer
            else -> colours.surface
        }
    Surface(
        modifier.fillMaxSize(),
        shape = MaterialTheme.shapes.extraSmall,
        color = fill,
        contentColor = colours.onSurface,
        border = BorderStroke(2.dp, if (focus) colours.primary else colours.outlineVariant),
    ) { content() }
}

@Composable
private fun SearchScene(
    scene: Scene.Search,
    area: DpSize,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(GROUP_GAP), verticalAlignment = Alignment.CenterVertically) {
        val model = area.width * 0.22f
        Box(Modifier.size(model)) { Tile(focus = true) { FaceView(scene.model, Modifier.padding(6.dp)) } }
        val room = DpSize(area.width - model - GROUP_GAP, area.height)
        EvenGrid(planCells(scene.cells.size, room, columns = scene.columns, gap = 6.dp)) { FaceView(scene.cells[it]) }
    }
}

@Composable
private fun WordScene(
    scene: Scene.Word,
    area: DpSize,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FaceView(Face.Picture(scene.picture), Modifier.size(area.height * 0.55f))
        val room = DpSize(area.width, area.height * 0.4f)
        EvenGrid(planCells(scene.letters.size, room, columns = scene.letters.size, gap = 4.dp)) { index ->
            val letter = scene.letters[index]
            Tile(focus = letter == null) { FaceView(letter?.let { Face.Text(it) } ?: HOLE) }
        }
    }
}

@Composable
private fun CipherScene(
    scene: Scene.Cipher,
    area: DpSize,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val legend = DpSize(area.width, area.height * 0.5f)
        EvenGrid(planCells(scene.legend.size, legend, 1.9f, gap = 6.dp)) { index ->
            val (sign, value) = scene.legend[index]
            Tile {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FaceView(sign, Modifier.weight(1f))
                    FaceView(value, Modifier.weight(1f))
                }
            }
        }
        val code = DpSize(area.width, area.height * 0.42f)
        EvenGrid(planCells(scene.code.size, code, columns = scene.code.size, gap = 4.dp)) { index ->
            Tile(focus = true) { FaceView(scene.code[index]) }
        }
    }
}

@Composable
private fun CoinsScene(
    cents: List<Int>,
    area: DpSize,
    language: PlayLanguage,
) {
    EvenGrid(planCells(cents.size, area)) { index ->
        val coin = cents[index]
        val gold = coin in GOLD
        Surface(
            Modifier.size(coinSize(coin, planCells(cents.size, area).cell.height)),
            shape = CircleShape,
            color = if (gold) GOLD_COLOUR else SILVER_COLOUR,
            contentColor = COIN_INK,
            border = BorderStroke(4.dp, if (gold) GOLD_EDGE else SILVER_EDGE),
        ) {
            FaceView(Face.Text(language.coin(coin)), Modifier.padding(8.dp))
        }
    }
}

/** Larger values get larger coins, but every one stays easy to read. */
private fun coinSize(
    cents: Int,
    room: Dp,
): Dp = room * (0.8f + 0.2f * (cents.coerceAtMost(200) / 200f))

private val HOLE = Face.Text("?")
private val GROUP_GAP = 12.dp
private const val GONE = 0.45f
private val GOLD = setOf(10, 20, 25, 50)
private val GOLD_COLOUR = Color(0xFFFFD25E)
private val GOLD_EDGE = Color(0xFFD69A16)
private val SILVER_COLOUR = Color(0xFFE3E7EE)
private val SILVER_EDGE = Color(0xFF9AA3B2)
private val COIN_INK = Color(0xFF2B2540)
