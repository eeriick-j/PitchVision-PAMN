package com.example.pitchvision.data.matches

import com.example.pitchvision.data.local.MatchDao
import com.example.pitchvision.data.local.toDomain
import com.example.pitchvision.data.local.toEntity
import com.example.pitchvision.domain.matches.Competition
import com.example.pitchvision.domain.matches.Match
import com.example.pitchvision.domain.matches.MatchesRemote
import com.example.pitchvision.domain.matches.MatchesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room is the single source of truth: the screen observes the cache and [refresh] rewrites it.
 * The free API allows 10 requests per minute, so a season younger than [maxAgeMs] is not re-downloaded.
 */
class MatchesRepositoryImpl(
    private val dao: MatchDao,
    private val remote: MatchesRemote,
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxAgeMs: Long = 10 * 60 * 1000L,
) : MatchesRepository {
    override fun observe(competition: Competition): Flow<List<Match>> =
        dao.observe(competition.code).map { rows -> rows.map { it.toDomain() } }

    override suspend fun lastUpdated(competition: Competition): Long? = dao.lastUpdated(competition.code)

    override suspend fun refresh(competition: Competition, force: Boolean) {
        val last = dao.lastUpdated(competition.code)
        if (!force && last != null && clock() - last < maxAgeMs) return
        val matches = remote.seasonMatches(competition) // throws MatchesException; cache untouched
        val now = clock()
        dao.replaceCompetition(competition.code, matches.map { it.toEntity(now) })
    }
}
