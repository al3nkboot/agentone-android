package com.midroid.agentone

import android.os.Looper
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.midroid.agentone.data.EncryptionException
import com.midroid.agentone.data.SecretBox
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainViewModelErrorTest {

    private class FailingSecretBox : SecretBox {
        val attempted = AtomicBoolean(false)
        override fun encrypt(plaintext: String): String {
            attempted.set(true)
            throw EncryptionException("simulated encryption failure")
        }

        override fun decrypt(ciphertext: String): String = ""
    }

    private fun app(): AgentOneApplication = RuntimeEnvironment.getApplication() as AgentOneApplication

    private fun installSecretBox(app: AgentOneApplication, box: SecretBox, available: Boolean) {
        val delegateField = AgentOneApplication::class.java.getDeclaredField("secretBox\$delegate")
        delegateField.isAccessible = true
        val lazy = delegateField.get(app)
        val valueField = lazy.javaClass.getDeclaredField("_value")
        valueField.isAccessible = true
        valueField.set(lazy, box)

        val availableField = AgentOneApplication::class.java.getDeclaredField("secretBoxAvailable")
        availableField.isAccessible = true
        availableField.setBoolean(app, available)
    }

    private fun seedLegacyKey(app: AgentOneApplication) = runBlocking {
        app.settingsDataStore.edit { prefs ->
            prefs.clear()
            prefs[stringPreferencesKey("api_key")] = "legacy-plaintext-key"
        }
    }

    private fun awaitMigrationAttemptAndSettle(box: FailingSecretBox) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!box.attempted.get() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue("Migration did not attempt to encrypt the legacy key", box.attempted.get())

        // Let the migration coroutine resume on the main looper and handle the failure.
        val settleUntil = System.currentTimeMillis() + 300
        while (System.currentTimeMillis() < settleUntil) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `legacy key with unavailable keystore reports keystore unavailable`() {
        val app = app()
        seedLegacyKey(app)
        val box = FailingSecretBox()
        installSecretBox(app, box, available = false)

        val viewModel = MainViewModel(app)
        awaitMigrationAttemptAndSettle(box)

        assertEquals(
            app.getString(R.string.error_keystore_unavailable),
            viewModel.encryptionError.value
        )
    }

    @Test
    fun `legacy key with available keystore and encryption failure reports encryption failed`() {
        val app = app()
        seedLegacyKey(app)
        val box = FailingSecretBox()
        installSecretBox(app, box, available = true)

        val viewModel = MainViewModel(app)
        awaitMigrationAttemptAndSettle(box)

        assertEquals(
            app.getString(R.string.error_encryption_failed),
            viewModel.encryptionError.value
        )
    }
}
