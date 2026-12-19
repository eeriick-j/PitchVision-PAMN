package com.example.pitchvision.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pitchvision.domain.matches.Competition
import com.example.pitchvision.domain.matches.Match
import com.example.pitchvision.domain.matches.MatchLists
import com.example.pitchvision.domain.matches.MatchesException
import com.example.pitchvision.domain.matches.MatchesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MatchTab { UPCOMING, RESULTS }

data class MatchesUiState(
    val competition: Competition = Competition.LALIGA,
    val tab: MatchTab = MatchTab.UPCOMING,
    /** Cached season of [competition]; `null` while the first database read is pending. */
    val season: List<Match>? = null,
    val refreshing: Boolean = false,
    val lastUpdated: Long? = null,
    /** Last download failure. Cached matches stay visible underneath it. */
    val error: MatchesException? = null,
    val nowMillis: Long = 0L,
) {
    /** Matches of the selected tab, or `null` while loading. */
    val shown: List<Match>?
        get() = season?.let {
            when (tab) {
                MatchTab.UPCOMING -> MatchLists.upcoming(it, nowMillis)
                MatchTab.RESULTS -> MatchLists.results(it)
            }
        }
}

class MatchesViewModel(
    private val repository: MatchesRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _state = MutableStateFlow(MatchesUiState(nowMillis = clock()))
    val state: StateFlow<MatchesUiState> = _state.asStateFlow()

    private var observeJob: Job? = null
    private var refreshJob: Job? = null

    init {
        startCompetition(_state.value.competition)
    }

    fun selectCompetition(competition: Competition) {
        if (competition == _state.value.competition) return
        _state.update { it.copy(competition = competition, season = null, error = null, lastUpdated = null) }
        startCompetition(competition)
    }

    fun selectTab(tab: MatchTab) = _state.update { it.copy(tab = tab, nowMillis = clock()) }

    /** Pull to refresh: always downloads, even if the cache is fresh. */
    fun refresh() = load(_state.value.competition, force = true)

    fun dismissError() = _state.update { it.copy(error = null) }

    private fun startCompetition(competition: Competition) {
        // A download of the previous league is no longer useful: cancel it (OkHttp cancels the call).
        refreshJob?.cancel()
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repository.observe(competition).collect { season ->
                _state.update { if (it.competition == competition) it.copy(season = season, nowMillis = clock()) else it }
            }
        }
        load(competition, force = false)
    }

    private fun load(competition: Competition, force: Boolean) {
        if (refreshJob?.isActive == true) return // a second pull while downloading is ignored
        _state.update { it.copy(refreshing = true, error = null) }
        refreshJob = viewModelScope.launch {
            val error = try {
                repository.refresh(competition, force)
                null
            } catch (e: MatchesException) {
                e
            }
            val updated = repository.lastUpdated(competition)
            _state.update { it.copy(refreshing = false, error = error, lastUpdated = updated, nowMillis = clock()) }
        }
    }

    companion object {
        fun factory(repository: MatchesRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { MatchesViewModel(repository) } }
    }
}
