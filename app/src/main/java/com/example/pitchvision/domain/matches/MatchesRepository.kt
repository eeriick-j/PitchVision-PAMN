package com.example.pitchvision.domain.matches

import kotlinx.coroutines.flow.Flow

/** Source of the season's matches. Implemented by the football-data.org client and by test fakes. */
interface MatchesRemote {
    suspend fun seasonMatches(competition: Competition): List<Match>
}

interface MatchesRepository {
    /** Cached matches of [competition], ordered by date. Works offline. */
    fun observe(competition: Competition): Flow<List<Match>>

    /** When the cached season of [competition] was last downloaded, or null if never. */
    suspend fun lastUpdated(competition: Competition): Long?

    /**
     * Downloads the season unless the cache is fresher than the repository's maximum age,
     * or always when [force] is true.
     * @throws MatchesException when the download fails; the cached matches are kept.
     */
    suspend fun refresh(competition: Competition, force: Boolean = false)
}
