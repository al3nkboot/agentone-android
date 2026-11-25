package com.midroid.agentone

import android.app.Application
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.midroid.agentone.data.db.AppDatabase

class AgentOneApplication : Application() {
    val settingsDataStore by preferencesDataStore(name = "settings")

    val database by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "agentone.db"
        ).build()
    }
}
