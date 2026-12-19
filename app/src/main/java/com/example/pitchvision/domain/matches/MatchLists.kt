package com.example.pitchvision.domain.matches

/** Splits a season into what the Matches screen shows. Pure functions, easy to test. */
object MatchLists {
    /** Matches being played now first, then the next ones by date. */
    fun upcoming(matches: List<Match>, nowMillis: Long, limit: Int = 30): List<Match> {
        val live = matches.filter { it.status == MatchStatus.LIVE }.sortedBy { it.utcDateMillis }
        val next = matches
            .filter { it.isUpcoming && it.utcDateMillis >= nowMillis }
            .sortedBy { it.utcDateMillis }
        return (live + next).take(limit)
    }

    /** Most recent results first. */
    fun results(matches: List<Match>, limit: Int = 30): List<Match> =
        matches
            .filter { it.status == MatchStatus.FINISHED }
            .sortedByDescending { it.utcDateMillis }
            .take(limit)
}
