package com.rudnam.app.feature.wakeping.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rudnam.app.AppContainer
import com.rudnam.app.feature.wakeping.data.WakePingRepository
import com.rudnam.app.feature.wakeping.data.WakePingSettings
import com.rudnam.app.feature.wakeping.health.HealthConnectSleepReader
import com.rudnam.app.feature.wakeping.health.HealthConnectStatus
import com.rudnam.app.feature.wakeping.service.WakeDetectionService
import com.rudnam.app.feature.wakeping.service.WakePingProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WakePingUiState(
    val settings: WakePingSettings = WakePingSettings(),
    val isServiceRunning: Boolean = false,
    val healthConnectStatus: HealthConnectStatus = HealthConnectStatus.NotSupported,
    val gmailInput: String = "",
    val appPasswordInput: String = "",
    val subjectTagInput: String = WakePingSettings.DEFAULT_SUBJECT_TAG,
    val windowStartMinutes: Int = WakePingSettings.DEFAULT_WINDOW_START_MINUTES,
    val windowEndMinutes: Int = WakePingSettings.DEFAULT_WINDOW_END_MINUTES,
    val isSendingTest: Boolean = false,
    val bannerMessage: String? = null
)

class WakePingViewModel(
    private val appContext: Context,
    private val repository: WakePingRepository,
    private val sleepReader: HealthConnectSleepReader,
    private val processor: WakePingProcessor
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        WakePingUiState(
            appPasswordInput = repository.getAppPassword()
        )
    )
    val uiState: StateFlow<WakePingUiState> = _uiState.asStateFlow()

    private var formInitialized = false

    init {
        viewModelScope.launch {
            repository.settingsFlow.collectLatest { settings ->
                _uiState.update { current ->
                    if (!formInitialized) {
                        formInitialized = true
                        current.copy(
                            settings = settings,
                            gmailInput = settings.gmailAddress,
                            subjectTagInput = settings.subjectTag,
                            windowStartMinutes = settings.windowStartMinutes,
                            windowEndMinutes = settings.windowEndMinutes
                        )
                    } else {
                        current.copy(settings = settings)
                    }
                }
            }
        }

        viewModelScope.launch {
            WakeDetectionService.isRunning.collectLatest { running ->
                _uiState.update { it.copy(isServiceRunning = running) }
            }
        }

        refreshHealthConnectStatus()
    }

    fun refreshHealthConnectStatus() {
        viewModelScope.launch {
            val status = sleepReader.getStatus()
            _uiState.update { it.copy(healthConnectStatus = status) }
        }
    }

    fun setServiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnabled(enabled)
            if (enabled) {
                WakeDetectionService.start(appContext)
                _uiState.update { it.copy(bannerMessage = "Wake-Up Ping service started") }
            } else {
                WakeDetectionService.stop(appContext)
                _uiState.update { it.copy(bannerMessage = "Wake-Up Ping service stopped") }
            }
        }
    }

    fun onGmailChanged(value: String) {
        _uiState.update { it.copy(gmailInput = value) }
    }

    fun onAppPasswordChanged(value: String) {
        _uiState.update { it.copy(appPasswordInput = value) }
    }

    fun onSubjectTagChanged(value: String) {
        _uiState.update { it.copy(subjectTagInput = value) }
    }

    fun onWindowStartChanged(minutes: Int) {
        _uiState.update { it.copy(windowStartMinutes = minutes) }
    }

    fun onWindowEndChanged(minutes: Int) {
        _uiState.update { it.copy(windowEndMinutes = minutes) }
    }

    fun saveSettings() {
        val state = _uiState.value
        viewModelScope.launch {
            repository.saveConfig(
                gmailAddress = state.gmailInput,
                appPassword = state.appPasswordInput,
                subjectTag = state.subjectTagInput,
                windowStartMinutes = state.windowStartMinutes,
                windowEndMinutes = state.windowEndMinutes
            )
            _uiState.update { it.copy(bannerMessage = "Settings saved") }
        }
    }

    fun sendTestEmail() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingTest = true, bannerMessage = null) }
            // Persist current edits before sending test email.
            repository.saveConfig(
                gmailAddress = state.gmailInput,
                appPassword = state.appPasswordInput,
                subjectTag = state.subjectTagInput,
                windowStartMinutes = state.windowStartMinutes,
                windowEndMinutes = state.windowEndMinutes
            )
            val result = processor.sendTestEmail()
            _uiState.update { current ->
                current.copy(
                    isSendingTest = false,
                    bannerMessage = result.fold(
                        onSuccess = { it },
                        onFailure = { "Error: ${it.message ?: "Unknown SMTP error"}" }
                    )
                )
            }
        }
    }

    fun resetTodayLock() {
        viewModelScope.launch {
            repository.resetTodayLock()
            _uiState.update { it.copy(bannerMessage = "Today's lock cleared") }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    class Factory(
        private val appContext: Context,
        private val appContainer: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WakePingViewModel(
                appContext = appContext.applicationContext,
                repository = appContainer.wakePingRepository,
                sleepReader = appContainer.healthConnectSleepReader,
                processor = appContainer.wakePingProcessor
            ) as T
        }
    }
}
