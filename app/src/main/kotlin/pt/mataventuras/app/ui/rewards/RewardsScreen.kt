package pt.mataventuras.app.ui.rewards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.mataventuras.app.R
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.art.AVATAR_PICTURES
import pt.mataventuras.app.ui.art.BADGE_PICTURES
import pt.mataventuras.app.ui.art.MASCOT_PICTURES
import pt.mataventuras.app.ui.parts.PAGE_WIDTH
import pt.mataventuras.app.ui.parts.PageBar
import pt.mataventuras.app.ui.parts.SayOnce
import pt.mataventuras.app.ui.parts.Section
import pt.mataventuras.app.ui.text.AVATAR_NAMES
import pt.mataventuras.app.ui.text.BADGE_HOW
import pt.mataventuras.app.ui.text.BADGE_NAMES
import pt.mataventuras.app.ui.text.pointsText
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.model.LeaderboardEntry
import pt.mataventuras.domain.progress.AvatarCode
import pt.mataventuras.domain.progress.BadgeCode

/** One thing to win. [how] tells what is still missing. */
private class Trophy(
    val picture: Int,
    val name: String,
    val how: String,
    val owned: Boolean,
    val chosen: Boolean = false,
)

/** The shelf of badges, the avatars, and who plays here. */
@Composable
internal fun RewardsScreen(
    container: AppContainer,
    profile: ChildProfile,
    speaker: Speaker,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val awards = container.repository.awards
    val badges by remember(profile.id) { awards.observeBadges(profile.id) }.collectAsStateWithLifecycle(emptyList())
    val avatars by remember(profile.id) { awards.observeAvatars(profile.id) }.collectAsStateWithLifecycle(emptyList())
    val table by container.ranking.collectAsStateWithLifecycle(emptyList())
    val title = stringResource(R.string.home_rewards)
    SayOnce(speaker, title, profile.id)
    Box(modifier.fillMaxSize().verticalScroll(rememberScrollState()), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = PAGE_WIDTH).padding(16.dp), Arrangement.spacedBy(16.dp)) {
            PageBar(title, stringResource(R.string.back), onBack)
            Section(stringResource(R.string.rewards_badges)) {
                Shelf(
                    BadgeCode.entries.map { badge ->
                        Trophy(
                            BADGE_PICTURES.getValue(badge),
                            stringResource(BADGE_NAMES.getValue(badge)),
                            stringResource(BADGE_HOW.getValue(badge)),
                            badges.any { it.code == badge.name },
                        )
                    },
                    speaker,
                )
            }
            Section(stringResource(R.string.rewards_avatars)) {
                Shelf(
                    AvatarCode.entries.map { avatar ->
                        Trophy(
                            AVATAR_PICTURES.getValue(avatar),
                            stringResource(AVATAR_NAMES.getValue(avatar)),
                            pointsText(avatar.minPoints),
                            avatars.any { it.avatarId == avatar.name },
                            avatar.name == profile.avatarId,
                        )
                    },
                    speaker,
                ) { index ->
                    scope.launch {
                        container.repository.setAvatar(profile.id, AvatarCode.entries[index].name)
                        container.publishProfile(profile.id)
                    }
                }
            }
            Section(stringResource(R.string.rewards_friends)) { table.forEach { Friend(it) } }
        }
    }
}

/** Trophies in rows. Touching one says what it is; touching an owned one also picks it. */
@Composable
private fun Shelf(
    trophies: List<Trophy>,
    speaker: Speaker,
    onPick: (Int) -> Unit = {},
) {
    // Larger text needs a wider card, or a long word breaks in the middle.
    val narrowest = CARD_WIDTH * LocalDensity.current.fontScale
    FlowRow(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        Arrangement.spacedBy(12.dp),
    ) {
        trophies.forEachIndexed { index, trophy ->
            val state = if (trophy.owned) R.string.rewards_owned else R.string.rewards_locked
            val line = stringResource(state, trophy.name, trophy.how)
            TrophyCard(trophy, line, Modifier.weight(1f).widthIn(min = narrowest)) {
                speaker.say(line)
                if (trophy.owned) onPick(index)
            }
        }
    }
}

@Composable
private fun TrophyCard(
    trophy: Trophy,
    line: String,
    modifier: Modifier = Modifier,
    onTouch: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    Surface(
        onClick = onTouch,
        modifier =
            modifier.testTag(if (trophy.owned) "trophy-owned" else "trophy-locked").clearAndSetSemantics {
                contentDescription = line
                selected = trophy.chosen
                onClick {
                    onTouch()
                    true
                }
            },
        shape = MaterialTheme.shapes.medium,
        color = if (trophy.owned) colours.tertiaryContainer else colours.surfaceVariant,
        border = if (trophy.chosen) BorderStroke(4.dp, colours.primary) else null,
    ) {
        Column(
            Modifier.heightIn(min = 168.dp).padding(8.dp),
            Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            Image(
                painterResource(trophy.picture),
                contentDescription = null,
                Modifier.size(72.dp).alpha(if (trophy.owned) 1f else 0.45f),
                colorFilter = if (trophy.owned) null else GREY,
            )
            Text(trophy.name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
            if (!trophy.owned) {
                Text(trophy.how, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Friend(row: LeaderboardEntry) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(stringResource(R.string.rewards_rank, row.rank), style = MaterialTheme.typography.titleMedium)
        Image(painterResource(MASCOT_PICTURES.getValue(row.mascot)), contentDescription = null, Modifier.size(44.dp))
        Text(row.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(pointsText(row.points), style = MaterialTheme.typography.bodyMedium)
    }
}

private val CARD_WIDTH = 132.dp
private val GREY = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
