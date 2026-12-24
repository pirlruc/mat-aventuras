package pt.mataventuras.app.prize

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.mataventuras.app.R
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeUiEvent
import pt.mataventuras.domain.prize.PrizeUiState

/** The card that explains the game. */
@Composable
internal fun PrizeIntroCard(
    state: PrizeUiState,
    look: CardLook,
    onExit: () -> Unit,
    onEvent: (PrizeUiEvent) -> Unit,
) {
    PrizeCard(
        state = state,
        look = look,
        words = LocalContext.current.prizeCard(look.prize),
        main =
            CardButton("prize-play", R.string.prize_play, R.drawable.prize_ic_play) { onEvent(PrizeUiEvent.Start) },
        other = CardButton("prize-back", R.string.prize_back, R.drawable.prize_ic_exit, onExit),
    )
}

/** The card while the game waits. */
@Composable
internal fun PrizePauseCard(
    state: PrizeUiState,
    look: CardLook,
    onExit: () -> Unit,
    onEvent: (PrizeUiEvent) -> Unit,
) {
    PrizeCard(
        state = state,
        look = look,
        words = stringResource(R.string.prize_pause_title),
        main =
            CardButton("prize-resume", R.string.prize_resume, R.drawable.prize_ic_play) {
                onEvent(PrizeUiEvent.Resume)
            },
        other = CardButton("prize-exit", R.string.prize_exit, R.drawable.prize_ic_exit, onExit),
    )
}

/** The card at the end, with the stars of the game. */
@Composable
internal fun PrizeWinCard(
    state: PrizeUiState,
    look: CardLook,
    onFinished: () -> Unit,
) {
    PrizeCard(
        state = state,
        look = look,
        words = stringResource(R.string.prize_win_title),
        main = CardButton("prize-continue", R.string.prize_win_continue, R.drawable.prize_ic_star, onFinished),
        other = null,
    )
}

@Composable
private fun PrizeCard(
    state: PrizeUiState,
    look: CardLook,
    words: String,
    main: CardButton,
    other: CardButton?,
) {
    val won = state.phase == PrizePhase.WON
    Box(Modifier.fillMaxSize().testTag("prize-card"), contentAlignment = Alignment.Center) {
        Spacer(Modifier.fillMaxSize().sceneBehind(state, look))
        Surface(
            shape = RoundedCornerShape(36.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 6.dp,
            modifier = Modifier.safeDrawingPadding().padding(16.dp).widthIn(max = 460.dp),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Canvas(Modifier.fillMaxWidth().height(180.dp)) {
                    if (won) trophy(look.brush.colours, state) else hero(look.prize, look.brush, state.sceneSeconds)
                }
                Text(
                    words,
                    fontSize = if (won) 34.sp else 22.sp,
                    lineHeight = if (won) 40.sp else 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                if (won) StarCount(state.stars, look.brush.colours)
                MainButton(main, look.target)
                if (other != null) OtherButton(other, look.target)
            }
        }
    }
}

@Composable
private fun MainButton(
    button: CardButton,
    target: Dp,
) {
    Button(
        onClick = button.onTap,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = target).testTag(button.tag),
    ) { ButtonFace(button, 26) }
}

@Composable
private fun OtherButton(
    button: CardButton,
    target: Dp,
) {
    OutlinedButton(
        onClick = button.onTap,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = target).testTag(button.tag),
    ) { ButtonFace(button, 20) }
}

@Composable
private fun ButtonFace(
    button: CardButton,
    textSp: Int,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(button.icon), contentDescription = null, modifier = Modifier.size(32.dp))
        Spacer(Modifier.size(12.dp))
        Text(stringResource(button.text), fontSize = textSp.sp, fontWeight = FontWeight.Bold)
    }
}

/** Three stars with faces and confetti that keeps falling. */
internal fun DrawScope.trophy(
    colours: PrizePalette,
    state: PrizeUiState,
) {
    val side = size.minDimension
    repeat(20) { index ->
        val x = size.width * ((index * 0.7549f + 0.03f) % 1f)
        val y = size.height * ((index * 0.5698f + state.sceneSeconds * 0.12f) % 1f)
        drawCircle(colours.bright(index), side * 0.022f, Offset(x, y))
    }
    listOf(-1f, 1f, 0f).forEach { place ->
        val radius = side * if (place == 0f) 0.42f else 0.26f
        val at = Offset(size.width / 2 + place * side * 0.56f, size.height * if (place == 0f) 0.48f else 0.66f)
        shape(starPath(at, radius), colours.star, colours.outline, side * 0.018f)
        face(at, radius * 0.9f, colours.outline)
    }
}

private fun Modifier.sceneBehind(
    state: PrizeUiState,
    look: CardLook,
): Modifier = drawBehind { backdrop(look.prize, look.brush.colours, state.sceneSeconds) }
