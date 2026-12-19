package com.example.pitchvision.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [UserEntity::class, AnalysisEntity::class, MatchEntity::class], version = 3, exportSchema = false)
abstract class PitchVisionDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    abstract fun analysisDao(): AnalysisDao

    abstract fun matchDao(): MatchDao

    companion object {
        /** v1 only had `users`; v2 adds the analysis history without touching existing accounts. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `analyses` (" +
                        "`id` TEXT NOT NULL, `user_id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, `engine` TEXT NOT NULL, `status` TEXT NOT NULL, " +
                        "`progress` REAL NOT NULL, `error` TEXT, `result_json` TEXT, PRIMARY KEY(`id`))",
                )
            }
        }

        /** v3 adds the cached football-data.org matches; accounts and analyses are kept. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `matches` (" +
                        "`id` INTEGER NOT NULL, `competition_code` TEXT NOT NULL, `utc_date` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, `matchday` INTEGER, `venue` TEXT, " +
                        "`home_id` INTEGER NOT NULL, `home_name` TEXT NOT NULL, `home_short` TEXT NOT NULL, `home_crest` TEXT, " +
                        "`away_id` INTEGER NOT NULL, `away_name` TEXT NOT NULL, `away_short` TEXT NOT NULL, `away_crest` TEXT, " +
                        "`home_goals` INTEGER, `away_goals` INTEGER, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_matches_competition_code` ON `matches` (`competition_code`)")
            }
        }

        @Volatile
        private var instance: PitchVisionDatabase? = null

        fun get(context: Context): PitchVisionDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PitchVisionDatabase::class.java,
                    "pitchvision.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}
