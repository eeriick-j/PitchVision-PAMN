package com.example.pitchvision.data.matches

import com.example.pitchvision.data.local.MatchDao
import com.example.pitchvision.data.local.MatchEntity
import com.example.pitchvision.domain.matches.Competition
import com.example.pitchvision.domain.matches.Match
import com.example.pitchvision.domain.matches.MatchStatus
import com.example.pitchvision.domain.matches.MatchesException
import com.example.pitchvision.domain.matches.MatchesRemote
import com.example.pitchvision.domain.matches.testMatch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MatchesRepositoryImplTest {
    private val dao = FakeMatchDao()
    private val remote = FakeRemote()
    private var now = 1_000_000L
    private val repository = MatchesRepositoryImpl(dao, remote, clock = { now }, maxAgeMs = 600_000L)

    @Test
    fun `the first refresh downloads the season and stores it`() = runTest {
        remote.season = listOf(testMatch(1, MatchStatus.FINISHED), testMatch(2))

        repository.refresh(Competition.LALIGA)

        assertEquals(1, remote.calls)
        assertEquals(listOf(1L, 2L), repository.observe(Competition.LALIGA).first().map { it.id })
        assertEquals(now, repository.lastUpdated(Competition.LALIGA))
    }

    @Test
    fun `a fresh cache is not downloaded again`() = runTest {
        remote.season = listOf(testMatch(1))
        repository.refresh(Competition.LALIGA)

        now += 60_000L
        repository.refresh(Competition.LALIGA)

        assertEquals(1, remote.calls)
    }

    @Test
    fun `an old cache or a forced refresh downloads again`() = runTest {
        remote.season = listOf(testMatch(1))
        repository.refresh(Competition.LALIGA)

        repository.refresh(Competition.LALIGA, force = true)
        now += 600_001L
        repository.refresh(Competition.LALIGA)

        assertEquals(3, remote.calls)
    }

    @Test
    fun `a failed download keeps the cached matches`() = runTest {
        remote.season = listOf(testMatch(1))
        repository.refresh(Competition.LALIGA)
        remote.error = MatchesException.Network("sin conexión")

        try {
            repository.refresh(Competition.LALIGA, force = true)
            fail("Se esperaba un error de red")
        } catch (e: MatchesException.Network) {
            // expected
        }

        assertEquals(listOf(1L), repository.observe(Competition.LALIGA).first().map { it.id })
    }

    @Test
    fun `a refresh replaces the season and leaves other competitions alone`() = runTest {
        remote.season = listOf(testMatch(1), testMatch(2))
        repository.refresh(Competition.LALIGA)
        remote.season = listOf(testMatch(9, competitionCode = "PL"))
        repository.refresh(Competition.PREMIER_LEAGUE)

        remote.season = listOf(testMatch(2))
        repository.refresh(Competition.LALIGA, force = true)

        assertEquals(listOf(2L), repository.observe(Competition.LALIGA).first().map { it.id })
        assertEquals(listOf(9L), repository.observe(Competition.PREMIER_LEAGUE).first().map { it.id })
    }

    @Test
    fun `stored matches keep their score and status`() = runTest {
        remote.season = listOf(testMatch(1, MatchStatus.FINISHED, utcDateMillis = 42L))
        repository.refresh(Competition.LALIGA)

        val match = repository.observe(Competition.LALIGA).first().single()

        assertEquals(MatchStatus.FINISHED, match.status)
        assertEquals(42L, match.utcDateMillis)
        assertTrue(match.hasScore)
    }

    private class FakeRemote : MatchesRemote {
        var season: List<Match> = emptyList()
        var error: MatchesException? = null
        var calls = 0

        override suspend fun seasonMatches(competition: Competition): List<Match> {
            calls++
            error?.let { throw it }
            return season
        }
    }

    /** In-memory replacement for the Room DAO. */
    private class FakeMatchDao : MatchDao() {
        private val rows = MutableStateFlow<List<MatchEntity>>(emptyList())

        override fun observe(code: String): Flow<List<MatchEntity>> =
            rows.map { all -> all.filter { it.competitionCode == code }.sortedBy { it.utcDate } }

        override suspend fun lastUpdated(code: String): Long? =
            rows.value.filter { it.competitionCode == code }.maxOfOrNull { it.updatedAt }

        override suspend fun insertAll(matches: List<MatchEntity>) {
            val ids = matches.map { it.id }.toSet()
            rows.value = rows.value.filterNot { it.id in ids } + matches
        }

        override suspend fun deleteCompetition(code: String) {
            rows.value = rows.value.filterNot { it.competitionCode == code }
        }
    }
}
