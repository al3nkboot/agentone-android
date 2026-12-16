package com.midroid.agentone

import android.app.Application
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.midroid.agentone.data.AndroidKeyStoreSecretBox
import com.midroid.agentone.data.SecretBox
import com.midroid.agentone.data.UnavailableSecretBox
import com.midroid.agentone.data.db.AppDatabase

class AgentOneApplication : Application() {
    val settingsDataStore by preferencesDataStore(name = "settings")
    var secretBoxAvailable: Boolean = true
        private set

    // A Keystore failure must not crash the app on launch: fall back to a
    // box that cannot save the key, and let the UI show an error instead.
    val secretBox: SecretBox by lazy {
        try {
            AndroidKeyStoreSecretBox.create(this)
        } catch (e: Exception) {
            secretBoxAvailable = false
            UnavailableSecretBox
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
