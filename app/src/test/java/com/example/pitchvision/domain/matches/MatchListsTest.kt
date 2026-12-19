package com.example.pitchvision.domain.matches

import org.junit.Assert.assertEquals
import org.junit.Test

class MatchListsTest {
    private val now = 1_000_000L

    @Test
    fun `upcoming shows live matches first and then future ones by date`() {
        val matches = listOf(
            testMatch(1, MatchStatus.SCHEDULED, now + 3_000),
            testMatch(2, MatchStatus.LIVE, now - 1_000),
            testMatch(3, MatchStatus.SCHEDULED, now + 1_000),
            testMatch(4, MatchStatus.FINISHED, now - 9_000),
        )

        assertEquals(listOf(2L, 3L, 1L), MatchLists.upcoming(matches, now).map { it.id })
    }

    @Test
    fun `upcoming skips scheduled matches whose date has passed`() {
        val matches = listOf(testMatch(1, MatchStatus.SCHEDULED, now - 1), testMatch(2, MatchStatus.POSTPONED, now + 5))

        assertEquals(listOf(2L), MatchLists.upcoming(matches, now).map { it.id })
    }

    @Test
    fun `results show only finished matches, most recent first`() {
        val matches = listOf(
            testMatch(1, MatchStatus.FINISHED, now - 5_000),
            testMatch(2, MatchStatus.CANCELLED, now - 1_000),
            testMatch(3, MatchStatus.FINISHED, now - 1_000),
        )

        assertEquals(listOf(3L, 1L), MatchLists.results(matches).map { it.id })
    }

    @Test
    fun `both lists respect the limit`() {
        val matches = (1L..50L).map { testMatch(it, MatchStatus.FINISHED, now - it) }

        assertEquals(10, MatchLists.results(matches, limit = 10).size)
    }
}

fun testMatch(
    id: Long,
    status: MatchStatus = MatchStatus.SCHEDULED,
    utcDateMillis: Long = 0L,
    competitionCode: String = "PD",
) = Match(
    id = id,
    competitionCode = competitionCode,
    utcDateMillis = utcDateMillis,
    status = status,
    matchday = 1,
    venue = null,
    home = MatchTeam(1, "Local CF", "Local", null),
    away = MatchTeam(2, "Visitante CF", "Visitante", null),
    homeGoals = if (status == MatchStatus.FINISHED) 1 else null,
    awayGoals = if (status == MatchStatus.FINISHED) 0 else null,
)
