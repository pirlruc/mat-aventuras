package pt.mataventuras.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.WinCard
import pt.mataventuras.app.ui.home.HomeScreen
import pt.mataventuras.app.ui.lesson.LessonActions
import pt.mataventuras.app.ui.lesson.LessonScreen
import pt.mataventuras.app.ui.lesson.playLanguage
import pt.mataventuras.app.ui.parent.ParentScreen
import pt.mataventuras.app.ui.profile.NewProfileScreen
import pt.mataventuras.app.ui.profile.ProfilesScreen
import pt.mataventuras.app.ui.rewards.RewardsScreen
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.model.Mascot

/** Shows the screen the child is on. [onPrize] opens a prize for a child. */
@Composable
internal fun NavGraph(
    container: AppContainer,
    speaker: Speaker,
    onPrize: (ChildProfile) -> Unit,
    prizes: PrizeResults,
    memory: RouteMemory = viewModel(),
) {
    val scope = rememberCoroutineScope()
    val nav = remember { Navigator(container, memory, scope) }
    LaunchedEffect(nav, prizes) { nav.follow(prizes) }
    MatAventurasTheme(nav.child?.ageGroup ?: AgeBand.THREE_TO_FIVE) {
        Surface(
            Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(Modifier.safeDrawingPadding().imePadding().testTag("safe-drawing")) {
                Screen(nav, container, speaker, onPrize, prizes.won, memory)
            }
            if (prizes.won) WinCard(nav.child?.favouriteMascot ?: Mascot.SPEEDY_HEDGEHOG, prizes.onSeen)
        }
    }
}

@Composable
private fun Screen(
    nav: Navigator,
    container: AppContainer,
    speaker: Speaker,
    onPrize: (ChildProfile) -> Unit,
    quiet: Boolean,
    memory: RouteMemory,
) {
    val at = nav.at
    val child = nav.child
    when {
        at == Destination.Parents -> {
            BackHandler(onBack = nav.toHome)
            ParentScreen(container, child, nav.toHome)
        }
        at == Destination.Profiles || at == Destination.NewProfile -> Entry(nav, container, speaker)
        child == null -> Unit
        at is Destination.Lesson -> {
            val language = LocalResources.current.playLanguage()
            val state = remember(child.id, at.category) { memory.lesson(container, child, at.category, language) }
            LessonScreen(state, child, speaker, LessonActions({ onPrize(child) }, nav.toHome), quiet = quiet)
        }
        at == Destination.Rewards -> {
            BackHandler(onBack = nav.toHome)
            RewardsScreen(container, child, speaker, nav.toHome)
        }
        else -> {
            BackHandler(onBack = nav.toProfiles)
            HomeScreen(child, speaker, nav.homeActions)
        }
    }
}

/** The list of children, or the questions for a new one when there are none. */
@Composable
private fun Entry(
    nav: Navigator,
    container: AppContainer,
    speaker: Speaker,
) {
    val children by container.children.collectAsStateWithLifecycle(null)
    val known = children ?: return
    when {
        known.isEmpty() -> NewProfileScreen(speaker, nav.toFirstLesson)
        nav.at == Destination.NewProfile -> {
            BackHandler(onBack = nav.toProfiles)
            NewProfileScreen(speaker, nav.toFirstLesson, onBack = nav.toProfiles)
        }
        else ->
            ProfilesScreen(known, speaker, onPick = nav.toChild, onNew = nav.toNewProfile, onParents = nav.toParents)
    }
}
