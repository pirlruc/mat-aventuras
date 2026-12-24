package pt.mataventuras.app.prize

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import pt.mataventuras.domain.prize.BalloonBoard
import pt.mataventuras.domain.prize.BalloonFace
import pt.mataventuras.domain.prize.BreakoutBoard
import pt.mataventuras.domain.prize.BubbleBoard
import pt.mataventuras.domain.prize.ColourBoard
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.FishBoard
import pt.mataventuras.domain.prize.PrizeAsk
import pt.mataventuras.domain.prize.PrizeMove
import pt.mataventuras.domain.prize.PrizeUiState
import pt.mataventuras.domain.prize.RunnerBoard
import pt.mataventuras.domain.prize.SnakeBoard
import pt.mataventuras.domain.prize.TowerBoard

/** The field of the game that is on the board. */
@Composable
internal fun PrizeStage(
    state: PrizeUiState,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    when (val board = state.board) {
        is BalloonBoard -> BalloonStage(state, board, look, onMove)
        is FishBoard -> FishStage(state, board, look, onMove)
        is ColourBoard -> ColourStage(state, board, look, onMove)
        is BubbleBoard -> BubbleStage(state, board, look, onMove)
        is SnakeBoard -> SnakeStage(state, board, look, onMove)
        is BreakoutBoard -> BreakoutStage(state, board, look, onMove)
        is TowerBoard -> TowerStage(state, board, look)
        is RunnerBoard -> RunnerStage(state, board, look, onMove)
    }
}

/** The buttons under the field. Some games have none. */
@Composable
internal fun PrizeControls(
    state: PrizeUiState,
    look: StageLook,
    onMove: (PrizeMove) -> Unit,
) {
    when (val board = state.board) {
        is ColourBoard -> ColourPots(board, look, onMove)
        is SnakeBoard -> SnakeArrows(onMove)
        is BreakoutBoard -> PaddleArrows(onMove)
        is TowerBoard -> TowerAnswers(board, onMove)
        is BalloonBoard, is FishBoard, is BubbleBoard, is RunnerBoard -> Unit
    }
}

/** The scenery of [prize] without its things, for the cards. */
internal fun DrawScope.backdrop(
    prize: ComposePrize,
    colours: PrizePalette,
    seconds: Float,
) {
    when (prize) {
        ComposePrize.BALLOONS -> balloonSky(colours, seconds)
        ComposePrize.FISHING -> pond(colours, seconds)
        ComposePrize.COLOURING -> desk(colours)
        ComposePrize.BUBBLES -> bath(colours, seconds)
        ComposePrize.SNAKE -> meadow(colours, seconds)
        ComposePrize.BREAKOUT -> candySky(colours, seconds)
        ComposePrize.TOWER -> towerNight(colours, seconds)
        ComposePrize.RUNNER -> road(colours, seconds, 3, 1)
    }
}

private fun DrawScope.meadow(
    colours: PrizePalette,
    seconds: Float,
) {
    val scene = colours.scenes.getValue(ComposePrize.SNAKE)
    sky(scene.top, scene.near)
    cloudRow(colours.cloud.copy(alpha = 0.7f), seconds, size.height * 0.05f)
    hills(scene.far, size.height * 0.8f, size.height * 0.04f, 0.4f)
    hills(scene.near, size.height * 0.92f, size.height * 0.03f, 3f)
}

/** The picture on the intro card of [prize]. */
internal fun DrawScope.hero(
    prize: ComposePrize,
    brush: PrizeBrush,
    seconds: Float,
) {
    when (prize) {
        ComposePrize.BALLOONS -> balloonHero(brush, seconds)
        ComposePrize.FISHING -> fishHero(brush.colours, seconds)
        ComposePrize.COLOURING -> colourHero(brush.colours)
        ComposePrize.BUBBLES -> bubbleHero(brush, seconds)
        ComposePrize.SNAKE -> snakeHero(brush, seconds)
        ComposePrize.BREAKOUT -> breakoutHero(brush)
        ComposePrize.TOWER -> towerHero(brush.colours, seconds)
        ComposePrize.RUNNER -> runnerHero(brush.colours, seconds)
    }
}

/** True when the question has a picture, so a child who cannot read understands it. */
internal fun hasPicture(ask: PrizeAsk): Boolean = ask !is PrizeAsk.Answer && ask !is PrizeAsk.Blocks

/** The question as a picture. A question for ages 6–8 has none. */
internal fun DrawScope.askPicture(
    brush: PrizeBrush,
    ask: PrizeAsk,
) {
    val middle = Offset(size.width / 2, size.height / 2)
    val tall = size.height
    when (ask) {
        is PrizeAsk.Balloon ->
            inside(middle, Size(tall * 0.72f, tall * 0.97f)) {
                balloon(brush, brush.colours.stoneDark, ask.number, BalloonFace.NUMBER_AND_DOTS)
            }
        is PrizeAsk.Fish ->
            inside(middle, Size(tall * 1.2f, tall)) { fish(brush.colours, brush.colours.stoneDark, ask.mark, 0f) }
        is PrizeAsk.Paint -> inside(middle, Size(tall, tall)) { pot(brush.colours, ask.colour, false) }
        is PrizeAsk.Count -> countRow(brush, ask)
        is PrizeAsk.Answer, is PrizeAsk.Blocks -> Unit
    }
}

/** The numbers to pop. The ones that are gone are pale and the next one is big. */
private fun DrawScope.countRow(
    brush: PrizeBrush,
    ask: PrizeAsk.Count,
) {
    val slot = minOf(size.width / ask.numbers.size, size.height * 0.75f)
    val start = size.width / 2 - slot * (ask.numbers.size - 1) / 2f
    ask.numbers.forEachIndexed { index, number ->
        val at = Offset(start + index * slot, size.height / 2)
        val now = index == nextStep(ask)
        val radius = slot * if (now) 0.5f else 0.34f
        val fill = if (index < ask.step) brush.colours.starEmpty else brush.colours.bright(number)
        drawCircle(if (now) brush.colours.star else fill, radius, at)
        drawCircle(brush.colours.tag, radius * 0.74f, at)
        write(brush, number.toString(), at, radius * 1.05f)
    }
}
