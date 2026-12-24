package pt.mataventuras.app.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.mataventuras.app.R
import pt.mataventuras.app.speech.Speaker
import pt.mataventuras.app.ui.art.AVATAR_PICTURES
import pt.mataventuras.app.ui.art.MASCOT_PICTURES
import pt.mataventuras.app.ui.parts.PAGE_WIDTH
import pt.mataventuras.app.ui.parts.PageBar
import pt.mataventuras.app.ui.parts.RoundButton
import pt.mataventuras.app.ui.parts.SayOnce
import pt.mataventuras.app.ui.parts.WideButton
import pt.mataventuras.app.ui.text.MASCOT_NAMES
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.ChildName
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.model.Mascot
import pt.mataventuras.domain.progress.AvatarCode

/** Every child on this device, and a way to add one. */
@Composable
internal fun ProfilesScreen(
    children: List<ChildProfile>,
    speaker: Speaker,
    onPick: (ChildProfile) -> Unit,
    onNew: () -> Unit,
    onParents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.profiles_title)
    SayOnce(speaker, title, child = 0)
    Page(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            RoundButton(
                R.drawable.ic_parents,
                stringResource(R.string.home_parents),
                onParents,
                Modifier.testTag("parent-open"),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            children.forEach { child ->
                val avatar = AvatarCode.entries.firstOrNull { it.name == child.avatarId } ?: AvatarCode.STARTER
                ChildCard(child.name, "profile-card", { onPick(child) }) {
                    // The friend tells two children with the same avatar apart.
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Image(painterResource(AVATAR_PICTURES.getValue(avatar)), null, Modifier.size(88.dp))
                        Image(
                            painterResource(MASCOT_PICTURES.getValue(child.favouriteMascot)),
                            contentDescription = null,
                            Modifier.offset(12.dp, 6.dp).size(44.dp),
                        )
                    }
                }
            }
            ChildCard(stringResource(R.string.profiles_add), "profile-new", onNew) {
                Icon(
                    painterResource(R.drawable.ic_plus),
                    contentDescription = null,
                    Modifier.size(88.dp).padding(16.dp),
                    MaterialTheme.colorScheme.primary,
                )
            }
        }
        Privacy()
    }
}

@Composable
private fun ChildCard(
    name: String,
    tag: String,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.testTag(tag).size(width = 156.dp, height = 176.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
    ) {
        Column(
            Modifier.padding(12.dp),
            Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            picture()
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Asks for the age, a name, and a friend, one after another. */
@Composable
internal fun NewProfileScreen(
    speaker: Speaker,
    onStart: (NewChild) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    var age by rememberSaveable { mutableStateOf<AgeBand?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var mascot by rememberSaveable { mutableStateOf(Mascot.SPEEDY_HEDGEHOG) }
    val title = stringResource(R.string.new_title)
    SayOnce(speaker, title, child = 0)
    Page(modifier) {
        if (onBack == null) {
            Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        } else {
            PageBar(title, stringResource(R.string.back), onBack)
        }
        Row(Modifier.selectableGroup(), Arrangement.spacedBy(14.dp)) {
            AgeBand.entries.forEach { band -> AgeCard(band, age) { age = it } }
        }
        val chosen = age
        if (chosen != null) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(ChildName.MAX_LENGTH) },
                modifier = Modifier.fillMaxWidth().testTag("child-name"),
                textStyle = MaterialTheme.typography.titleLarge,
                label = { Text(stringResource(R.string.new_name)) },
                supportingText = { Text(stringResource(R.string.new_name_hint)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            val friend = stringResource(MASCOT_NAMES.getValue(mascot))
            FriendPicker(mascot, speaker) { mascot = it }
            WideButton(
                stringResource(R.string.new_start),
                { onStart(NewChild(name, chosen, mascot, friend)) },
                Modifier.testTag("profile-start"),
            )
        }
        Privacy()
    }
}

@Composable
private fun RowScope.AgeCard(
    band: AgeBand,
    chosen: AgeBand?,
    onChoose: (AgeBand) -> Unit,
) {
    val young = band == AgeBand.THREE_TO_FIVE
    val picture = if (young) Mascot.PINK_PIGLET else Mascot.SPEEDY_HEDGEHOG
    val picked = band == chosen
    val colours = MaterialTheme.colorScheme
    Surface(
        modifier =
            Modifier
                .weight(1f)
                .selectable(picked, role = Role.RadioButton) { onChoose(band) }
                .testTag(if (young) "age-young" else "age-older"),
        shape = MaterialTheme.shapes.large,
        color = if (picked) colours.primaryContainer else colours.surface,
        border = BorderStroke(if (picked) 4.dp else 2.dp, if (picked) colours.primary else colours.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Image(painterResource(MASCOT_PICTURES.getValue(picture)), contentDescription = null, Modifier.size(84.dp))
            Text(
                stringResource(if (young) R.string.age_young else R.string.age_older),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FriendPicker(
    chosen: Mascot,
    speaker: Speaker,
    onChoose: (Mascot) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.new_friend), style = MaterialTheme.typography.titleLarge)
        FlowRow(
            Modifier.selectableGroup(),
            Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            Arrangement.spacedBy(10.dp),
        ) {
            Mascot.entries.forEach { friend ->
                val name = stringResource(MASCOT_NAMES.getValue(friend))
                val picked = friend == chosen
                val colours = MaterialTheme.colorScheme
                Surface(
                    modifier =
                        Modifier
                            .size(80.dp)
                            .selectable(picked, role = Role.RadioButton) {
                                speaker.say(name)
                                onChoose(friend)
                            }.semantics { contentDescription = name },
                    shape = CircleShape,
                    color = if (picked) colours.primaryContainer else colours.surface,
                    border =
                        BorderStroke(
                            if (picked) 4.dp else 2.dp,
                            if (picked) colours.primary else colours.outlineVariant,
                        ),
                ) {
                    Image(painterResource(MASCOT_PICTURES.getValue(friend)), null, Modifier.padding(10.dp))
                }
            }
        }
    }
}

@Composable
private fun Privacy() {
    Text(
        stringResource(R.string.privacy),
        Modifier.padding(vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** A centred page that scrolls. */
@Composable
private fun Page(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().verticalScroll(rememberScrollState()), Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = PAGE_WIDTH)
                .fillMaxWidth()
                .heightIn(min = 200.dp)
                .padding(16.dp),
            Arrangement.spacedBy(16.dp),
            Alignment.CenterHorizontally,
            content,
        )
    }
}
