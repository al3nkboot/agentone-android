package com.midroid.agentone

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.midroid.agentone.data.Settings
import com.midroid.agentone.data.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AgentOneApplication
    private val dataStore = SettingsDataStore(app.settingsDataStore)

    private val _currentScreen = MutableStateFlow(Screen.Chat)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    val settings = dataStore.settings

    fun selectScreen(screen: Screen) {
        _currentScreen.value = screen
    }

    fun saveSettings(settings: Settings) {
        viewModelScope.launch {
            dataStore.save(settings)
        }
    }
}
