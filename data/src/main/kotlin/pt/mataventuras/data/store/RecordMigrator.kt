package pt.mataventuras.data.store

/**
 * Brings the files to the one state Room may open, and returns the key. While the
 * plaintext main file exists, Room has never opened the encrypted one, so the
 * encrypted copy may always be rebuilt from it. Every step can be repeated after
 * the process dies.
 */
internal class RecordMigrator(
    private val files: StoreFiles,
    private val vault: StoreKeyVault,
    private val engine: CipherEngine,
) {
    fun prepare(): ByteArray {
        files.prepareDirectory()
        files.discardTemporary()
        val plan = StorePlan.of(files.encrypted.exists(), files.plaintext.exists(), files.marker.exists())
        return when (plan) {
            StorePlan.FRESH -> vault.loadOrCreate()
            StorePlan.OPEN -> vault.load()
            StorePlan.MIGRATE -> migrate(vault.loadOrCreate())
            StorePlan.VERIFY -> verify(vault.loadOrCreate())
            StorePlan.MISSING -> throw StoreUnreadableException("the records database is gone")
        }
    }

    private fun verify(key: ByteArray): ByteArray =
        if (engine.matches(files.plaintext, files.encrypted, key)) finish(key) else migrate(key)

    // An older encrypted file stays in place until the new copy is renamed over it.
    private fun migrate(key: ByteArray): ByteArray {
        if (!engine.export(files.plaintext, files.temporary, key)) {
            files.deletePlaintext()
            return prepare()
        }
        check(engine.matches(files.plaintext, files.temporary, key)) { "the encrypted copy differs" }
        files.publishTemporary()
        return finish(key)
    }

    // The marker is durable before the plaintext goes, so a lost store never looks like a new install.
    private fun finish(key: ByteArray): ByteArray {
        files.writeMarker()
        files.deletePlaintext()
        return key
    }
}
