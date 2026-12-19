package com.example.pitchvision.data.remote

import com.example.pitchvision.domain.matches.Match
import com.example.pitchvision.domain.matches.MatchStatus
import com.example.pitchvision.domain.matches.MatchTeam
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.json.JSONObject

/** Turns football-data.org's `GET /v4/competitions/{code}/matches` response into domain models. */
object MatchesParser {
    /** @throws org.json.JSONException when the document does not match the expected shape. */
    fun parse(json: String, competitionCode: String): List<Match> {
        val matches = JSONObject(json).getJSONArray("matches")
        return (0 until matches.length()).map { match(matches.getJSONObject(it), competitionCode) }
    }

    private fun match(o: JSONObject, competitionCode: String): Match {
        val fullTime = o.optJSONObject("score")?.optJSONObject("fullTime")
        return Match(
            id = o.getLong("id"),
            competitionCode = competitionCode,
            utcDateMillis = parseUtc(o.getString("utcDate")),
            status = MatchStatus.fromApi(o.getString("status")),
            matchday = o.nullableInt("matchday"),
            venue = o.nullableString("venue"),
            home = team(o.getJSONObject("homeTeam")),
            away = team(o.getJSONObject("awayTeam")),
            homeGoals = fullTime?.nullableInt("home"),
            awayGoals = fullTime?.nullableInt("away"),
        )
    }

    private fun team(o: JSONObject): MatchTeam {
        val name = o.nullableString("name") ?: "Por determinar"
        return MatchTeam(
            id = o.optInt("id", 0),
            name = name,
            shortName = o.nullableString("shortName") ?: name,
            crestUrl = o.nullableString("crest"),
        )
    }

    /** `java.time` needs API 26 and minSdk is 24, so the ISO date is parsed by hand. */
    fun parseUtc(value: String): Long {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return try {
            format.parse(value)?.time ?: throw org.json.JSONException("Fecha no válida: $value")
        } catch (e: ParseException) {
            throw org.json.JSONException("Fecha no válida: $value")
        }
    }

    private fun JSONObject.nullableInt(key: String): Int? = if (isNull(key)) null else optInt(key)

    private fun JSONObject.nullableString(key: String): String? =
        if (isNull(key)) null else optString(key).ifBlank { null }
}
