package pt.mataventuras.app.ui.store

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.room.RoomDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pt.mataventuras.app.R
import pt.mataventuras.app.ui.parent.AdultHold
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.data.store.RecordStore
import pt.mataventuras.data.store.StoreFailure
import pt.mataventuras.data.store.StoreState
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.parent.AdultChallenge

private const val HOLD_MS: Long = 1_500
private const val WAIT_MS: Long = 400

private enum class ParentStep { Child, Hold, Erase }

/**
 * Shows [content] only while the records store is open, so no screen ever
 * presents an empty app in place of records it could not read.
 */
@Composable
internal fun StoreGate(
    store: RecordStore,
    database: RoomDatabase,
    challenge: AdultChallenge = remember { AdultChallenge.draw() },
    content: @Composable () -> Unit,
) {
    val state by store.state.collectAsState()
    val scope = rememberCoroutineScope()
    StoreGate(
        state = state,
        onRetry = { scope.launch { store.open(database) } },
        onErase = { scope.launch { store.erase(database) } },
        challenge = challenge,
        content = content,
    )
}

/**
 * The gate for one [state]. [onErase] is reachable only for an erasable failure,
 * behind the adult hold and a second, explicit button.
 */
@Composable
internal fun StoreGate(
    state: StoreState,
    onRetry: () -> Unit,
    onErase: () -> Unit,
    challenge: AdultChallenge,
    content: @Composable () -> Unit,
) {
    when (state) {
        StoreState.Ready -> content()
        StoreState.Opening -> GatePage { Waiting() }
        is StoreState.Failed -> FailedGate(state.failure, onRetry, onErase, challenge)
    }
}

@Composable
private fun FailedGate(
    failure: StoreFailure,
    onRetry: () -> Unit,
    onErase: () -> Unit,
    challenge: AdultChallenge,
) {
    var step by remember(failure) { mutableStateOf(ParentStep.Child) }
    val back = { step = ParentStep.Child }
    BackHandler(enabled = step != ParentStep.Child, onBack = back)
    when (step) {
        ParentStep.Child ->
            GatePage {
                AskGrownUp(onRetry, onParent = { step = ParentStep.Hold }.takeIf { failure.erasable })
            }
        ParentStep.Hold ->
            GatePage(padding = 0.dp) {
                AdultHold(
                    challenge = challenge,
                    holdMs = HOLD_MS,
                    holdLabel = stringResource(R.string.hold_for_adult),
                    intro = stringResource(R.string.store_parent_intro),
                    buttonLabel = stringResource(R.string.continue_label),
                    onBack = back,
                ) { step = ParentStep.Erase }
            }
        ParentStep.Erase -> GatePage { ConfirmErase(failure, onErase, back) }
    }
}

// Every page scrolls, so a large font or a short screen never hides a button.
@Composable
private fun GatePage(
    padding: Dp = 24.dp,
    content: @Composable () -> Unit,
) {
    MatAventurasTheme(AgeBand.THREE_TO_FIVE) {
        val page =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
                .imePadding()
                .semantics { testTagsAsResourceId = true }
        Box(page, contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) { content() }
        }
    }
}

// Most opens finish at once, so nothing flashes before WAIT_MS.
@Composable
private fun Waiting() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(WAIT_MS)
        visible = true
    }
    if (visible) {
        CircularProgressIndicator(Modifier.testTag("store-waiting"))
        Line(stringResource(R.string.store_waiting))
    }
}

@Composable
private fun AskGrownUp(
    onRetry: () -> Unit,
    onParent: (() -> Unit)?,
) {
    Title(stringResource(R.string.store_ask_title))
    Line(stringResource(R.string.store_ask_body))
    Action(stringResource(R.string.store_try_again), "store-retry", onRetry)
    if (onParent != null) {
        Choice(stringResource(R.string.store_grown_up), "store-parent", onParent)
    }
}

@Composable
private fun ConfirmErase(
    failure: StoreFailure,
    onErase: () -> Unit,
    onBack: () -> Unit,
) {
    val cause =
        if (failure == StoreFailure.KEY_LOST) R.string.store_lost_key else R.string.store_unreadable
    Line(stringResource(cause))
    Line(stringResource(R.string.store_erase_warning))
    Action(stringResource(R.string.back), "store-back", onBack)
    Choice(stringResource(R.string.store_erase), "store-erase", onErase)
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun Line(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
}

@Composable
private fun Action(
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag(tag)) { Text(label) }
}

@Composable
private fun Choice(
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick, Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag(tag)) { Text(label) }
}
