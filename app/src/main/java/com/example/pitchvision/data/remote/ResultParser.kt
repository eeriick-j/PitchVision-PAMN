package com.example.pitchvision.data.remote

import com.example.pitchvision.domain.analysis.AnalysisResult
import com.example.pitchvision.domain.analysis.Engine
import com.example.pitchvision.domain.analysis.Heatmap
import com.example.pitchvision.domain.analysis.MinimapFrame
import com.example.pitchvision.domain.analysis.MinimapPlayer
import com.example.pitchvision.domain.analysis.PlayerStats
import com.example.pitchvision.domain.analysis.Point
import com.example.pitchvision.domain.analysis.TeamStats
import org.json.JSONArray
import org.json.JSONObject

/** Turns the backend's result JSON (see backend/README.md) into domain models. */
object ResultParser {
    /** @throws org.json.JSONException when the document does not match the expected shape. */
    fun parse(json: String): AnalysisResult {
        val root = JSONObject(json)
        val pitch = root.getJSONObject("pitch")
        return AnalysisResult(
            engine = Engine.fromApi(root.getString("engine")),
            simulated = root.optBoolean("simulated", false),
            pitchLength = pitch.getDouble("length").toFloat(),
            pitchWidth = pitch.getDouble("width").toFloat(),
            durationS = root.getDouble("duration_s"),
            minimapFps = root.getDouble("minimap_fps").toFloat(),
            teams = root.getJSONArray("teams").objects().map { team(it) },
            players = root.getJSONArray("players").objects().map { player(it) },
            frames = root.getJSONArray("frames").objects().map { frame(it) },
        )
    }

    private fun team(o: JSONObject) = TeamStats(
        id = o.getInt("id"),
        name = o.getString("name"),
        players = o.getInt("players"),
        distanceM = o.getDouble("distance_m"),
        possessionPct = o.nullableDouble("possession_pct"),
        avgWidthM = o.nullableDouble("avg_width_m"),
        avgLengthM = o.nullableDouble("avg_length_m"),
        heatmap = heatmap(o.getJSONArray("heatmap")),
    )

    private fun player(o: JSONObject) = PlayerStats(
        id = o.getInt("id"),
        team = o.getInt("team"),
        distanceM = o.getDouble("distance_m"),
        avgSpeedKmh = o.getDouble("avg_speed_kmh"),
        maxSpeedKmh = o.getDouble("max_speed_kmh"),
        sprints = o.getInt("sprints"),
        seconds = o.getDouble("seconds"),
        heatmap = heatmap(o.getJSONArray("heatmap")),
    )

    private fun frame(o: JSONObject): MinimapFrame {
        val players = o.getJSONArray("p")
        val ball = o.optJSONArray("b")
        return MinimapFrame(
            t = o.getDouble("t").toFloat(),
            players = List(players.length()) { i ->
                val p = players.getJSONArray(i) // [id, team, x, y]
                MinimapPlayer(p.getInt(0), p.getInt(1), Point(p.getDouble(2).toFloat(), p.getDouble(3).toFloat()))
            },
            ball = ball?.let { Point(it.getDouble(0).toFloat(), it.getDouble(1).toFloat()) },
        )
    }

    private fun heatmap(rows: JSONArray): Heatmap = List(rows.length()) { r ->
        val row = rows.getJSONArray(r)
        List(row.length()) { c -> row.getDouble(c).toFloat() }
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

    private fun JSONObject.nullableDouble(key: String): Double? = if (isNull(key)) null else getDouble(key)
}
