package pt.mataventuras.data.store

/** What to do with the files found on disk. */
internal enum class StorePlan {
    /** No store yet and none before: a new install. */
    FRESH,

    /** Only the encrypted store: the normal start. */
    OPEN,

    /** Only the plaintext database: encrypt it. */
    MIGRATE,

    /** Both: a migration stopped between publishing the copy and deleting the plaintext. */
    VERIFY,

    /** No database although one existed. */
    MISSING,
    ;

    companion object {
        fun of(
            encrypted: Boolean,
            plaintext: Boolean,
            marker: Boolean,
        ): StorePlan =
            when {
                plaintext -> if (encrypted) VERIFY else MIGRATE
                encrypted -> OPEN
                marker -> MISSING
                else -> FRESH
            }
    }
}
