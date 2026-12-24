package pt.mataventuras.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.R
import pt.mataventuras.app.ui.art.Confetti
import pt.mataventuras.app.ui.art.MASCOT_PICTURES
import pt.mataventuras.app.ui.parts.WideButton
import pt.mataventuras.domain.model.Mascot

/** Covers the lesson after a prize was won. */
@Composable
internal fun WinCard(
    mascot: Mascot,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier.fillMaxSize().testTag("win-card"),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Confetti()
            Column(
                Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(24.dp),
                Arrangement.spacedBy(20.dp),
                Alignment.CenterHorizontally,
            ) {
                Image(
                    painterResource(MASCOT_PICTURES.getValue(mascot)),
                    contentDescription = null,
                    Modifier.size(160.dp),
                )
                Text(
                    stringResource(R.string.prize_won),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.displaySmall,
                )
                WideButton(stringResource(R.string.continue_label), onContinue, Modifier.testTag("win-continue"))
            }
        }
    }
}
