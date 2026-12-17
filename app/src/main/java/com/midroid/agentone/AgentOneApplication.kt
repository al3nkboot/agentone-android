package com.midroid.agentone

import android.app.Application
import android.os.Build
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.midroid.agentone.data.AndroidKeyStoreSecretBox
import com.midroid.agentone.data.SecretBox
import com.midroid.agentone.data.UnavailableSecretBox
import com.midroid.agentone.data.db.AppDatabase
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException

class AgentOneApplication : Application() {
    val settingsDataStore by preferencesDataStore(name = "settings")
    var secretBoxAvailable: Boolean = true
        private set

    // A Keystore failure must not crash the app on launch: fall back to a
    // box that cannot save the key, and let the UI show an error instead.
    val secretBox: SecretBox by lazy {
        try {
            AndroidKeyStoreSecretBox.create(this)
        } catch (e: GeneralSecurityException) {
            secretBoxAvailable = false
            UnavailableSecretBox
        } catch (e: IOException) {
            secretBoxAvailable = false
            UnavailableSecretBox
        } catch (e: ProviderException) {
            secretBoxAvailable = false
            UnavailableSecretBox
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= 33 && e is android.security.KeyStoreException) {
                secretBoxAvailable = false
                UnavailableSecretBox
            } else {
                throw e
            }
        }
    }

    val database by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "agentone.db"
        ).build()
    }
}
