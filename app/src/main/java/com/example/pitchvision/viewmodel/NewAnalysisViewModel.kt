package com.example.pitchvision.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pitchvision.domain.analysis.AnalysisException
import com.example.pitchvision.domain.analysis.AnalysisRepository
import com.example.pitchvision.domain.analysis.Engine
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewAnalysisUiState(
    val videoUri: String? = null,
    val title: String = "",
    val uploading: Boolean = false,
    val error: AnalysisException? = null,
    val createdId: String? = null,
) {
    val canSubmit: Boolean get() = videoUri != null && title.isNotBlank() && !uploading
}

class NewAnalysisViewModel(
    private val repository: AnalysisRepository,
    private val userId: String,
) : ViewModel() {
    private val _state = MutableStateFlow(NewAnalysisUiState())
    val state: StateFlow<NewAnalysisUiState> = _state.asStateFlow()

    fun onVideoPicked(uri: String, suggestedTitle: String) {
        _state.update {
            it.copy(
                videoUri = uri,
                title = it.title.ifBlank { suggestedTitle },
                error = null,
            )
        }
    }

    fun onTitleChange(title: String) = _state.update { it.copy(title = title.take(60)) }

    fun submit() {
        val current = _state.value
        val uri = current.videoUri
        if (!current.canSubmit || uri == null) return
        _state.update { it.copy(uploading = true, error = null) }
        viewModelScope.launch {
            try {
                val id = repository.submit(userId, uri, current.title.trim(), Engine.TOPVIEW)
                _state.update { it.copy(uploading = false, createdId = id) }
            } catch (e: AnalysisException) {
                _state.update { it.copy(uploading = false, error = e) }
            }
        }
    }

    /** Opens the bundled example: lets anyone see a finished analysis without a video or a server. */
    fun openSample() {
        if (_state.value.uploading) return
        _state.update { it.copy(uploading = true, error = null) }
        viewModelScope.launch {
            try {
                val id = repository.addSample(userId, SAMPLE_TITLE)
                _state.update { it.copy(uploading = false, createdId = id) }
            } catch (e: IOException) {
                _state.update { it.copy(uploading = false, error = AnalysisException.InvalidResponse(e.message)) }
            }
        }
    }

    companion object {
        private const val SAMPLE_TITLE = "Ejemplo (datos simulados)"

        fun factory(repository: AnalysisRepository, userId: String): ViewModelProvider.Factory =
            viewModelFactory { initializer { NewAnalysisViewModel(repository, userId) } }
    }
}
