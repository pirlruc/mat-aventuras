package pt.mataventuras.app.prize

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlin.random.Random
import pt.mataventuras.app.engine.EngineLauncher
import pt.mataventuras.app.speech.SpeechEngine
import pt.mataventuras.app.ui.theme.MatAventurasTheme
import pt.mataventuras.domain.engine.EnginePluginContract
import pt.mataventuras.domain.model.AgeBand
import pt.mataventuras.domain.prize.ComposePrize
import pt.mataventuras.domain.prize.PrizePhase
import pt.mataventuras.domain.prize.PrizeSession

/**
 * Compose reward. It hosts one of the eight games and gives its result back.
 */
class ComposePrizeActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(
            pt.mataventuras.app.entitlement.AppLanguage
                .wrap(newBase),
        )
    }

    override fun onDestroy() {
        PrizeLimit.cancel(this)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val deadline = intent.getLongExtra(PrizeLimit.EXTRA_DEADLINE, 0L)
        if (deadline > 0L) outState.putLong(PrizeLimit.EXTRA_DEADLINE, deadline)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val restored = savedInstanceState?.getLong(PrizeLimit.EXTRA_DEADLINE, 0L) ?: 0L
        if (restored > 0L) intent.putExtra(PrizeLimit.EXTRA_DEADLINE, restored)
        val prize = prizeFrom(intent.getStringExtra(EXTRA))
        val session = keptSession(prize)
        if (session.state.value.phase != PrizePhase.WON) PrizeLimit.resume(this)
        enableEdgeToEdge()
        setContent {
            MatAventurasTheme(ageFor(prize)) {
                val speech = remember { SpeechEngine(this) }
                DisposableEffect(speech) { onDispose { speech.release() } }
                PrizeScreen(session, remember(speech) { callbacks(speech) })
            }
        }
    }

    /** The game that was running before the screen turned, or a new one. */
    private fun keptSession(prize: ComposePrize): PrizeSession {
        val random = if (intent.hasExtra(SEED)) Random(intent.getLongExtra(SEED, 1L)) else Random.Default
        val factory =
            viewModelFactory {
                initializer { PrizeViewModel(PrizeSession(prize, random, calmGame(this@ComposePrizeActivity))) }
            }
        return ViewModelProvider(this, factory)[PrizeViewModel::class.java].session
    }

    /**
     * The parent's limit starts with the play and stops with the win, so a child who won
     * can look at the stars and still keeps the prize.
     */
    private fun callbacks(speech: SpeechEngine): PrizeCallbacks =
        PrizeCallbacks(
            speak = {
                speech.stop()
                speech.speak(it)
            },
            onPlay = { PrizeLimit.arm(this) },
            onWon = {
                PrizeLimit.cancel(this)
                setResult(RESULT_OK, Intent().putExtra(EngineLauncher.RESULT_FINISHED, true))
            },
            onExit = {
                setResult(RESULT_CANCELED)
                finish()
            },
            onFinished = { finish() },
        )

    companion object {
        const val EXTRA: String = "compose_prize"
        const val SEED: String = "compose_seed"

        /**
         * Intent for [prize]. [seed] keeps a test board stable.
         */
        fun intent(
            context: Context,
            prize: ComposePrize,
            seed: Long? = null,
            limitSeconds: Int = 0,
        ): Intent {
            val intent =
                Intent(context, ComposePrizeActivity::class.java)
                    .putExtra(EXTRA, prize.name)
            if (seed != null) intent.putExtra(SEED, seed)
            if (limitSeconds > 0) {
                intent.putExtra(EnginePluginContract.EXTRA_PRIZE_LIMIT, limitSeconds.toString())
            }
            return intent
        }
    }
}

/**
 * Unknown extras stay on the balloon prize.
 */
internal fun prizeFrom(extra: String?): ComposePrize {
    val match = ComposePrize.entries.firstOrNull { it.name == extra }
    return match ?: ComposePrize.BALLOONS
}

/**
 * Theme band for [prize].
 */
internal fun ageFor(prize: ComposePrize): AgeBand =
    when (prize) {
        ComposePrize.BALLOONS, ComposePrize.FISHING, ComposePrize.COLOURING, ComposePrize.BUBBLES ->
            AgeBand.THREE_TO_FIVE
        ComposePrize.SNAKE, ComposePrize.BREAKOUT, ComposePrize.TOWER, ComposePrize.RUNNER ->
            AgeBand.SIX_TO_EIGHT
    }
