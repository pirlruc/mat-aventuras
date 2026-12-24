package pt.mataventuras.app.ui.parent

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pt.mataventuras.app.R
import pt.mataventuras.app.ui.parts.PageBar
import pt.mataventuras.app.ui.parts.WideButton
import pt.mataventuras.domain.parent.AdultChallenge

/** The page for each step before the area opens. */
@Composable
internal fun ParentGate(
    state: ParentGateState,
    challenge: AdultChallenge,
    onBack: () -> Unit,
    holdMs: Long = ADULT_HOLD_MS,
) {
    val scope = rememberCoroutineScope()
    GatePage(onBack) {
        when (state.step) {
            GateStep.LOADING, GateStep.OPEN -> Loading()
            GateStep.HOLD ->
                AdultCheck(
                    challenge,
                    R.string.parent_hold,
                    R.string.continue_label,
                    holdMs,
                    state::adultPassed,
                )
            GateStep.RESET -> {
                Text(stringResource(R.string.pin_unreadable), style = MaterialTheme.typography.bodyLarge)
                AdultCheck(challenge, R.string.parent_hold_reset, R.string.pin_reset, holdMs) {
                    scope.launch { state.reset() }
                }
            }
            GateStep.PIN -> PinForm(state)
        }
    }
}

@Composable
private fun GatePage(
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(16.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterHorizontally,
        ) {
            PageBar(stringResource(R.string.parent_title), stringResource(R.string.back), onBack)
            Icon(
                painterResource(R.drawable.ic_lock),
                contentDescription = null,
                Modifier.size(72.dp),
                MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun Loading() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(Modifier.testTag("parent-loading"))
        Text(stringResource(R.string.parent_loading), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PinForm(state: ParentGateState) {
    val scope = rememberCoroutineScope()
    // Not rememberTextFieldState: that one would write the PIN into the saved state of the screen.
    val pin = remember { TextFieldState() }
    val again = remember { TextFieldState() }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(state.line.text, state.line.remaining),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("parent-line"),
            style = MaterialTheme.typography.bodyLarge,
        )
        PinField(R.string.pin_label, pin, "parent-pin")
        if (state.choosing) PinField(R.string.pin_confirm, again, "parent-pin-confirm")
        WideButton(
            stringResource(if (state.choosing) R.string.pin_save else R.string.pin_enter),
            {
                scope.launch {
                    state.submit("${pin.text}", "${again.text}")
                    pin.clearText()
                    again.clearText()
                }
            },
            Modifier.testTag("parent-pin-save"),
            enabled = !state.busy,
        )
    }
}

/** Hides every digit, the last one too, because a child may be watching. */
@Composable
private fun PinField(
    label: Int,
    state: TextFieldState,
    tag: String,
) {
    OutlinedSecureTextField(
        state = state,
        modifier = Modifier.fillMaxWidth().testTag(tag),
        textStyle = MaterialTheme.typography.titleLarge,
        label = { Text(stringResource(label)) },
        inputTransformation = OnlyDigits,
        textObfuscationMode = TextObfuscationMode.Hidden,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        shape = MaterialTheme.shapes.medium,
    )
}

private val OnlyDigits = InputTransformation { replace(0, length, digits(asCharSequence())) }

private fun digits(text: CharSequence): String = text.filter(Char::isDigit).take(DIGITS).toString()

@Composable
private fun AnswerField(
    value: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(digits(it)) },
        modifier = Modifier.fillMaxWidth().testTag("adult-answer"),
        textStyle = MaterialTheme.typography.titleLarge,
        label = { Text(stringResource(R.string.parent_answer)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
    )
}

/** A long press and then a sum, which a young child does not get past. */
@Composable
internal fun AdultCheck(
    challenge: AdultChallenge,
    holdText: Int,
    action: Int,
    holdMs: Long,
    onPassed: () -> Unit,
) {
    var held by remember { mutableStateOf(false) }
    if (!held) {
        HoldButton(stringResource(holdText), holdMs) { held = true }
        return
    }
    var answer by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.parent_hold_done),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("adult-hold-done"),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            stringResource(R.string.parent_sum, challenge.left, challenge.right),
            Modifier.testTag("adult-challenge"),
            style = MaterialTheme.typography.titleLarge,
        )
        AnswerField(answer) { answer = it }
        WideButton(
            stringResource(action),
            { if (answer == challenge.product.toString()) onPassed() else answer = "" },
            Modifier.testTag("adult-continue"),
        )
    }
}

/** Fills up while a finger stays on it. A screen reader user activates it instead, and still has the sum to solve. */
@Composable
private fun HoldButton(
    text: String,
    holdMs: Long,
    onHeld: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onHeld)
    var progress by remember { mutableFloatStateOf(0f) }
    val press =
        Modifier.pointerInput(holdMs) {
            detectTapGestures(
                onPress = {
                    val start = SystemClock.elapsedRealtime()
                    val fill =
                        scope.launch {
                            while (progress < 1f) {
                                delay(FRAME_MS)
                                progress = (SystemClock.elapsedRealtime() - start) / holdMs.toFloat()
                            }
                            done()
                        }
                    tryAwaitRelease()
                    fill.cancel()
                    progress = 0f
                },
            )
        }
    Surface(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).testTag("adult-hold").then(press).semantics {
            role = Role.Button
            onClick {
                done()
                true
            }
        },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            CircularProgressIndicator(progress = { progress }, Modifier.size(40.dp))
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

internal const val ADULT_HOLD_MS: Long = 1_500
private const val FRAME_MS: Long = 32
private const val DIGITS: Int = 4
