package pt.mataventuras.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.engine.EngineLauncher
import pt.mataventuras.app.prize.PrizeLaunch
import pt.mataventuras.app.speech.SpeechEngine
import pt.mataventuras.app.ui.lesson.RewardRecorder
import pt.mataventuras.app.ui.navigation.NavGraph
import pt.mataventuras.app.ui.navigation.PrizeResults
import pt.mataventuras.app.ui.store.StoreGate
import pt.mataventuras.domain.entitlement.FamilyGate
import pt.mataventuras.domain.model.ChildProfile

/**
 * Compose host. Reward engines launch as separate Activities.
 */
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(
            pt.mataventuras.app.entitlement.AppLanguage
                .wrap(newBase),
        )
    }

    private lateinit var speech: SpeechEngine
    private val prizes = PrizeResults()

    private val engineLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result -> onEngineResult(result.resultCode, result.data) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MatAventurasApp
        speech = SpeechEngine(this)
        setContent {
            StoreGate(app.container.store, app.container.database) {
                NavGraph(
                    container = app.container,
                    speaker = speech,
                    onPrize = { child ->
                        speech.stop()
                        engineLauncher.launch(rewardIntent(this, app.container, child))
                    },
                    prizes = prizes,
                )
            }
        }
    }

    /**
     * Applies a reward Activity result to speech and the last profile.
     * A GLES restart extra relaunches the same plugin Activity instead.
     */
    internal fun onEngineResult(
        resultCode: Int,
        data: Intent?,
    ) {
        if (isDestroyed) return
        if (isFinishing) return
        if (data?.getBooleanExtra(EngineLauncher.RESULT_RESTART, false) == true) {
            EngineLauncher.relaunchIntent(this, data)?.let { engineLauncher.launch(it) }
            return
        }
        val finished = EngineLauncher.isFinished(resultCode, finishedExtra(data))
        speech.say(getString(if (finished) R.string.prize_won_say else R.string.prize_back_say))
        prizes.close(finished)
        val app = application as MatAventurasApp
        lifecycleScope.launch(Dispatchers.IO) {
            // A result can arrive in a recreated process, before the records are open.
            app.container.store.awaitReady()
            RewardRecorder.apply(app.container, finished)
        }
    }

    override fun onStop() {
        if (::speech.isInitialized) speech.stop()
        super.onStop()
    }

    override fun onDestroy() {
        if (::speech.isInitialized) speech.release()
        super.onDestroy()
    }
}

/**
 * Reward intent for the parent theme and the device date, when those features are unlocked.
 */
internal fun rewardIntent(
    context: Context,
    container: AppContainer,
    child: ChildProfile,
): Intent {
    val today = LocalDate.now()
    val family =
        FamilyGate.extras(
            container.entitlements,
            container.family.theme(),
            today.monthValue,
            today.dayOfMonth,
        )
    return PrizeLaunch.intentForReward(
        context,
        child.ageGroup,
        child.favouriteMascot,
        child.name,
        container.rewards.prizeLimitSeconds(child.pace.limitSeconds),
        family,
        container.prizeBag.draw(child.ageGroup, family.prizeIndex),
    )
}

/** Whether the prize says it was finished. A missing intent means it was not. */
internal fun finishedExtra(data: Intent?): Boolean =
    data?.getBooleanExtra(EngineLauncher.RESULT_FINISHED, false) ?: false
