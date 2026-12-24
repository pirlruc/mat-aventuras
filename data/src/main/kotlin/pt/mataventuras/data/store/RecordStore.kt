package pt.mataventuras.data.store

import android.content.Context
import android.util.Log
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pt.mataventuras.data.cipher.SqlCipherEngine
import pt.mataventuras.data.pin.KeyHome
import pt.mataventuras.data.pin.KeystoreKey

/**
 * Gatekeeper for the records database: encrypted at rest, moved once from the
 * plaintext file of older releases, and reported as [state] while that happens.
 */
class RecordStore internal constructor(
    private val encryption: Encryption?,
    private val clearLastProfile: suspend () -> Unit,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    internal class Encryption(
        val files: StoreFiles,
        keys: KeyHome,
        val engine: CipherEngine,
    ) {
        val vault = StoreKeyVault(files, keys)
        val migrator = RecordMigrator(files, vault, engine)

        // Profile id first, marker last. Repeating this after a death is safe.
        suspend fun erase(clearLastProfile: suspend () -> Unit) {
            clearLastProfile()
            files.deleteEncrypted()
            files.deletePlaintext()
            vault.erase()
            files.deleteMarker()
        }
    }

    private val lock = Mutex()
    private val current =
        MutableStateFlow<StoreState>(if (encryption == null) StoreState.Ready else StoreState.Opening)

    /** Whether child data can be shown. */
    val state: StateFlow<StoreState> = current.asStateFlow()

    /** File name to give Room. */
    val databaseName: String =
        if (encryption == null) StoreFiles.PLAINTEXT_NAME else StoreFiles.ENCRYPTED_NAME

    /** Adds the encrypted open helper and the empty-store guard. */
    fun <T : RoomDatabase> attach(builder: RoomDatabase.Builder<T>): RoomDatabase.Builder<T> {
        val active = encryption ?: return builder
        return builder
            .openHelperFactory { configuration ->
                DeferredOpenHelper(configuration) { active.engine.factory(active.migrator.prepare()) }
            }.addCallback(CreateGuard(active.files))
    }

    /**
     * Opens [database], migrating first when needed. Safe to repeat after a failure.
     * It finishes even if the caller is cancelled, so [state] never stays opening.
     */
    suspend fun open(database: RoomDatabase) {
        lock.withLock {
            val active = encryption ?: return
            if (current.value != StoreState.Ready) {
                withContext(NonCancellable + dispatcher) { openLocked(active, database) }
            }
        }
    }

    /**
     * Destroys the records and starts an empty store. The caller must have the
     * parent's explicit consent. Does nothing unless the failure is erasable.
     * The parent PIN and settings stay.
     */
    suspend fun erase(database: RoomDatabase) {
        lock.withLock {
            val active = encryption ?: return
            val failed = current.value as? StoreState.Failed ?: return
            if (!failed.failure.erasable) return
            withContext(NonCancellable + dispatcher) {
                current.value = StoreState.Opening
                runCatching {
                    database.openHelper.close()
                    active.erase(clearLastProfile)
                }.fold(
                    onSuccess = { openLocked(active, database) },
                    onFailure = ::report,
                )
            }
        }
    }

    /** Suspends until the database is open. */
    suspend fun awaitReady() {
        state.first { it == StoreState.Ready }
    }

    private fun openLocked(
        active: Encryption,
        database: RoomDatabase,
    ) {
        current.value = StoreState.Opening
        runCatching {
            database.openHelper.writableDatabase
            active.files.writeMarker()
        }.fold(
            onSuccess = { current.value = StoreState.Ready },
            onFailure = ::report,
        )
    }

    private fun report(error: Throwable) {
        if (error is CancellationException) throw error
        // The class only: an SQL message must never carry record contents into the log.
        Log.w(TAG, "records store: ${error.javaClass.name}")
        current.value = StoreState.Failed(classify(error))
    }

    /** A store that existed must never be created again as an empty one. */
    private class CreateGuard(
        private val files: StoreFiles,
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            if (files.marker.exists()) throw StoreUnreadableException("the records database is empty")
        }
    }

    /** Factories. */
    companion object {
        private const val TAG: String = "RecordStore"

        /**
         * The app's store. [encrypted] is false only under Robolectric, which has
         * neither the native library nor a Keystore.
         */
        fun create(
            context: Context,
            encrypted: Boolean,
            clearLastProfile: suspend () -> Unit,
        ): RecordStore {
            if (!encrypted) return RecordStore(null, clearLastProfile)
            val directory =
                checkNotNull(context.getDatabasePath(StoreFiles.ENCRYPTED_NAME).parentFile) {
                    "no database directory"
                }
            val encryption =
                Encryption(StoreFiles(directory), KeystoreKey(StoreKeyVault.ALIAS), SqlCipherEngine())
            return RecordStore(encryption, clearLastProfile)
        }
    }
}
