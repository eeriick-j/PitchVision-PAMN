package com.example.pitchvision.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pitchvision.data.analysis.SettingsStore
import com.example.pitchvision.data.remote.AnalysisApi
import com.example.pitchvision.domain.analysis.ServerUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ConnectionCheck { IDLE, TESTING, OK, FAILED }

data class SettingsUiState(
    val url: String = "",
    val invalid: Boolean = false,
    val check: ConnectionCheck = ConnectionCheck.IDLE,
    val saved: Boolean = false,
    val failure: String? = null,
)

class SettingsViewModel(
    private val store: SettingsStore,
    private val api: AnalysisApi,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { _state.update { it.copy(url = store.serverUrl.first()) } }
    }

    fun onUrlChange(url: String) =
        _state.update { it.copy(url = url, invalid = false, check = ConnectionCheck.IDLE, saved = false) }

    fun test() {
        val url = ServerUrl.normalize(_state.value.url)
        if (url == null) {
            _state.update { it.copy(invalid = true) }
            return
        }
        _state.update { it.copy(check = ConnectionCheck.TESTING) }
        viewModelScope.launch {
            val failure = api.health(url)
            _state.update {
                it.copy(
                    url = url,
                    failure = failure,
                    check = if (failure == null) ConnectionCheck.OK else ConnectionCheck.FAILED,
                )
            }
        }
    }

    fun save() {
        val url = ServerUrl.normalize(_state.value.url)
        if (url == null) {
            _state.update { it.copy(invalid = true) }
            return
        }
        viewModelScope.launch {
            store.saveServerUrl(url)
            _state.update { it.copy(url = url, saved = true) }
        }
    }

    companion object {
        fun factory(store: SettingsStore, api: AnalysisApi): ViewModelProvider.Factory =
            viewModelFactory { initializer { SettingsViewModel(store, api) } }
    }
}
