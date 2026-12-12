package com.example.pitchvision.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [UserEntity::class, AnalysisEntity::class], version = 2, exportSchema = false)
abstract class PitchVisionDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    abstract fun analysisDao(): AnalysisDao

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

        @Volatile
        private var instance: PitchVisionDatabase? = null

        fun get(context: Context): PitchVisionDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PitchVisionDatabase::class.java,
                    "pitchvision.db",
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
