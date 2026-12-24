package pt.mataventuras.app.ui.parent

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import pt.mataventuras.app.R
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.ui.parts.PAGE_WIDTH
import pt.mataventuras.app.ui.parts.PageBar
import pt.mataventuras.app.ui.parts.Section
import pt.mataventuras.domain.entitlement.PremiumFeature
import pt.mataventuras.domain.entitlement.Season
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.parent.AdultChallenge
import pt.mataventuras.domain.parent.ParentSummary
import pt.mataventuras.domain.parent.PinGate

/** Everything a parent can see and set, behind a PIN. Nothing here leaves the device by itself. */
@Composable
internal fun ParentScreen(
    container: AppContainer,
    child: ChildProfile?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    challenge: AdultChallenge? = null,
) {
    val gate = remember { ParentGateState(container.pinRepository, PinGate(container.pinPolicy)) }
    val sum = remember { challenge ?: AdultChallenge.draw() }
    HideFromScreenshots()
    LaunchedEffect(gate) { gate.load() }
    if (gate.step == GateStep.OPEN) {
        ParentPage(container, child?.id ?: 0L, onBack, modifier)
    } else {
        ParentGate(gate, sum, onBack, modifier)
    }
}

/** Children's names and results stay out of screenshots and the list of recent apps. */
@Composable
private fun HideFromScreenshots() {
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
private fun ParentPage(
    container: AppContainer,
    firstId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val children by produceState<List<ChildProfile>?>(null) {
        container.repository.observeProfiles().collect { value = it }
    }
    var chosen by remember { mutableLongStateOf(firstId) }
    val known = children ?: return
    val child = known.firstOrNull { it.id == chosen } ?: known.firstOrNull()
    Box(modifier.fillMaxSize().testTag("parent-page").verticalScroll(rememberScrollState()), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = PAGE_WIDTH).fillMaxWidth().padding(16.dp), Arrangement.spacedBy(16.dp)) {
            PageBar(stringResource(R.string.parent_title), stringResource(R.string.back), onBack)
            if (child == null) {
                Text(stringResource(R.string.parent_choose_child), style = MaterialTheme.typography.bodyLarge)
            } else {
                Choices(known, child, { it.name }, { "parent-child" }) { chosen = it.id }
                ProgressSection(container, child)
                PrizeSection(container, child)
            }
            FamilySection(container.entitlements, container.family, Season.of(LocalDate.now().monthValue))
            if (container.entitlements.isUnlocked(PremiumFeature.CLASSROOM) && known.isNotEmpty()) {
                ClassSection(container, known)
            }
            if (child != null) DeleteSection(container, child)
            Text(stringResource(R.string.privacy), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ProgressSection(
    container: AppContainer,
    child: ChildProfile,
) {
    val summary by produceState<ParentSummary?>(null, child.id) {
        value = container.analytics.summarise(child.id, container.repository.sessionsFor(child.id))
    }
    Section(stringResource(R.string.parent_progress)) {
        val data = summary ?: return@Section
        if (data.byModule.isEmpty()) {
            Text(stringResource(R.string.parent_no_play), style = MaterialTheme.typography.bodyLarge)
        } else {
            ProgressReport(data)
        }
        WorksheetButton(child)
    }
}
