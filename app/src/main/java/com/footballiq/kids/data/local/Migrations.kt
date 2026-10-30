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

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
