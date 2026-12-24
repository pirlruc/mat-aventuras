package pt.mataventuras.app

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pt.mataventuras.app.di.AppContainer
import pt.mataventuras.app.engine.GodotRuntime
import pt.mataventuras.app.entitlement.AppLanguage
import pt.mataventuras.app.ui.lesson.board.debugAnswerTags
import pt.mataventuras.domain.engine.EnginePluginContract

/**
 * Default-process application. Holds [AppContainer] for Compose screens.
 * Isolated processes (`:engine2d`, `:engine3d`, unused `:phoenix`) skip Room
 * so Godot/GLES heaps stay killable and never share the host database.
 */
class MatAventurasApp : Application() {
    /** The work that starts with the app: the move of an old PIN record, and the opening of the store. */
    internal val startUp = SupervisorJob()
    private val pinMigrate = CoroutineScope(startUp + Dispatchers.IO)

    lateinit var container: AppContainer
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        debugAnswerTags = debugAnswersFor(fingerprintOrEmpty(Build.FINGERPRINT), applicationInfo.flags)
        debugInstantWin = BuildConfig.DEBUG
        bindHostGraph()
    }

    /**
     * Opens Room only in the Compose process. Isolated engine processes return false.
     */
    internal fun bindHostGraph(processName: String = currentProcessName()): Boolean {
        if (!shouldOpenContainer(processName)) return false
        container = AppContainer(this)
        pinMigrate.launch { container.pinRepository.read() }
        pinMigrate.launch { container.store.open(container.database) }
        return true
    }
}

/**
 * Room stays in the Compose process only. A blank name (unreadable
 * `/proc/self/cmdline` on API 26–27) fails closed so an isolated engine
 * process never opens the host database. Any `package:suffix` name is skipped,
 * including Godot's unused `:phoenix` ProcessPhoenix process.
 */
internal fun fingerprintOrEmpty(fingerprint: String?): String = fingerprint ?: ""

internal fun debugAnswersFor(
    fingerprint: String,
    flags: Int,
): Boolean {
    val debuggable = (flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    return GodotRuntime.isRobolectricFingerprint(fingerprint) || debuggable
}

internal fun shouldOpenContainer(processName: String): Boolean {
    if (processName.isBlank()) return false
    return !EnginePluginContract.isNonDefaultProcessName(processName)
}

/**
 * Process name for this VM (`package:engine3d` in an isolated reward process).
 */
internal fun currentProcessName(name: String = resolveProcessName()): String = name

/**
 * Resolves the VM process name. [Application.getProcessName] is API 28+;
 * API 26–27 tablets read `/proc/self/cmdline` so `:engine2d` / `:engine3d`
 * still skip Room.
 */
internal fun resolveProcessName(
    sdk: Int = Build.VERSION.SDK_INT,
    api28Name: String? = null,
    procCmdline: String? = null,
): String {
    if (sdk >= Build.VERSION_CODES.P) {
        return api28Name ?: hostProcessName()
    }
    return parseProcCmdline(
        procCmdline ?: procCmdlineOrEmpty { File("/proc/self/cmdline").readText() },
    )
}

/**
 * Null-terminated cmdline from procfs, trimmed to the process name.
 */
internal fun parseProcCmdline(raw: String): String = raw.trim('\u0000', ' ', '\n', '\t', '\r')

/**
 * API 28+ process name. Guarded so lint accepts the minSdk 26 compile.
 */
internal fun hostProcessName(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Application.getProcessName()
    } else {
        parseProcCmdline(procCmdlineOrEmpty { File("/proc/self/cmdline").readText() })
    }

/**
 * Reads [block] and returns an empty string when procfs is unreadable.
 */
internal fun procCmdlineOrEmpty(block: () -> String): String =
    try {
        block()
    } catch (_: Exception) {
        ""
    }
