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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.viewmodel.compose.viewModel
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.WinCard
import pt.mataventuras.app.ui.home.HomeActions
import pt.mataventuras.app.ui.home.HomeScreen
import pt.mataventuras.app.ui.lesson.LessonActions
import pt.mataventuras.app.ui.lesson.LessonScreen
import pt.mataventuras.app.ui.lesson.playLanguage
import pt.mataventuras.app.ui.parent.ParentScreen
import pt.mataventuras.app.ui.profile.NewChild
import pt.mataventuras.app.ui.profile.NewProfileScreen
import pt.mataventuras.app.ui.profile.ProfilesScreen
import pt.mataventuras.app.ui.rewards.RewardsScreen
import pt.mataventuras.app.ui.text.MASCOT_NAMES
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.play.PlayCategory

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
    LaunchedEffect(Unit) {
        nav.reload()
        container.profileTouches.collect { nav.reload() }
    }
    LaunchedEffect(prizes.closed) { if (prizes.closed > 0) memory.prizeBack() }
    MatAventurasTheme(nav.child?.ageGroup ?: AgeBand.THREE_TO_FIVE) {
        Surface(
            Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(Modifier.safeDrawingPadding().imePadding().testTag("safe-drawing")) {
                Screen(nav, container, speaker, onPrize, prizes.won, memory)
            }
            if (prizes.won) WinCard(nav.child?.favouriteMascot ?: Mascot.SPEEDY_HEDGEHOG, prizes::seen)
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
            BackHandler(onBack = nav::home)
            ParentScreen(container, child, nav::home)
        }
        at == Destination.Profiles || at == Destination.NewProfile -> Entry(nav, container, speaker)
        child == null -> Unit
        at is Destination.Lesson -> {
            val language = LocalResources.current.playLanguage()
            val state = remember(child.id, at.category) { memory.lesson(container, child, at.category, language) }
            LessonScreen(state, child, speaker, LessonActions({ onPrize(child) }, nav::home), quiet = quiet)
        }
        at == Destination.Rewards -> {
            BackHandler(onBack = nav::home)
            RewardsScreen(container, child, speaker, nav::home)
        }
        else -> {
            BackHandler { nav.go(Destination.Profiles) }
            HomeScreen(child, speaker, homeActions(nav))
        }
    }
}

private fun homeActions(nav: Navigator): HomeActions =
    HomeActions(
        onCategory = { category: PlayCategory -> nav.go(Destination.Lesson(category)) },
        onRewards = { nav.go(Destination.Rewards) },
        onParents = { nav.go(Destination.Parents) },
        onSwitch = { nav.go(Destination.Profiles) },
    )

/** The list of children, or the questions for a new one when there are none. */
@Composable
private fun Entry(
    nav: Navigator,
    container: AppContainer,
    speaker: Speaker,
) {
    val children by produceState<List<ChildProfile>?>(null) {
        container.repository.observeProfiles().collect { value = it }
    }
    val known = children ?: return
    val names = MASCOT_NAMES.mapValues { LocalResources.current.getString(it.value) }
    val create = { new: NewChild -> nav.create(new, names.getValue(new.mascot)) }
    when {
        known.isEmpty() -> NewProfileScreen(speaker, create)
        nav.at == Destination.NewProfile -> {
            val back = { nav.go(Destination.Profiles) }
            BackHandler(onBack = back)
            NewProfileScreen(speaker, create, onBack = back)
        }
        else ->
            ProfilesScreen(
                known,
                speaker,
                onPick = nav::open,
                onNew = { nav.go(Destination.NewProfile) },
                onParents = { nav.go(Destination.Parents) },
            )
    }
}
