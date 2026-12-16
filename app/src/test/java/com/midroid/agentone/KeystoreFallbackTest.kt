package com.midroid.agentone

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.midroid.agentone.data.EncryptionException
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.SettingsDataStore
import com.midroid.agentone.data.UnavailableSecretBox
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class KeystoreFallbackTest {

    private fun store(
        data: Flow<Preferences>,
        update: suspend (Preferences) -> Preferences = { emptyPreferences() }
    ) = object : DataStore<Preferences> {
        override val data: Flow<Preferences> = data
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences) =
            update(transform(emptyPreferences()))
    }

    @Test
    fun `unavailable keystore cannot save a key but never crashes reading`() {
        assertThrows(EncryptionException::class.java) {
            UnavailableSecretBox.encrypt("secret")
        }
        assertEquals("", UnavailableSecretBox.decrypt("anything"))
    }

    @Test
    fun `unreadable settings fall back to defaults and report error`() = runBlocking {
        var reported = false
        val settings = SettingsDataStore(
            store(flow { throw IOException("corrupted") }),
            UnavailableSecretBox
        ) { reported = true }
        assertEquals(Settings(), settings.settings.first())
        assertTrue(reported)
    }

    @Test
    fun `saving with unavailable keystore fails as encryption error, not crash`() {
        val settings = SettingsDataStore(store(flowOf(emptyPreferences())), UnavailableSecretBox)
        assertThrows(EncryptionException::class.java) {
            runBlocking { settings.save(Settings(apiKey = "secret")) }
        }
    }
}
