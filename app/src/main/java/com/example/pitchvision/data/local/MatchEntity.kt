package com.example.pitchvision.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.pitchvision.domain.matches.Match
import com.example.pitchvision.domain.matches.MatchStatus
import com.example.pitchvision.domain.matches.MatchTeam

/**
 * One cached match from football-data.org. Public data, so it is shared by every account.
 * Teams are flattened into columns: a match always has exactly two of them.
 */
@Entity(tableName = "matches", indices = [Index("competition_code")])
data class MatchEntity(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "competition_code") val competitionCode: String,
    @ColumnInfo(name = "utc_date") val utcDate: Long,
    val status: String,
    val matchday: Int?,
    val venue: String?,
    @ColumnInfo(name = "home_id") val homeId: Int,
    @ColumnInfo(name = "home_name") val homeName: String,
    @ColumnInfo(name = "home_short") val homeShort: String,
    @ColumnInfo(name = "home_crest") val homeCrest: String?,
    @ColumnInfo(name = "away_id") val awayId: Int,
    @ColumnInfo(name = "away_name") val awayName: String,
    @ColumnInfo(name = "away_short") val awayShort: String,
    @ColumnInfo(name = "away_crest") val awayCrest: String?,
    @ColumnInfo(name = "home_goals") val homeGoals: Int?,
    @ColumnInfo(name = "away_goals") val awayGoals: Int?,
    /** When this row was downloaded; used to decide whether the cache is fresh. */
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

fun MatchEntity.toDomain() = Match(
    id = id,
    competitionCode = competitionCode,
    utcDateMillis = utcDate,
    status = runCatching { MatchStatus.valueOf(status) }.getOrDefault(MatchStatus.OTHER),
    matchday = matchday,
    venue = venue,
    home = MatchTeam(homeId, homeName, homeShort, homeCrest),
    away = MatchTeam(awayId, awayName, awayShort, awayCrest),
    homeGoals = homeGoals,
    awayGoals = awayGoals,
)

fun Match.toEntity(updatedAt: Long) = MatchEntity(
    id = id,
    competitionCode = competitionCode,
    utcDate = utcDateMillis,
    status = status.name,
    matchday = matchday,
    venue = venue,
    homeId = home.id,
    homeName = home.name,
    homeShort = home.shortName,
    homeCrest = home.crestUrl,
    awayId = away.id,
    awayName = away.name,
    awayShort = away.shortName,
    awayCrest = away.crestUrl,
    homeGoals = homeGoals,
    awayGoals = awayGoals,
    updatedAt = updatedAt,
)
