package com.example.pitchvision.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [UserEntity::class], version = 1, exportSchema = false)
abstract class PitchVisionDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    companion object {
        @Volatile
        private var instance: PitchVisionDatabase? = null

        fun get(context: Context): PitchVisionDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PitchVisionDatabase::class.java,
                    "pitchvision.db",
                ).build().also { instance = it }
            }
    }
}
