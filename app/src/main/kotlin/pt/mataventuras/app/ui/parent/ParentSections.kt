package pt.mataventuras.app.ui.parent

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pt.mataventuras.app.R
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.entitlement.FamilySettings
import pt.mataventuras.app.entitlement.LanguagePacks
import pt.mataventuras.app.entitlement.applyLanguage
import pt.mataventuras.app.ui.parts.Section
import pt.mataventuras.domain.entitlement.Entitlements
import pt.mataventuras.domain.entitlement.PremiumFeature
import pt.mataventuras.domain.entitlement.Season
import pt.mataventuras.domain.entitlement.WorldTheme
import pt.mataventuras.domain.model.ChildProfile
import pt.mataventuras.domain.progress.RewardsEngine

/** Chips of which one is chosen. */
@Composable
internal fun <T> Choices(
    options: Collection<T>,
    chosen: T,
    name: @Composable (T) -> String,
    tag: (T) -> String,
    onChoose: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == chosen,
                onClick = { onChoose(option) },
                label = { Text(name(option), style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.heightIn(min = 48.dp).testTag(tag(option)),
                leadingIcon =
                    if (option == chosen) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(20.dp)) }
                    } else {
                        null
                    },
            )
        }
    }
}

/** How long a prize lasts and how often it comes. */
@Composable
internal fun PrizeSection(
    container: AppContainer,
    child: ChildProfile,
) {
    val scope = rememberCoroutineScope()
    Section(stringResource(R.string.parent_prizes)) {
        Text(stringResource(R.string.parent_prize_time), style = MaterialTheme.typography.titleMedium)
        Choices(
            RewardsEngine.ALLOWED_PRIZE_LIMITS,
            child.pace.limitSeconds,
            { stringResource(R.string.parent_minutes, it / 60) },
            { "prize-limit-$it" },
        ) { seconds ->
            scope.launch {
                container.repository.setPrizeLimit(child.id, seconds)
                container.publishProfile(child.id)
            }
        }
        Text(stringResource(R.string.parent_prize_every), style = MaterialTheme.typography.titleMedium)
        Choices(RewardsEngine.ALLOWED_PRIZE_EVERY, child.pace.every, { "$it" }, { "prize-every-$it" }) { every ->
            scope.launch {
                container.repository.setPrizeEvery(child.id, every)
                container.publishProfile(child.id)
            }
        }
    }
}

/** The world of the prizes and the language. A locked choice is a plain note, never an offer. */
@Composable
internal fun FamilySection(
    entitlements: Entitlements,
    settings: FamilySettings,
    season: Season,
) {
    val activity = LocalActivity.current
    var theme by remember { mutableStateOf(settings.theme()) }
    var language by remember { mutableStateOf(settings.language()) }
    Section(stringResource(R.string.parent_family)) {
        if (entitlements.isUnlocked(PremiumFeature.THEMED_WORLDS)) {
            Text(stringResource(R.string.parent_world), style = MaterialTheme.typography.titleMedium)
            Choices(
                WorldTheme.entries,
                theme,
                { stringResource(WORLDS.getValue(it)) },
                { "world-${it.name.lowercase()}" },
            ) {
                settings.saveTheme(it)
                theme = it
            }
        }
        if (entitlements.isUnlocked(PremiumFeature.SEASONAL_PRIZES)) {
            Text(stringResource(R.string.parent_season, stringResource(SEASONS.getValue(season))))
        }
        if (entitlements.isUnlocked(PremiumFeature.LANGUAGE_PACKS)) {
            Text(stringResource(R.string.parent_language), style = MaterialTheme.typography.titleMedium)
            Choices(LanguagePacks.TAGS, language, { stringResource(LANGUAGES.getValue(it)) }, { "lang-$it" }) {
                language = it
                applyLanguage(activity, settings, it)
            }
        }
        if (PremiumFeature.entries.any { !entitlements.isUnlocked(it) }) Text(stringResource(R.string.family_locked))
    }
}

/** Erases one child and everything stored about them. */
@Composable
internal fun DeleteSection(
    container: AppContainer,
    child: ChildProfile,
) {
    val scope = rememberCoroutineScope()
    var asking by remember(child.id) { mutableStateOf(false) }
    Section(stringResource(R.string.parent_children)) {
        OutlinedButton(
            onClick = { asking = true },
            modifier = Modifier.heightIn(min = 48.dp).testTag("child-delete"),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Icon(painterResource(R.drawable.ic_trash), contentDescription = null, Modifier.size(24.dp))
            Text(stringResource(R.string.parent_delete, child.name), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (!asking) return
    AskFirst(
        title = stringResource(R.string.parent_delete, child.name),
        text = stringResource(R.string.parent_delete_ask, child.name),
        action = stringResource(R.string.parent_delete_yes),
        onCancel = { asking = false },
    ) {
        asking = false
        scope.launch { container.repository.deleteProfile(child.id) }
    }
}

/** Says what is about to happen and waits for a yes. */
@Composable
internal fun AskFirst(
    title: String,
    text: String,
    action: String,
    onCancel: () -> Unit,
    onYes: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = { Text(title) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { Button(onClick = onYes, modifier = Modifier.testTag("ask-yes")) { Text(action) } },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.testTag("ask-no")) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

private val WORLDS: Map<WorldTheme, Int> =
    mapOf(
        WorldTheme.MEADOW to R.string.theme_meadow,
        WorldTheme.SUNSET to R.string.theme_sunset,
        WorldTheme.SEA to R.string.theme_sea,
        WorldTheme.NIGHT to R.string.theme_night,
    )

private val SEASONS: Map<Season, Int> =
    mapOf(
        Season.WINTER to R.string.season_winter,
        Season.SPRING to R.string.season_spring,
        Season.SUMMER to R.string.season_summer,
        Season.AUTUMN to R.string.season_autumn,
    )

private val LANGUAGES: Map<String, Int> =
    mapOf(
        "pt-PT" to R.string.lang_pt,
        "en" to R.string.lang_en,
        "es" to R.string.lang_es,
        "fr" to R.string.lang_fr,
        "pt-BR" to R.string.lang_br,
    )
