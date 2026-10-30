package com.footballiq.kids.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        SkillProgressEntity::class,
        SessionEntity::class,
        AssessmentEntity::class,
        AppStateEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class FootballIQDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun skillProgressDao(): SkillProgressDao
    abstract fun sessionDao(): SessionDao
    abstract fun assessmentDao(): AssessmentDao
    abstract fun appStateDao(): AppStateDao

    companion object {
        fun build(context: Context): FootballIQDatabase =
            Room.databaseBuilder(context, FootballIQDatabase::class.java, "football_iq_kids.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
