package pt.mataventuras.app.ui.rewards

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.mataventuras.app.MatAventurasApp
import pt.mataventuras.app.ui.SpokenLines
import pt.mataventuras.app.ui.child
import pt.mataventuras.app.ui.container
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.progress.AvatarCode
import pt.mataventuras.domain.progress.BadgeCode

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34], qualifiers = "pt-rPT-w411dp-h891dp-xhdpi")
class RewardsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val spoken = SpokenLines()
    private val container = container()

    @After
    fun clear() = container.database.clearAllTables()

    private fun count(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size

    @Test
    fun anOwnedAvatarIsPickedAndALockedOneSaysHowToGetIt() {
        val child = child()
        runBlocking {
            container.repository.awards.unlockAvatar(child.id, AvatarCode.RUNNER.name)
            container.repository.awards.unlockBadge(child.id, BadgeCode.FIRST_STEPS.name)
        }
        compose.setContent {
            MatAventurasTheme(AgeBand.THREE_TO_FIVE) { RewardsScreen(container, child, spoken, {}) }
        }
        compose.waitUntil(10_000) { count("trophy-owned") == 3 }
        assertEquals(AvatarCode.entries.size + BadgeCode.entries.size - 3, count("trophy-locked"))
        compose.onAllNodesWithTag("trophy-owned")[1].assertIsSelected()
        compose.onAllNodesWithTag("trophy-owned")[2].performScrollTo().performClick()
        val avatar = { runBlocking { container.repository.getProfile(child.id)?.avatarId } }
        compose.waitUntil(10_000) { avatar() == AvatarCode.RUNNER.name }
        compose
            .onAllNodesWithTag("trophy-locked")
            .onFirst()
            .performScrollTo()
            .performClick()
        assertEquals("Prémios", spoken.lines.first())
        assertEquals(3, spoken.lines.toSet().size)
        assertEquals(AvatarCode.RUNNER.name, avatar())
    }
}
