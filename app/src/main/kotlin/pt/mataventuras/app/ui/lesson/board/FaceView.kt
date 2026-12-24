package pt.mataventuras.app.ui.lesson.board

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.mataventuras.app.R
import pt.mataventuras.app.ui.art.PAINT_COLOURS
import pt.mataventuras.app.ui.art.drawClock
import pt.mataventuras.app.ui.art.drawDots
import pt.mataventuras.app.ui.art.drawPie
import pt.mataventuras.app.ui.art.drawShapeFace
import pt.mataventuras.app.ui.art.drawSwatch
import pt.mataventuras.app.ui.text.PAINT_NAMES
import pt.mataventuras.app.ui.text.SHAPE_NAMES
import pt.mataventuras.app.ui.text.phrase
import pt.mataventuras.domain.play.Face
import pt.mataventuras.domain.text.Phrase

/** Draws [face] as large as the space allows, with a name for screen readers. */
@Composable
internal fun FaceView(
    face: Face,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val name = resources.faceName(face)
    Box(
        modifier.fillMaxSize().clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        when (face) {
            is Face.Number -> FaceText("${face.value}")
            is Face.Text -> FaceText(face.value)
            is Face.Label -> FaceText(resources.phrase(Phrase(face.id)))
            is Face.Picture -> FaceText(face.emoji, Modifier.scale(face.size))
            else -> FaceDrawing(face)
        }
    }
}

@Composable
private fun FaceText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.padding(4.dp),
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 112.sp, stepSize = 1.sp),
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

@Composable
private fun FaceDrawing(face: Face) {
    val ink = LocalContentColor.current
    val colours = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxSize()) {
        when (face) {
            is Face.Shape -> drawShapeFace(face, ink)
            is Face.Swatch -> drawSwatch(PAINT_COLOURS.getValue(face.paint), ink)
            is Face.Clock -> drawClock(face.minutes, colours.surface, colours.onSurface, colours.error)
            is Face.Pie -> drawPie(face, colours.surface, colours.onSurface, PIE)
            is Face.Dots -> drawDots(face.count, ink)
            else -> Unit
        }
    }
}

/** What a screen reader says for [face]. A clock says where its hands are, not the time. */
internal fun Resources.faceName(face: Face): String =
    when (face) {
        is Face.Number -> "${face.value}"
        is Face.Text -> face.value
        is Face.Label -> phrase(Phrase(face.id))
        is Face.Picture -> pictureName(face)
        is Face.Dots ->
            if (face.count ==
                1
            ) {
                getString(R.string.face_dots_one)
            } else {
                getString(R.string.face_dots, face.count)
            }
        is Face.Swatch -> getString(PAINT_NAMES.getValue(face.paint))
        is Face.Shape -> shapeName(face)
        is Face.Clock -> getString(R.string.face_clock, shortHand(face.minutes), longHand(face.minutes))
        is Face.Pie -> getString(R.string.face_pie, face.filled, face.parts)
    }

private fun Resources.pictureName(face: Face.Picture): String =
    if (face.size == 1f) face.emoji else getString(R.string.face_size, face.emoji, (face.size * 10).toInt())

private fun Resources.shapeName(face: Face.Shape): String {
    val name = getString(SHAPE_NAMES.getValue(face.shape))
    if (face.shadow) return getString(R.string.face_shadow, name)
    return getString(R.string.face_shape, name, getString(PAINT_NAMES.getValue(face.paint)))
}

/** The number the short hand points at, or the two numbers it is between. */
internal fun shortHand(minutes: Int): String {
    val hour = (minutes / 60 + 11) % 12 + 1
    return if (minutes % 60 == 0) "$hour" else "$hour–${hour % 12 + 1}"
}

/** The number the long hand points at. */
internal fun longHand(minutes: Int): Int = (minutes % 60 / 5 + 11) % 12 + 1

private val PIE = Color(0xFFF77F1B)
