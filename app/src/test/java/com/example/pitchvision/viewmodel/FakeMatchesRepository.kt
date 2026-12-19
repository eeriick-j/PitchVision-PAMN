package com.example.pitchvision.viewmodel

import com.example.pitchvision.domain.matches.Competition
import com.example.pitchvision.domain.matches.Match
import com.example.pitchvision.domain.matches.MatchesException
import com.example.pitchvision.domain.matches.MatchesRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/** In-memory matches cache: no Room, no network. Records every refresh. */
class FakeMatchesRepository : MatchesRepository {
    data class Refresh(val competition: Competition, val force: Boolean)

    /** `null` for a competition means its cache has not been read yet (the screen is loading). */
    val seasons = MutableStateFlow<Map<Competition, List<Match>?>>(emptyMap())
    val refreshes = mutableListOf<Refresh>()
    var error: MatchesException? = null
    var updatedAt: Long? = 123L

    /** When set, a refresh stays in progress until the test completes it. */
    var gate: CompletableDeferred<Unit>? = null

    override fun observe(competition: Competition): Flow<List<Match>> =
        seasons.map { it[competition] }.filterNotNull()

    override suspend fun lastUpdated(competition: Competition): Long? = updatedAt

    override suspend fun refresh(competition: Competition, force: Boolean) {
        refreshes += Refresh(competition, force)
        gate?.await()
        error?.let { throw it }
    }
}
