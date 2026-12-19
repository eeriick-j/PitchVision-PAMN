package com.example.pitchvision.data.matches

import com.example.pitchvision.data.remote.MatchesParser
import com.example.pitchvision.domain.matches.MatchStatus
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchesParserTest {
    private val json = """
        {
          "resultSet": { "count": 2 },
          "matches": [
            {
              "id": 1001,
              "utcDate": "2026-12-14T20:00:00Z",
              "status": "FINISHED",
              "matchday": 16,
              "venue": "Estadio de Gran Canaria",
              "homeTeam": { "id": 1, "name": "UD Las Palmas", "shortName": "Las Palmas", "crest": "https://crests.example/1.png" },
              "awayTeam": { "id": 2, "name": "Real Madrid CF", "shortName": "Real Madrid", "crest": null },
              "score": { "winner": "HOME_TEAM", "fullTime": { "home": 2, "away": 1 } }
            },
            {
              "id": 1002,
              "utcDate": "2026-12-21T15:15:00Z",
              "status": "TIMED",
              "matchday": 17,
              "venue": null,
              "homeTeam": { "id": 3, "name": "FC Barcelona", "shortName": null },
              "awayTeam": { "id": null, "name": null },
              "score": { "winner": null, "fullTime": { "home": null, "away": null } }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `a finished match keeps its score, venue and teams`() {
        val match = MatchesParser.parse(json, "PD").first()

        assertEquals(1001L, match.id)
        assertEquals("PD", match.competitionCode)
        assertEquals(MatchStatus.FINISHED, match.status)
        assertEquals(16, match.matchday)
        assertEquals("Estadio de Gran Canaria", match.venue)
        assertEquals("Las Palmas", match.home.shortName)
        assertNull(match.away.crestUrl)
        assertEquals(2, match.homeGoals)
        assertEquals(1, match.awayGoals)
        assertTrue(match.hasScore)
        assertFalse(match.isUpcoming)
    }

    @Test
    fun `an upcoming match has no score and tolerates missing fields`() {
        val match = MatchesParser.parse(json, "PD")[1]

        assertEquals(MatchStatus.SCHEDULED, match.status)
        assertTrue(match.isUpcoming)
        assertFalse(match.hasScore)
        assertNull(match.venue)
        assertEquals("FC Barcelona", match.home.shortName)
        assertEquals("Por determinar", match.away.name)
    }

    @Test
    fun `the UTC date is read exactly`() {
        // 2026-12-14T20:00:00Z
        assertEquals(1797278400000L, MatchesParser.parseUtc("2026-12-14T20:00:00Z"))
    }

    @Test
    fun `the API states are grouped for the screen`() {
        assertEquals(MatchStatus.LIVE, MatchStatus.fromApi("IN_PLAY"))
        assertEquals(MatchStatus.LIVE, MatchStatus.fromApi("PAUSED"))
        assertEquals(MatchStatus.FINISHED, MatchStatus.fromApi("AWARDED"))
        assertEquals(MatchStatus.POSTPONED, MatchStatus.fromApi("SUSPENDED"))
        assertEquals(MatchStatus.OTHER, MatchStatus.fromApi("SOMETHING_NEW"))
    }

    @Test(expected = JSONException::class)
    fun `a document without matches is rejected`() {
        MatchesParser.parse("""{ "errorCode": 403 }""", "PD")
    }

    @Test(expected = JSONException::class)
    fun `a malformed date is rejected`() {
        MatchesParser.parseUtc("14/12/2026")
    }
}
