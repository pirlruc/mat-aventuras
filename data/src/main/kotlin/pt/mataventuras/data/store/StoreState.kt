package pt.mataventuras.data.store

import android.database.sqlite.SQLiteDatabaseCorruptException
import net.zetetic.database.sqlcipher.SQLiteNotADatabaseException

/**
 * Why the records store did not open. Only an [erasable] failure may offer the
 * parent an erase. Nothing is ever erased without that explicit choice.
 */
enum class StoreFailure(
    /** True when trying again cannot bring the records back. */
    val erasable: Boolean,
) {
    /** Keystore, disk, I/O, native library, or anything unknown. */
    RETRY(erasable = false),

    /** The key that opens the store is gone or no longer matches. */
    KEY_LOST(erasable = true),

    /** The store is missing, corrupt, or empty although it existed before. */
    UNREADABLE(erasable = true),
}

/** Whether the records can be used. Screens show child data only when [Ready]. */
sealed interface StoreState {
    /** Opening, moving an older database, or erasing. */
    data object Opening : StoreState

    /** The database is open. */
    data object Ready : StoreState

    /** The database did not open. */
    data class Failed(
        /** Why, and whether erasing may be offered. */
        val failure: StoreFailure,
    ) : StoreState
}

internal class StoreKeyLostException(
    reason: String,
    cause: Throwable? = null,
) : IllegalStateException(reason, cause)

internal class StoreUnreadableException(
    reason: String,
) : IllegalStateException(reason)

/** Maps an open failure, or any of its causes, to what the parent may do. Unknown is [StoreFailure.RETRY]. */
internal fun classify(error: Throwable): StoreFailure =
    generateSequence(error) { it.cause }
        .take(MAX_CAUSES)
        .firstNotNullOfOrNull(::knownFailure)
        ?: StoreFailure.RETRY

private fun knownFailure(error: Throwable): StoreFailure? =
    when (error) {
        is StoreKeyLostException -> StoreFailure.KEY_LOST
        is StoreUnreadableException,
        is SQLiteDatabaseCorruptException,
        is SQLiteNotADatabaseException,
        -> StoreFailure.UNREADABLE
        else -> null
    }

private const val MAX_CAUSES: Int = 8
