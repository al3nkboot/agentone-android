package com.midroid.agentone.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsDataStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fakeSecretBox = FakeSecretBox()

    private suspend fun TestScope.createRawDataStore(
        initial: (suspend (MutablePreferences) -> Unit)? = null
    ): DataStore<Preferences> {
        val file = File.createTempFile("settings-", ".preferences_pb", tempFolder.root)
        val dataStore = PreferenceDataStoreFactory.create(
            produceFile = { file },
            scope = backgroundScope
        )
        if (initial != null) {
            dataStore.edit(initial)
        }
        return dataStore
    }

    private suspend fun TestScope.createDataStore(
        initial: (suspend (MutablePreferences) -> Unit)? = null
    ): SettingsDataStore = SettingsDataStore(createRawDataStore(initial), fakeSecretBox)

    @Test
    fun save_encryptsApiKeyAndDoesNotStorePlaintext() = runTest {
        val rawDataStore = createRawDataStore()
        val dataStore = SettingsDataStore(rawDataStore, fakeSecretBox)
        val settings = Settings(apiKey = "test-api-key-12345")

        dataStore.save(settings)

        val storedPrefs = rawDataStore.data.first()
        val encryptedKey = storedPrefs[SettingsDataStore.API_KEY_ENCRYPTED]

        assertNotNull(encryptedKey)
        assertTrue(encryptedKey!!.startsWith("ENC:"))
        assertFalse(storedPrefs.contains(stringPreferencesKey("api_key")))
        assertEquals("test-api-key-12345", fakeSecretBox.decrypt(encryptedKey))
    }

    @Test
    fun read_decryptsApiKeyCorrectly() = runTest {
        val encrypted = fakeSecretBox.encrypt("my-secret-key")
        val dataStore = createDataStore {
            it[SettingsDataStore.API_KEY_ENCRYPTED] = encrypted
        }
        val settings = dataStore.settings.first()

        assertEquals("my-secret-key", settings.apiKey)
    }

    @Test
    fun migrateIfNeeded_movesOldPlaintextKeyToEncryptedAndDeletesOriginal() = runTest {
        val oldKey = stringPreferencesKey("api_key")
        val rawDataStore = createRawDataStore {
            it[oldKey] = "old-plaintext-key"
        }
        val dataStore = SettingsDataStore(rawDataStore, fakeSecretBox)

        val migrated = dataStore.migrateIfNeeded()

        assertTrue(migrated)

        val storedPrefs = rawDataStore.data.first()
        val encryptedKey = storedPrefs[SettingsDataStore.API_KEY_ENCRYPTED]
        assertNotNull(encryptedKey)
        assertTrue(encryptedKey!!.startsWith("ENC:"))
        assertEquals("old-plaintext-key", fakeSecretBox.decrypt(encryptedKey))
        assertFalse(storedPrefs.contains(oldKey))
        assertTrue(storedPrefs[SettingsDataStore.MIGRATION_DONE] == true)
    }

    @Test
    fun migrateIfNeeded_doesNotRunTwice() = runTest {
        val dataStore = createDataStore {
            it[SettingsDataStore.MIGRATION_DONE] = true
        }

        val migrated = dataStore.migrateIfNeeded()

        assertFalse(migrated)
    }

    @Test
    fun migrateIfNeeded_noOldKey_marksMigrationDone() = runTest {
        val rawDataStore = createRawDataStore()
        val dataStore = SettingsDataStore(rawDataStore, fakeSecretBox)

        val migrated = dataStore.migrateIfNeeded()

        assertFalse(migrated)
        val storedPrefs = rawDataStore.data.first()
        assertTrue(storedPrefs[SettingsDataStore.MIGRATION_DONE] == true)
    }

    @Test
    fun save_encryptionFailure_throwsAndDoesNotStorePlaintext() = runTest {
        val failingSecretBox = object : SecretBox {
            override fun encrypt(plaintext: String): String {
                throw RuntimeException("Encryption failed")
            }

            override fun decrypt(ciphertext: String): String {
                throw RuntimeException("Decryption failed")
            }
        }

        val rawDataStore = createRawDataStore()
        val failingDataStore = SettingsDataStore(rawDataStore, failingSecretBox)

        val settings = Settings(apiKey = "should-not-be-stored")

        try {
            failingDataStore.save(settings)
            assertTrue("Expected EncryptionException", false)
        } catch (e: EncryptionException) {
            assertEquals("Failed to encrypt API key", e.message)
        }

        val storedPrefs = rawDataStore.data.first()
        assertFalse(storedPrefs.contains(SettingsDataStore.API_KEY_ENCRYPTED))
        assertFalse(storedPrefs.contains(stringPreferencesKey("api_key")))
    }

    @Test
    fun migrate_unavailableSecretBox_throwsAndDoesNotStorePlaintextElsewhere() = runTest {
        val oldKey = stringPreferencesKey("api_key")
        val rawDataStore = createRawDataStore {
            it[oldKey] = "legacy-plaintext-key"
        }
        val dataStore = SettingsDataStore(rawDataStore, UnavailableSecretBox)

        var thrown: EncryptionException? = null
        try {
            dataStore.migrateIfNeeded()
        } catch (e: EncryptionException) {
            thrown = e
        }
        assertNotNull("Expected EncryptionException", thrown)

        val storedPrefs = rawDataStore.data.first()
        assertFalse(storedPrefs.contains(SettingsDataStore.API_KEY_ENCRYPTED))
        assertFalse(storedPrefs[SettingsDataStore.MIGRATION_DONE] == true)
        assertEquals("legacy-plaintext-key", storedPrefs[oldKey])
        val otherValues = storedPrefs.asMap()
            .filterKeys { it != oldKey }
            .values
            .map { it.toString() }
        assertTrue(otherValues.none { it.contains("legacy-plaintext-key") })
    }

    @Test
    fun migrate_encryptionFailure_throwsAndDoesNotStorePlaintext() = runTest {
        val failingSecretBox = object : SecretBox {
            override fun encrypt(plaintext: String): String {
                throw RuntimeException("Encryption failed")
            }

            override fun decrypt(ciphertext: String): String {
                throw RuntimeException("Decryption failed")
            }
        }

        val rawDataStore = createRawDataStore {
            it[stringPreferencesKey("api_key")] = "old-key"
        }
        val failingDataStore = SettingsDataStore(rawDataStore, failingSecretBox)

        try {
            failingDataStore.migrateIfNeeded()
            assertTrue("Expected EncryptionException", false)
        } catch (e: EncryptionException) {
            assertEquals("Failed to encrypt API key during migration", e.message)
        }

        val storedPrefs = rawDataStore.data.first()
        assertFalse(storedPrefs.contains(SettingsDataStore.API_KEY_ENCRYPTED))
        assertTrue(storedPrefs.contains(stringPreferencesKey("api_key")))
        assertEquals("old-key", storedPrefs[stringPreferencesKey("api_key")])
    }

    @Test
    fun save_emptyApiKey_removesEncryptedKey() = runTest {
        val rawDataStore = createRawDataStore {
            it[SettingsDataStore.API_KEY_ENCRYPTED] = fakeSecretBox.encrypt("old-key")
        }
        val dataStore = SettingsDataStore(rawDataStore, fakeSecretBox)
        val settings = Settings(apiKey = "")

        dataStore.save(settings)

        val storedPrefs = rawDataStore.data.first()
        assertFalse(storedPrefs.contains(SettingsDataStore.API_KEY_ENCRYPTED))
    }

    @Test
    fun read_corruptedCiphertext_returnsEmptyKey() = runTest {
        val dataStore = createDataStore {
            it[SettingsDataStore.API_KEY_ENCRYPTED] = "invalid-base64!@#"
        }
        val settings = dataStore.settings.first()

        assertEquals("", settings.apiKey)
    }
}
