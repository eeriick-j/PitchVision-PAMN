package com.example.pitchvision.domain.matches

/** Competitions shown in the Matches screen. All of them are on football-data.org's free tier. */
enum class Competition(val code: String, val displayName: String) {
    LALIGA("PD", "LaLiga"),
    PREMIER_LEAGUE("PL", "Premier League"),
    SERIE_A("SA", "Serie A"),
    BUNDESLIGA("BL1", "Bundesliga"),
    LIGUE_1("FL1", "Ligue 1"),
    CHAMPIONS_LEAGUE("CL", "Champions League"),
    ;

    companion object {
        fun fromCode(code: String): Competition? = entries.firstOrNull { it.code == code }
    }
}

/** Simplified match state; the API's finer states are grouped into what the screen needs. */
enum class MatchStatus {
    SCHEDULED, LIVE, FINISHED, POSTPONED, CANCELLED, OTHER;

    companion object {
        fun fromApi(value: String): MatchStatus = when (value) {
            "SCHEDULED", "TIMED" -> SCHEDULED
            "IN_PLAY", "PAUSED", "EXTRA_TIME", "PENALTY_SHOOTOUT" -> LIVE
            "FINISHED", "AWARDED" -> FINISHED
            "POSTPONED", "SUSPENDED" -> POSTPONED
            "CANCELLED" -> CANCELLED
            else -> OTHER
        }
    }
}

data class MatchTeam(
    val id: Int,
    val name: String,
    val shortName: String,
    val crestUrl: String?,
)

data class Match(
    val id: Long,
    val competitionCode: String,
    val utcDateMillis: Long,
    val status: MatchStatus,
    val matchday: Int?,
    val venue: String?,
    val home: MatchTeam,
    val away: MatchTeam,
    val homeGoals: Int?,
    val awayGoals: Int?,
) {
    val isUpcoming: Boolean get() = status == MatchStatus.SCHEDULED || status == MatchStatus.POSTPONED
    val hasScore: Boolean get() = homeGoals != null && awayGoals != null
}
