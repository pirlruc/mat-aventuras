package pt.mataventuras.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.mataventuras.app.ui.navigation.NavGraph
import pt.mataventuras.app.ui.parent.ParentDashboard
import pt.mataventuras.app.ui.rewards.LeaderboardAndRewardsScreen
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.app.ui.theme.titleSpSize
import pt.mataventuras.domain.engine.PrizeHud
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.model.tokensFor
import pt.mataventuras.domain.voice.VoiceScripts

@RunWith(RobolectricTestRunner::class)
@Config(application = MatAventurasApp::class, sdk = [34])
class NavAndParentTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun accessibilityChecks() {
        compose.enableAccessibilityChecks()
    }

    @Test
    fun navGraphCreatesAProfileAndOpensALesson() {
        val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()
        kotlinx.coroutines.runBlocking { app.container.pinRepository.clear() }
        compose.setContent {
            NavGraph(container = app.container, onSpeak = {}, onReward = { _, _, _, _ -> })
        }
        app.container.publishProfile(1L)
        compose.waitForIdle()
        compose.onNodeWithText(VoiceScripts.THREE_TO_FIVE).performScrollTo().performClick()
        compose.onNodeWithText("Como te chamas?").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Como te chamas?").performTextInput("Ana")
        compose.onNodeWithText("Vamos começar!").performScrollTo().performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithText("Olá, Ana!").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("★").performScrollTo().performClick()
        compose.onNodeWithText("Voltar").performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithText("Contar com o Ouriço Veloz").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Contar com o Ouriço Veloz").performScrollTo().performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithTag("correct-answer").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(VoiceScripts.LEAVE).performClick()
        compose.onNodeWithText(VoiceScripts.CONFIRM_LEAVE).performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithText("Olá, Ana!").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(VoiceScripts.SWITCH_PROFILE).performScrollTo().performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithText("Continuar como Ana").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Continuar como Ana").performScrollTo().performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithText("Olá, Ana!").fetchSemanticsNodes().isNotEmpty()
        }
        app.container.database.clearAllTables()
        app.container.publishProfile(1L)
        compose.waitForIdle()
        compose.onNodeWithText("Contar com o Ouriço Veloz").performScrollTo().performClick()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithTag("correct-answer").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithTag("correct-answer")[0].performClick()
        compose.onNodeWithText(VoiceScripts.LEAVE).performClick()
        compose.onNodeWithText(VoiceScripts.CONFIRM_LEAVE).performClick()
    }

    @Test
    fun leaderboardRendersPortugueseCopy() {
        val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()
        compose.setContent {
            MatAventurasTheme(AgeBand.SIX_TO_EIGHT) {
                LeaderboardAndRewardsScreen(app.container, null) {}
            }
        }
        compose.onNodeWithText(VoiceScripts.LEADERBOARD).assertIsDisplayed()
    }

    @Test
    fun parentDashboardRendersPinGate() {
        val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()
        kotlinx.coroutines.runBlocking { app.container.pinRepository.clear() }
        compose.setContent {
            ParentDashboard(app.container, null, onSpeak = {}, onBack = {})
        }
        compose.waitUntil(8_000) {
            compose.onAllNodesWithTag("parent-loading").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText(VoiceScripts.PARENT_DASHBOARD).assertIsDisplayed()
        compose.onNodeWithText("Voltar").performClick()
    }

    @Test
    fun themeTokensAndMainActivity() {
        val three = tokensFor(AgeBand.THREE_TO_FIVE)
        assert(three.titleSpSize.value > three.bodySp.toFloat())
        val seven = tokensFor(AgeBand.SIX_TO_EIGHT)
        assert(seven.minButtonDp < three.minButtonDp)
        val cold = Robolectric.buildActivity(MainActivity::class.java).get()
        val stop = MainActivity::class.java.getDeclaredMethod("onStop")
        stop.isAccessible = true
        stop.invoke(cold)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        activity.onEngineResult(
            android.app.Activity.RESULT_OK,
            android.content.Intent().putExtra(pt.mataventuras.app.engine.EngineLauncher.RESULT_FINISHED, true),
        )
        activity.onEngineResult(
            android.app.Activity.RESULT_OK,
            pt.mataventuras.app.engine.EngineLauncher.restartResultIntent(
                pt.mataventuras.domain.engine.EnginePluginContract.PLUGIN_RUNNER_CLASS,
                "hero_pup",
                "Ana",
            ),
        )
        activity.onEngineResult(
            android.app.Activity.RESULT_OK,
            android.content
                .Intent()
                .putExtra(pt.mataventuras.app.engine.EngineLauncher.RESULT_RESTART, true)
                .putExtra(
                    pt.mataventuras.app.engine.EngineLauncher.EXTRA_ENGINE_CLASS,
                    "pt.mataventuras.app.MainActivity",
                ),
        )
        activity.onEngineResult(android.app.Activity.RESULT_CANCELED, null)
        activity.finish()
        activity.onEngineResult(android.app.Activity.RESULT_CANCELED, null)
        controller.pause().stop()
        controller.destroy()
        activity.onEngineResult(android.app.Activity.RESULT_OK, null)
        Robolectric.buildActivity(MainActivity::class.java).destroy()
    }

    @Test
    fun winCardCoversTheScreenUntilContinue() {
        val app = ApplicationProvider.getApplicationContext<MatAventurasApp>()
        var dismissed = false
        compose.setContent {
            NavGraph(
                container = app.container,
                onSpeak = {},
                onReward = { _, _, _, _ -> },
                celebrate = true,
                onDismissWin = { dismissed = true },
            )
        }
        compose.onNodeWithText(PrizeHud.WIN_TITLE).assertIsDisplayed()
        compose.onNodeWithText(PrizeHud.WIN_CONTINUE).performClick()
        assertTrue(dismissed)
    }
}
