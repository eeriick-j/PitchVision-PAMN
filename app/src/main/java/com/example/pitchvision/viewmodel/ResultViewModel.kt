package com.example.pitchvision.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pitchvision.domain.analysis.AnalysisRepository
import com.example.pitchvision.domain.analysis.AnalysisResult
import com.example.pitchvision.domain.analysis.AnalysisStatus
import com.example.pitchvision.domain.analysis.AnalysisSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface ResultUiState {
    data object Loading : ResultUiState

    data object NotFound : ResultUiState

    data class Processing(val summary: AnalysisSummary) : ResultUiState

    data class Failed(val summary: AnalysisSummary) : ResultUiState

    data class Ready(val summary: AnalysisSummary, val result: AnalysisResult) : ResultUiState
}

class ResultViewModel(repository: AnalysisRepository, id: String) : ViewModel() {
    val state: StateFlow<ResultUiState> = repository.observe(id)
        .map { detail ->
            when {
                detail == null -> ResultUiState.NotFound
                detail.summary.status == AnalysisStatus.PROCESSING -> ResultUiState.Processing(detail.summary)
                detail.summary.status == AnalysisStatus.DONE && detail.result != null ->
                    ResultUiState.Ready(detail.summary, detail.result)
                else -> ResultUiState.Failed(detail.summary)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ResultUiState.Loading)

    companion object {
        fun factory(repository: AnalysisRepository, id: String): ViewModelProvider.Factory =
            viewModelFactory { initializer { ResultViewModel(repository, id) } }
    }
}
