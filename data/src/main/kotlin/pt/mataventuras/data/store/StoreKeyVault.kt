package pt.mataventuras.data.store

import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import pt.mataventuras.data.pin.KeyHome
import pt.mataventuras.data.pin.openWith
import pt.mataventuras.data.pin.sealWith

/**
 * The database key: 32 random bytes, wrapped by a Keystore key and kept in
 * `databases/`. The passphrase is `x'<64 hex>'`, which SQLCipher takes as a raw
 * key and so skips PBKDF2 on every connection.
 */
internal class StoreKeyVault(
    private val files: StoreFiles,
    private val keys: KeyHome,
    private val random: SecureRandom = SecureRandom(),
) {
    /**
     * The stored passphrase. Never creates a key. Throws [StoreKeyLostException]
     * when it can never be read again; any other failure may pass.
     */
    fun load(): ByteArray {
        val sealed = record()
        if (!keys.exists()) lost("the Keystore alias is gone")
        val key = checkNotNull(keys.existing()) { "the Keystore did not return the key" }
        val hex =
            try {
                openWith(key, sealed)
            } catch (error: AEADBadTagException) {
                throw StoreKeyLostException("the key record does not match the Keystore key", error)
            }
        if (!HEX_KEY.matches(hex)) lost("the key record holds no key")
        return passphrase(hex)
    }

    /** For a new store, or one that will be rebuilt from the plaintext file. */
    fun loadOrCreate(): ByteArray =
        try {
            load()
        } catch (_: StoreKeyLostException) {
            create()
        }

    fun erase() {
        files.deleteKeyRecord()
        keys.delete()
    }

    private fun create(): ByteArray {
        erase()
        val bytes = ByteArray(KEY_BYTES).also(random::nextBytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        files.writeKeyRecord(sealWith(keys.create(), hex))
        val stored = load()
        check(stored.contentEquals(passphrase(hex))) { "the key did not read back" }
        return stored
    }

    private fun record(): String {
        if (!files.keyRecord.isFile) lost("no key record")
        val sealed = files.keyRecord.readText()
        if (!RECORD.matches(sealed)) lost("the key record is malformed")
        return sealed
    }

    private fun lost(reason: String): Nothing = throw StoreKeyLostException(reason)

    private fun passphrase(hex: String): ByteArray = "x'$hex'".toByteArray(Charsets.UTF_8)

    companion object {
        const val ALIAS: String = "mat_aventuras_db_aes"
        private const val KEY_BYTES: Int = 32
        private val HEX_KEY = Regex("[0-9a-f]{64}")

        // "gcm:" and whole base64 groups, long enough for a 12-byte IV and a tag.
        private val RECORD = Regex("gcm:(?:[A-Za-z0-9+/]{4}){10,}(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?")
    }
}
