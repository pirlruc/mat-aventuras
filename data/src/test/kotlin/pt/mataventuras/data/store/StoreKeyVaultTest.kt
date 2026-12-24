package pt.mataventuras.data.store

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import androidx.test.core.app.ApplicationProvider
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.ProviderException
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pt.mataventuras.data.pin.KeystoreKey
import pt.mataventuras.data.pin.KeystorePinSealer
import pt.mataventuras.data.pin.PIN_KEY_ALIAS
import pt.mataventuras.data.pin.keySpec
import pt.mataventuras.data.pin.sealWith

/** The wrapped database key and the Keystore aliases behind it. */
@RunWith(RobolectricTestRunner::class)
class StoreKeyVaultTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val files = StoreFiles(databaseDirectory(context))
    private val keys = FakeKeys()
    private val vault = StoreKeyVault(files, keys)

    @Before
    fun install() {
        files.directory.listFiles()?.forEach { it.delete() }
        FakeAndroidKeyStore.entries.clear()
        Security.addProvider(FakeAndroidKeyStore())
    }

    @After
    fun remove() {
        Security.removeProvider("AndroidKeyStore")
    }

    @Test
    fun loadNeverCreatesAKey() {
        assertThrows(StoreKeyLostException::class.java) { vault.load() }
        assertTrue(keys.entries.isEmpty())
        assertFalse(files.keyRecord.exists())
    }

    @Test
    fun everyUnreadableRecordIsALostKey() {
        val passphrase = vault.loadOrCreate()
        assertArrayEquals(passphrase, vault.load())
        val good = files.keyRecord.readText()
        for (bad in listOf("", "plain:abc", "gcm:!!!", "gcm:AAAA", good.dropLast(1))) {
            files.keyRecord.writeText(bad)
            assertThrows(bad, StoreKeyLostException::class.java) { vault.load() }
        }
        files.keyRecord.writeText(sealWith(checkNotNull(keys.entries["db"]), "not a key"))
        assertThrows(StoreKeyLostException::class.java) { vault.load() }
        files.keyRecord.writeText(good)
        keys.entries["db"] = SecretKeySpec(ByteArray(32) { 9 }, "AES")
        assertThrows(StoreKeyLostException::class.java) { vault.load() }
        keys.entries.clear()
        assertThrows(StoreKeyLostException::class.java) { vault.load() }
    }

    @Test
    fun otherKeystoreFaultsAreNotKeyLossAndCreateNothing() {
        vault.loadOrCreate()
        val record = files.keyRecord.readText()
        keys.fault = ProviderException("keystore busy")
        assertThrows(ProviderException::class.java) { vault.loadOrCreate() }
        assertEquals(record, files.keyRecord.readText())
        val silent =
            object : pt.mataventuras.data.pin.KeyHome by FakeKeys(entries = keys.entries) {
                override fun existing(): SecretKey? = null
            }
        assertThrows(IllegalStateException::class.java) { StoreKeyVault(files, silent).loadOrCreate() }
        assertEquals(record, files.keyRecord.readText())
    }

    @Test
    fun aKeyThatDoesNotReadBackFails() {
        val forgetful =
            object : pt.mataventuras.data.pin.KeyHome by keys {
                override fun create(): SecretKey {
                    keys.create()
                    return SecretKeySpec(ByteArray(32) { 1 }, "AES")
                }
            }
        assertThrows(StoreKeyLostException::class.java) { StoreKeyVault(files, forgetful).loadOrCreate() }
    }

    @Test
    fun aRecordThatDecodesToAnotherKeyFails() {
        val swapping =
            object : StorageOps by PosixOps {
                override fun move(
                    from: java.io.File,
                    to: java.io.File,
                ) {
                    PosixOps.move(from, to)
                    to.writeText(sealWith(checkNotNull(keys.entries["db"]), "0".repeat(64)))
                }
            }
        val store = StoreFiles(files.directory, swapping)
        assertThrows(IllegalStateException::class.java) { StoreKeyVault(store, keys).loadOrCreate() }
    }

    @Test
    fun theKeystoreAliasesAreSeparateAndThePinAliasNeverChanges() {
        assertEquals("mat_aventuras_pin_aes", PIN_KEY_ALIAS)
        assertEquals("mat_aventuras_db_aes", StoreKeyVault.ALIAS)
        assertEquals(PIN_KEY_ALIAS, keySpec().keystoreAlias)
        assertEquals("open", KeystorePinSealer.open(KeystorePinSealer.seal("open")))
        val home = KeystoreKey(StoreKeyVault.ALIAS)
        assertFalse(home.exists())
        assertNull(home.existing())
        home.delete()
        val device = StoreKeyVault(files, home)
        val passphrase = device.loadOrCreate()
        assertTrue(home.exists())
        assertEquals(setOf(PIN_KEY_ALIAS, StoreKeyVault.ALIAS), FakeAndroidKeyStore.entries.keys)
        assertArrayEquals(passphrase, device.load())
        device.erase()
        assertEquals(setOf(PIN_KEY_ALIAS), FakeAndroidKeyStore.entries.keys)
        assertFalse(files.keyRecord.exists())
    }
}

/** Stands in for the device Keystore so the real [KeystoreKey] calls run. */
internal class FakeAndroidKeyStore : Provider("AndroidKeyStore", 1.0, "test keystore") {
    init {
        put("KeyStore.AndroidKeyStore", Store::class.java.name)
        put("KeyGenerator.AES", Generator::class.java.name)
    }

    class Generator : KeyGeneratorSpi() {
        private var alias = ""

        override fun engineInit(random: SecureRandom?) = Unit

        override fun engineInit(
            params: AlgorithmParameterSpec?,
            random: SecureRandom?,
        ) {
            alias = (params as KeyGenParameterSpec).keystoreAlias
        }

        override fun engineInit(
            keysize: Int,
            random: SecureRandom?,
        ) = Unit

        override fun engineGenerateKey(): SecretKey {
            val key = SecretKeySpec(ByteArray(32).also { SecureRandom().nextBytes(it) }, "AES")
            entries[alias] = key
            return key
        }
    }

    class Store : KeyStoreSpi() {
        override fun engineGetKey(
            alias: String,
            password: CharArray?,
        ): Key? = entries[alias]

        override fun engineContainsAlias(alias: String): Boolean = alias in entries

        override fun engineDeleteEntry(alias: String) {
            entries.remove(alias)
        }

        override fun engineLoad(
            stream: InputStream?,
            password: CharArray?,
        ) = Unit

        override fun engineAliases(): Enumeration<String> = Collections.enumeration(entries.keys)

        override fun engineSize(): Int = entries.size

        override fun engineIsKeyEntry(alias: String): Boolean = alias in entries

        override fun engineIsCertificateEntry(alias: String): Boolean = false

        override fun engineGetCertificate(alias: String): Certificate? = null

        override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null

        override fun engineGetCertificateAlias(cert: Certificate): String? = null

        override fun engineGetCreationDate(alias: String): Date = Date(0)

        override fun engineSetKeyEntry(
            alias: String,
            key: Key,
            password: CharArray?,
            chain: Array<out Certificate>?,
        ) = Unit

        override fun engineSetKeyEntry(
            alias: String,
            key: ByteArray,
            chain: Array<out Certificate>?,
        ) = Unit

        override fun engineSetCertificateEntry(
            alias: String,
            cert: Certificate,
        ) = Unit

        override fun engineStore(
            stream: OutputStream?,
            password: CharArray?,
        ) = Unit
    }

    companion object {
        val entries: MutableMap<String, SecretKey> = HashMap()
    }
}
