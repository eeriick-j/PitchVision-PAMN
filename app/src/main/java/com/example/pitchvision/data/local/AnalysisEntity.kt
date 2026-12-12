package com.example.pitchvision.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One uploaded analysis. The full result is stored as the JSON document returned by the
 * backend: it is always read as a whole (never queried field by field), so a document
 * column avoids a dozen tables and mappers. List queries skip it, see [AnalysisRow].
 */
@Entity(tableName = "analyses")
data class AnalysisEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String,
    val title: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val engine: String,
    val status: String,
    val progress: Float,
    val error: String?,
    @ColumnInfo(name = "result_json") val resultJson: String?,
)

/** Projection used by the history list. */
data class AnalysisRow(
    val id: String,
    val title: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val engine: String,
    val status: String,
    val progress: Float,
    val error: String?,
)
