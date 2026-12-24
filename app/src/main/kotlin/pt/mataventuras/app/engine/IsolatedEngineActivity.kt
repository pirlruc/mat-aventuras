package pt.mataventuras.app.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import pt.mataventuras.app.prize.PrizeLimit
import pt.mataventuras.domain.engine.EnginePluginContract
import pt.mataventuras.domain.model.ChildName
import pt.mataventuras.domain.model.Mascot

/**
 * Base Activity for native rewards and the Godot plugin host.
 *
 * Subclasses must not open Room or request INTERNET. 3D (and any plugin)
 * should run in an isolated process so `finish()` kills the engine heap.
 * Extends [FragmentActivity] so a Godot fragment can attach on device
 * without sharing the Compose process.
 */
abstract class IsolatedEngineActivity : FragmentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(
            pt.mataventuras.app.entitlement.AppLanguage
                .wrap(newBase),
        )
    }

    private val rewardLock = Any()

    private companion object {
        const val MASCOT_EXTRA_MAX: Int = 32
    }

    @Volatile
    private var rewardSettled: Boolean = false

    /** GLES restart already requested by this Activity, not by the process. */
    internal var godotRestarted: Boolean = false

    override fun onDestroy() {
        EngineAttachRetries.cancel(this)
        PrizeBoot.cancel(this)
        PrizeLimit.cancel(this)
        PrizeIntro.release(this)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        PrizeLimit.resume(this)
        PrizeIntro.attach(
            this,
            sceneCode(),
            onPlay = { PrizeLimit.arm(this) },
            onDebugWin = { completeReward(true) },
        )
        PrizeExit.attach(this, GodotRuntime.shouldEmbed()) { completeReward(false) }
    }

    /**
     * True after [completeReward] has already delivered a result.
     */
    internal fun isRewardSettled(): Boolean = rewardSettled

    /**
     * Mascot extra, or empty when the host omitted it.
     */
    internal fun mascotCode(): String {
        val extra = intent.getStringExtra(EnginePluginContract.EXTRA_MASCOT)
        return extra.orEmpty().take(MASCOT_EXTRA_MAX)
    }

    /**
     * Child display name extra, capped and stripped of control characters.
     * A missing extra stays empty so tests can tell it apart from a real name.
     */
    internal fun childName(): String {
        val raw = intent.getStringExtra(EnginePluginContract.EXTRA_NAME).orEmpty()
        if (raw.isBlank()) return ""
        return ChildName.sanitize(raw)
    }

    /**
     * Reward scene extra, or empty when the host omitted it.
     */
    internal fun sceneCode(): String = intent.getStringExtra(EnginePluginContract.EXTRA_SCENE).orEmpty()

    /**
     * Age-band extra. Empty when the host omitted it.
     */
    internal fun ageCode(): String = intent.getStringExtra(EnginePluginContract.EXTRA_AGE).orEmpty()

    /**
     * Resolves the mascot for tinting; unknown codes fall back to the hedgehog.
     */
    internal fun launchMascot(): Mascot = Mascot.fromCode(mascotCode())

    /**
     * Extras snapshot for tests and plugin hosts that need both fields.
     */
    internal fun extrasSnapshot(): Pair<String, String> = mascotCode() to childName()

    /**
     * True when the Compose host already relaunched this Activity after GLES setup.
     */
    internal fun isGodotRelaunch(): Boolean = intent.getBooleanExtra(EngineLauncher.EXTRA_GODOT_RELAUNCH, false)

    /**
     * Returns [EnginePluginContract.RESULT_FINISHED] and finishes this process's Activity.
     * A second call, or a call after destroy, is ignored so back-press cannot
     * cancel a just-finished reward.
     */
    internal fun completeReward(ok: Boolean): Boolean {
        val code = if (ok) RESULT_OK else RESULT_CANCELED
        return settleResult(code, Intent().putExtra(EnginePluginContract.RESULT_FINISHED, ok))
    }

    /**
     * Asks the Compose host to relaunch this plugin Activity in a fresh isolated
     * process. Preserves `StartActivityForResult` so a GLES restart cannot drop
     * the reward contract or reincarnate the host.
     */
    internal fun requestEngineRestart(): Boolean =
        settleResult(
            RESULT_OK,
            EngineLauncher
                .restartResultIntent(
                    javaClass.name,
                    mascotCode(),
                    childName(),
                    sceneCode(),
                    ageCode(),
                    intent.getStringExtra(EnginePluginContract.EXTRA_PRIZE_LIMIT).orEmpty(),
                ).also { EngineExtras.copyFamily(intent, it) },
        )

    /**
     * Delivers [result] once. Later [completeReward] / [requestEngineRestart] calls no-op.
     */
    private fun settleResult(
        code: Int,
        result: Intent,
    ): Boolean {
        if (!claimRewardResult()) return false
        setResult(code, result)
        finish()
        return true
    }

    private fun claimRewardResult(): Boolean =
        synchronized(rewardLock) {
            val blocked = rewardSettled || isDestroyed || isFinishing
            if (!blocked) rewardSettled = true
            !blocked
        }

    /**
     * [completeReward] posted to the UI thread (Godot callbacks arrive on the render thread).
     */
    internal fun completeRewardOnUi(ok: Boolean) {
        if (isDestroyed) return
        runOnUiThread { completeReward(ok) }
    }
}
