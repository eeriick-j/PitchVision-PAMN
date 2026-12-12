package com.example.pitchvision.domain.analysis

/** Analysis mode, i.e. which server-side pipeline processes the video. */
enum class Engine(val apiName: String) {
    TOPVIEW("topview"), // fixed-camera footage (static drone, top view, fixed stand); runs on CPU
    GAMESTATE("gamestate"), // SoccerNet game-state reconstruction, TV broadcast footage (needs GPU)
    DEMO("demo"), // synthetic data, no ML models needed
    ;

    companion object {
        fun fromApi(name: String): Engine = entries.firstOrNull { it.apiName == name } ?: DEMO
    }
}

enum class AnalysisStatus { PROCESSING, DONE, FAILED }

/** Lightweight row for the history list: never carries the heavy result payload. */
data class AnalysisSummary(
    val id: String,
    val title: String,
    val createdAt: Long,
    val engine: Engine,
    val status: AnalysisStatus,
    val progress: Float,
    val error: String?,
)

data class Point(val x: Float, val y: Float)

data class MinimapPlayer(val id: Int, val team: Int, val position: Point)

data class MinimapFrame(val t: Float, val players: List<MinimapPlayer>, val ball: Point?)

/** Heatmap grid: rows run across the pitch width, columns along its length, values in 0..1. */
typealias Heatmap = List<List<Float>>

data class TeamStats(
    val id: Int,
    val name: String,
    val players: Int,
    val distanceM: Double,
    val possessionPct: Double?,
    val avgWidthM: Double?,
    val avgLengthM: Double?,
    val heatmap: Heatmap,
)

data class PlayerStats(
    val id: Int,
    val team: Int,
    val distanceM: Double,
    val avgSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val sprints: Int,
    val seconds: Double,
    val heatmap: Heatmap,
)

data class AnalysisResult(
    val engine: Engine,
    val simulated: Boolean,
    val pitchLength: Float,
    val pitchWidth: Float,
    val durationS: Double,
    val minimapFps: Float,
    val teams: List<TeamStats>,
    val players: List<PlayerStats>,
    val frames: List<MinimapFrame>,
)

/** Everything the result screen needs. [result] is null while processing or if the analysis failed. */
data class AnalysisDetail(val summary: AnalysisSummary, val result: AnalysisResult?)
