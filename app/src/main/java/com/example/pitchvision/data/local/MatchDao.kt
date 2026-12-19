package com.example.pitchvision.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Abstract class (not an interface) so [replaceCompetition] can run as one transaction. */
@Dao
abstract class MatchDao {
    @Query("SELECT * FROM matches WHERE competition_code = :code ORDER BY utc_date")
    abstract fun observe(code: String): Flow<List<MatchEntity>>

    @Query("SELECT MAX(updated_at) FROM matches WHERE competition_code = :code")
    abstract suspend fun lastUpdated(code: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(matches: List<MatchEntity>)

    @Query("DELETE FROM matches WHERE competition_code = :code")
    abstract suspend fun deleteCompetition(code: String)

    /** Swaps the cached season atomically, so the screen never sees it half updated. */
    @Transaction
    open suspend fun replaceCompetition(code: String, matches: List<MatchEntity>) {
        deleteCompetition(code)
        insertAll(matches)
    }
}
