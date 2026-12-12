package com.example.pitchvision.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pitchvision.domain.analysis.AnalysisRepository
import com.example.pitchvision.domain.analysis.AnalysisSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AnalysisListViewModel(
    private val repository: AnalysisRepository,
    userId: String,
) : ViewModel() {
    /** `null` while the first database read is pending (loading state), then the history. */
    val analyses: StateFlow<List<AnalysisSummary>?> = repository.observeAll(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        repository.resumePending(userId)
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    companion object {
        fun factory(repository: AnalysisRepository, userId: String): ViewModelProvider.Factory =
            viewModelFactory { initializer { AnalysisListViewModel(repository, userId) } }
    }
}
