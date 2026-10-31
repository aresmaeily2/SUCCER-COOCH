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
        DifficultyStateEntity::class,
        TrackSnapshotEntity::class,
        AchievementUnlockEntity::class,
        MotivationEventEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class FootballIQDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun skillProgressDao(): SkillProgressDao
    abstract fun sessionDao(): SessionDao
    abstract fun assessmentDao(): AssessmentDao
    abstract fun appStateDao(): AppStateDao
    abstract fun motivationDao(): MotivationDao

    companion object {
        /**
         * Build with explicit migrations only. `fallbackToDestructiveMigration`
         * is deliberately NOT used (audit P0): an unknown schema must fail loudly,
         * never silently wipe the child's data.
         */
        fun build(context: Context): FootballIQDatabase =
            Room.databaseBuilder(context, FootballIQDatabase::class.java, "football_iq_kids.db")
                .addMigrations(*Migrations.ALL)
                .build()
    }
}
