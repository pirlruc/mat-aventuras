package pt.mataventuras.app.prize

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.PrizeDirection
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizePoint
import pt.mataventuras.domain.prize.PrizeRect

/** Smallest thing a child of 3 has to hit. */
internal val YOUNG_TARGET: Dp = 88.dp

/** Smallest control for ages 6–8. The guide asks for 56 dp. */
internal val OLDER_TARGET: Dp = 64.dp

/** Size of a thing on a field with [width]. Three of them fit side by side. */
internal fun thingSize(width: Dp): Dp = (width * 0.27f).coerceIn(YOUNG_TARGET, 150.dp)

/** Puts a thing at [point]. At 0 and 1 the thing still touches the edge from the inside. */
internal fun Modifier.fieldSpot(point: PrizePoint): Modifier =
    layout { measurable, constraints ->
        val thing = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val x = (constraints.maxWidth - thing.width) * point.x
        val y = (constraints.maxHeight - thing.height) * point.y
        layout(constraints.maxWidth, constraints.maxHeight) { thing.place(x.roundToInt(), y.roundToInt()) }
    }

/** Puts a thing over [part] of the field. It is never smaller than [YOUNG_TARGET]. */
internal fun Modifier.fieldPart(part: PrizeRect): Modifier =
    layout { measurable, constraints ->
        val least = YOUNG_TARGET.roundToPx()
        val width = (constraints.maxWidth * part.width).roundToInt().coerceAtLeast(least)
        val height = (constraints.maxHeight * part.height).roundToInt().coerceAtLeast(least)
        val thing = measurable.measure(Constraints.fixed(width, height))
        val x = constraints.maxWidth * (part.left + part.right) / 2 - width / 2f
        val y = constraints.maxHeight * (part.top + part.bottom) / 2 - height / 2f
        layout(constraints.maxWidth, constraints.maxHeight) { thing.place(x.roundToInt(), y.roundToInt()) }
    }

/** A thing the child taps. [name] is for the screen reader. */
internal fun Modifier.prizeThing(
    tag: String,
    name: String,
    onTap: () -> Unit,
): Modifier =
    testTag(tag)
        .semantics { contentDescription = name }
        .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onTap)

/** The middle of a thing of [thing] pixels that sits at [point], as [fieldSpot] places it. */
internal fun DrawScope.spotCentre(
    point: PrizePoint,
    thing: Size,
): Offset =
    Offset(
        (size.width - thing.width) * point.x + thing.width / 2,
        (size.height - thing.height) * point.y + thing.height / 2,
    )

/** The way of a swipe, or null while it is shorter than [slop]. */
internal fun swipeDirection(
    way: Offset,
    slop: Float,
): PrizeDirection? =
    when {
        maxOf(abs(way.x), abs(way.y)) < slop -> null
        abs(way.x) > abs(way.y) -> if (way.x > 0) PrizeDirection.RIGHT else PrizeDirection.LEFT
        else -> if (way.y > 0) PrizeDirection.DOWN else PrizeDirection.UP
    }

/** The arrow drawing points up. This turns it to [direction]. */
internal fun arrowTurn(direction: PrizeDirection): Float =
    when (direction) {
        PrizeDirection.UP -> 0f
        PrizeDirection.RIGHT -> 90f
        PrizeDirection.DOWN -> 180f
        PrizeDirection.LEFT -> 270f
    }

/** A round button that steers to [direction]. */
@Composable
internal fun SteerButton(
    direction: PrizeDirection,
    onMove: (PrizeMove) -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = { onMove(PrizeMove.Steer(direction)) },
        modifier = modifier.size(OLDER_TARGET).testTag("prize-steer-${direction.name.lowercase()}"),
    ) {
        Icon(
            painter = painterResource(R.drawable.prize_ic_arrow),
            contentDescription = LocalContext.current.steerName(direction),
            modifier = Modifier.size(36.dp).rotate(arrowTurn(direction)),
        )
    }
}
