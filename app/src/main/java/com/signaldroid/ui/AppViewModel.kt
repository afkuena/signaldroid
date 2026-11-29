package com.signaldroid.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.signaldroid.data.delivery.Mt5BridgeClient
import com.signaldroid.data.settings.AppSettings
import com.signaldroid.data.settings.SettingsRepository
import com.signaldroid.data.signal.SignalStore
import com.signaldroid.domain.model.Direction
import com.signaldroid.domain.model.TradeSignal
import com.signaldroid.work.ScanScheduler
import com.signaldroid.work.SignalScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val settings: AppSettings = AppSettings(),
    val signals: List<TradeSignal> = emptyList(),
    val scanning: Boolean = false,
    val lastMessage: String = "",
    val lastDirection: Direction? = null,
    val lastConfidence: Int = 0,
    val bridgeStatus: String = "",
    val error: String? = null
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsRepo = SettingsRepository(app)
    private val store = SignalStore(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { s ->
                _state.update { it.copy(settings = s) }
            }
        }
        refreshSignals()
    }

    fun refreshSignals() {
        viewModelScope.launch {
            val list = store.loadAll()
            _state.update { it.copy(signals = list) }
        }
    }

    fun runScanNow() {
        if (_state.value.scanning) return
        viewModelScope.launch {
            _state.update { it.copy(scanning = true, error = null) }
            val settings = settingsRepo.snapshot()
            val result = withContext(Dispatchers.IO) {
                SignalScanner().scan(settings, store)
            }
            settingsRepo.markScanned(System.currentTimeMillis())
            _state.update {
                it.copy(
                    scanning = false,
                    lastMessage = result.message,
                    lastDirection = result.direction,
                    lastConfidence = result.confidence,
                    error = if (!result.ok) result.message else null
                )
            }
            refreshSignals()
        }
    }

    fun testBridge() {
        viewModelScope.launch {
            val s = settingsRepo.snapshot()
            _state.update { it.copy(bridgeStatus = "Menguji…") }
            val res = withContext(Dispatchers.IO) {
                Mt5BridgeClient(s.mt5BridgeUrl, s.mt5BridgeToken).ping()
            }
            _state.update {
                it.copy(bridgeStatus = res.getOrElse { e -> "Gagal: ${e.message}" })
            }
        }
    }

    fun saveSettings(block: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsRepo.update(block)
            val s = settingsRepo.snapshot()
            // Re-arm the periodic scan whenever relevant settings change
            ScanScheduler.schedule(getApplication(), s.scanIntervalMinutes)
        }
    }

    fun toggleBackgroundScan(enabled: Boolean, intervalMinutes: Int) {
        viewModelScope.launch {
            if (enabled) ScanScheduler.schedule(getApplication(), intervalMinutes)
            else ScanScheduler.cancel(getApplication())
        }
    }

    fun clearSignals() {
        viewModelScope.launch {
            store.clear()
            refreshSignals()
        }
    }

    fun dismissMessage() {
        _state.update { it.copy(lastMessage = "", error = null) }
    }
}
