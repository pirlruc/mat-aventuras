package pt.mataventuras.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.mataventuras.app.R
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.art.AVATAR_PICTURES
import pt.mataventuras.app.ui.art.CATEGORY_PICTURES
import pt.mataventuras.app.ui.lesson.PrizePath
import pt.mataventuras.app.ui.parts.RoundButton
import pt.mataventuras.app.ui.text.CATEGORY_NAMES
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.play.PlayCategory
import pt.mataventuras.domain.progress.AvatarCode

/** Five pictures to choose from. Every name is read aloud, since many children here cannot read. */
@Composable
internal fun HomeScreen(
    profile: ChildProfile,
    speaker: Speaker,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val hello = stringResource(R.string.home_hello, profile.name)
    val ask = stringResource(R.string.home_ask)
    LaunchedEffect(profile.id) { speaker.say("$hello $ask") }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val tiles = tileHeight(maxHeight, if (wide) 2 else 3)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            HomeBar(profile, hello, actions)
            PrizePath(profile.pace.completed, profile.pace.every)
            Text(ask, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            PlayCategory.forAge(profile.ageGroup).chunked(if (wide) 3 else 2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { category ->
                        val name = stringResource(CATEGORY_NAMES.getValue(category))
                        CategoryTile(category, name, Modifier.weight(1f).heightIn(min = tiles)) {
                            speaker.say(name)
                            actions.onCategory(category)
                        }
                    }
                }
            }
            HomeLinks(speaker, actions)
        }
    }
}

/** Height that lets [rows] of tiles and the rest of the page fit one screen. */
internal fun tileHeight(
    screen: Dp,
    rows: Int,
): Dp = ((screen - 300.dp) / rows).coerceAtLeast(120.dp)

@Composable
private fun HomeBar(
    profile: ChildProfile,
    hello: String,
    actions: HomeActions,
) {
    val avatar = AvatarCode.entries.firstOrNull { it.name == profile.avatarId } ?: AvatarCode.STARTER
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Image(painterResource(AVATAR_PICTURES.getValue(avatar)), contentDescription = null, Modifier.size(64.dp))
        Column(Modifier.weight(1f)) {
            Text(
                hello,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_star),
                    null,
                    Modifier.size(22.dp),
                    MaterialTheme.colorScheme.tertiary,
                )
                Text(
                    stringResource(R.string.profiles_points, profile.points),
                    Modifier.padding(start = 6.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
        RoundButton(
            R.drawable.ic_switch,
            stringResource(R.string.home_switch),
            actions.onSwitch,
            Modifier.testTag("switch-profile"),
        )
    }
}

@Composable
private fun CategoryTile(
    category: PlayCategory,
    name: String,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val fills = listOf(colours.primaryContainer, colours.tertiaryContainer, colours.secondaryContainer)
    Surface(
        onClick = onOpen,
        modifier = modifier.semantics { role = Role.Button }.testTag("category-${category.name.lowercase()}"),
        shape = MaterialTheme.shapes.large,
        color = fills[category.ordinal % fills.size],
        contentColor = colours.onSurface,
        shadowElevation = 3.dp,
    ) {
        Column(
            Modifier.padding(10.dp),
            Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            Image(
                painterResource(CATEGORY_PICTURES.getValue(category)),
                contentDescription = null,
                Modifier.size(76.dp),
            )
            Text(name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun HomeLinks(
    speaker: Speaker,
    actions: HomeActions,
) {
    val rewards = stringResource(R.string.home_rewards)
    val parents = stringResource(R.string.home_parents)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        LinkButton(R.drawable.ic_rewards, rewards, Modifier.weight(1f).testTag("rewards-open")) {
            speaker.say(rewards)
            actions.onRewards()
        }
        LinkButton(R.drawable.ic_parents, parents, Modifier.weight(1f).testTag("parent-open")) { actions.onParents() }
    }
}

@Composable
private fun LinkButton(
    icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FilledTonalButton(onClick, modifier.heightIn(min = 56.dp)) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(26.dp))
        Text(
            text,
            Modifier.padding(start = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(10.sp, MaterialTheme.typography.labelLarge.fontSize, 1.sp),
        )
    }
}
