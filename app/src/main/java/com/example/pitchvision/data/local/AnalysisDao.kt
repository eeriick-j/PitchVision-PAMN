package com.example.pitchvision.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AnalysisDao {
    @Query(
        "SELECT id, title, created_at, engine, status, progress, error FROM analyses " +
            "WHERE user_id = :userId ORDER BY created_at DESC",
    )
    fun observeAll(userId: String): Flow<List<AnalysisRow>>

    @Query("SELECT * FROM analyses WHERE id = :id LIMIT 1")
    fun observe(id: String): Flow<AnalysisEntity?>

    @Query(
        "SELECT id, title, created_at, engine, status, progress, error FROM analyses " +
            "WHERE user_id = :userId AND status = 'PROCESSING'",
    )
    suspend fun pending(userId: String): List<AnalysisRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AnalysisEntity)

    @Query("UPDATE analyses SET progress = :progress WHERE id = :id")
    suspend fun setProgress(id: String, progress: Float)

    @Query("UPDATE analyses SET status = 'DONE', progress = 1, error = NULL, result_json = :json WHERE id = :id")
    suspend fun complete(id: String, json: String)

    @Query("UPDATE analyses SET status = 'FAILED', error = :error WHERE id = :id")
    suspend fun fail(id: String, error: String)

    @Query("DELETE FROM analyses WHERE id = :id")
    suspend fun delete(id: String)
}
