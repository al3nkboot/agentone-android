package com.midroid.agentone

import android.app.Application
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.midroid.agentone.data.AndroidKeyStoreSecretBox
import com.midroid.agentone.data.SecretBox
import com.midroid.agentone.data.db.AppDatabase

class AgentOneApplication : Application() {
    val settingsDataStore by preferencesDataStore(name = "settings")
    val secretBox: SecretBox by lazy { AndroidKeyStoreSecretBox.create(this) }

    val database by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "agentone.db"
        ).build()
    }
}
