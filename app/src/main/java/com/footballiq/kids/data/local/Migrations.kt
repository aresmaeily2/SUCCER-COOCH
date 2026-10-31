package com.footballiq.kids.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Database migrations. Destructive fallback is NOT used anywhere: user data
 * (child profile, progress, session history) must survive every upgrade.
 */
object Migrations {

    /**
     * v1 -> v2 (audit fix P0 - assessment semantics):
     * "assessed with score 0" must not be conflated with "never assessed".
     * Adds an explicit `assessed` flag to skill_progress and recovers evidence
     * from the v1 data:
     *  - rows whose score is 1..3 were necessarily real assessments;
     *  - a stored 0 is ambiguous (default or a real 0-score assessment), so the
     *    immutable `assessments` audit trail is used: any skill with at least
     *    one assessment record is restored as assessed.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE skill_progress ADD COLUMN assessed INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE skill_progress SET assessed = 1 WHERE score > 0")
            db.execSQL(
                "UPDATE skill_progress SET assessed = 1 WHERE EXISTS (" +
                    "SELECT 1 FROM assessments WHERE assessments.skillId = skill_progress.skillId)"
            )
        }
    }

    /**
     * v2 -> v3 (audit fix P0 - training environments):
     * The profile must support HOME and FIELD at the same time. Room cannot
     * rename columns portably at minSdk 26, so the single-row table is rebuilt
     * and every value (including the old single environment) is carried over.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `profile_new` (`id` INTEGER NOT NULL, " +
                    "`ageGroup` TEXT NOT NULL, `ageYears` INTEGER, `experience` TEXT NOT NULL, " +
                    "`goal` TEXT NOT NULL, `environments` TEXT NOT NULL, `equipment` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            // Old installs had exactly one environment; it becomes the (single) set.
            db.execSQL(
                "INSERT INTO `profile_new` (`id`,`ageGroup`,`ageYears`,`experience`,`goal`,`environments`,`equipment`,`createdAt`,`updatedAt`) " +
                    "SELECT `id`,`ageGroup`,`ageYears`,`experience`,`goal`,`primaryEnvironment`,`equipment`,`createdAt`,`updatedAt` FROM `profile`"
            )
            db.execSQL("DROP TABLE `profile`")
            db.execSQL("ALTER TABLE `profile_new` RENAME TO `profile`")
        }
    }

    /**
     * v3 -> v4 (P0-11 motivation & progress engine): purely additive.
     * Four new tables (adaptive difficulty, track snapshots, achievement
     * unlocks, motivation event log). No existing column/table changes, so
     * user data is untouched by definition.
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `difficulty_state` (`skillId` TEXT NOT NULL, " +
                    "`level` INTEGER NOT NULL DEFAULT 1, `lastReasonFa` TEXT NOT NULL DEFAULT '', " +
                    "`updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`skillId`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `track_snapshot` (`trackId` TEXT NOT NULL, " +
                    "`value` INTEGER NOT NULL DEFAULT 0, `explainFa` TEXT NOT NULL DEFAULT '[]', " +
                    "`updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`trackId`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `achievement_unlock` (`achievementId` TEXT NOT NULL, " +
                    "`titleFa` TEXT NOT NULL DEFAULT '', `family` TEXT NOT NULL DEFAULT '', " +
                    "`unlockedAt` INTEGER NOT NULL, PRIMARY KEY(`achievementId`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `motivation_event` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`kind` TEXT NOT NULL, `refId` TEXT NOT NULL DEFAULT '', `createdAt` INTEGER NOT NULL, " +
                    "`payloadJson` TEXT NOT NULL DEFAULT '')"
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
}
