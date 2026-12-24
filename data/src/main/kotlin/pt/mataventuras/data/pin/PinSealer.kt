package pt.mataventuras.data.pin

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Seals the PIN record. Production uses a Keystore AES-GCM key. Robolectric
 * tests opt into [PlainPinSealer].
 */
internal interface PinSealer {
    fun seal(plain: String): String

    fun open(sealed: String): String
}

internal object PlainPinSealer : PinSealer {
    override fun seal(plain: String): String = "plain:$plain"

    override fun open(sealed: String): String {
        check(sealed.startsWith("plain:")) { "corrupt PIN record" }
        return sealed.removePrefix("plain:")
    }
}

/**
 * One AES-GCM key in the Android Keystore, named by [alias]. No user
 * authentication is required, so a lock-screen change keeps the key.
 */
internal interface KeyHome {
    fun exists(): Boolean

    /** The stored key, or null when the Keystore cannot hand it out. */
    fun existing(): SecretKey?

    fun create(): SecretKey

    fun delete()
}

internal class KeystoreKey(
    private val alias: String,
) : KeyHome {
    override fun exists(): Boolean = store().containsAlias(alias)

    override fun existing(): SecretKey? = store().getKey(alias, null) as? SecretKey

    override fun create(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(keySpec(alias))
        return generator.generateKey()
    }

    override fun delete() {
        val store = store()
        if (store.containsAlias(alias)) store.deleteEntry(alias)
    }

    private fun store(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
}

/**
 * AES-GCM under an Android Keystore key that never leaves the device.
 */
internal object KeystorePinSealer : PinSealer {
    private val home: KeyHome = KeystoreKey(PIN_KEY_ALIAS)

    override fun seal(plain: String): String = sealWith(key(), plain)

    override fun open(sealed: String): String = openWith(key(), sealed)

    /**
     * Creates the Keystore key when it is missing. Throws when the device
     * has no Android Keystore, which is the fail-closed path.
     */
    fun ensureKey() {
        key()
    }

    private fun key(): SecretKey = secretKey(home.existing(), home::create)
}

internal fun sealWith(
    key: SecretKey,
    plain: String,
): String {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key)
    val iv = cipher.iv
    val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
    val packed = ByteArray(iv.size + body.size)
    iv.copyInto(packed)
    body.copyInto(packed, destinationOffset = iv.size)
    return "gcm:" + Base64.encodeToString(packed, Base64.NO_WRAP)
}

internal fun openWith(
    key: SecretKey,
    sealed: String,
): String {
    check(sealed.startsWith("gcm:")) { "corrupt PIN record" }
    val packed = Base64.decode(sealed.removePrefix("gcm:"), Base64.NO_WRAP)
    check(packed.size > 12) { "corrupt PIN record" }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(
        Cipher.DECRYPT_MODE,
        key,
        GCMParameterSpec(128, packed, 0, 12),
    )
    return cipher.doFinal(packed, 12, packed.size - 12).toString(Charsets.UTF_8)
}

internal fun secretKey(
    existing: SecretKey?,
    generate: () -> SecretKey,
): SecretKey = existing ?: generate()

internal fun keySpec(alias: String = PIN_KEY_ALIAS): KeyGenParameterSpec =
    KeyGenParameterSpec
        .Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()

/** Never rename: the parent PIN record is sealed under this alias. */
internal const val PIN_KEY_ALIAS: String = "mat_aventuras_pin_aes"

private const val KEYSTORE: String = "AndroidKeyStore"
