package com.midroid.agentone

import android.app.Application
import androidx.datastore.preferences.preferencesDataStore

class AgentOneApplication : Application() {
    val settingsDataStore by preferencesDataStore(name = "settings")
}
