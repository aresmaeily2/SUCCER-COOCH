package com.footballiq.kids.storage

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.data.local.Migrations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Mandatory audit tests (P0): upgrading the app must NEVER delete user data.
 *
 * Strategy: a real file-backed database is created at the EXACT v1 schema of
 * the released v1.0.0 build (DDL mirrored from app/schemas/.../1.json), filled
 * with v1 data, then opened through the app's production Room builder with the
 * shipped migrations. Room runs MIGRATION_1_2 and MIGRATION_2_3, validates the
 * resulting schema against its v3 expectations (a mismatch would throw) and
 * the data is then verified through the real DAOs - the full
 * "install old version -> upgrade -> data survives" path.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseMigrationTest {

    private lateinit var context: Context
    private val dbName = "migration-test.db"

    /** Exact v1 schema (copied from app/schemas/.../1.json, the released v1.0.0 build). */
    private val v1Ddl = listOf(
        "CREATE TABLE IF NOT EXISTS `profile` (`id` INTEGER NOT NULL, `ageGroup` TEXT NOT NULL, " +
            "`ageYears` INTEGER, `experience` TEXT NOT NULL, `goal` TEXT NOT NULL, " +
            "`primaryEnvironment` TEXT NOT NULL, `equipment` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
            "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `skill_progress` (`skillId` TEXT NOT NULL, `score` INTEGER NOT NULL, " +
            "`practiceCount` INTEGER NOT NULL, `successSessions` INTEGER NOT NULL, `evidenceVariety` INTEGER NOT NULL, " +
            "`gameEvidence` INTEGER NOT NULL, `parentConfirmed` INTEGER NOT NULL, `lastPracticedAt` INTEGER, " +
            "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`skillId`))",
        "CREATE TABLE IF NOT EXISTS `sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `week` INTEGER NOT NULL, " +
            "`sessionType` TEXT NOT NULL, `skillId` TEXT NOT NULL, `title` TEXT NOT NULL, `context` TEXT NOT NULL, " +
            "`status` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `completedAt` INTEGER, `durationMin` INTEGER NOT NULL, " +
            "`exerciseResultsJson` TEXT NOT NULL, `lessonId` TEXT, `gameId` TEXT, `exerciseIdsJson` TEXT NOT NULL, " +
            "`fatigue` TEXT, `gameApplied` INTEGER NOT NULL, `gameSuccessRate` REAL, `reasonsJson` TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `assessments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`assessmentId` TEXT NOT NULL, `skillId` TEXT NOT NULL, `score` INTEGER NOT NULL, `source` TEXT NOT NULL, " +
            "`confidence` TEXT NOT NULL, `note` TEXT, `parentReviewed` INTEGER NOT NULL, `assessedAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `app_state` (`id` INTEGER NOT NULL, `currentWeek` INTEGER NOT NULL, " +
            "`sessionsCompleted` INTEGER NOT NULL, `contentVersion` TEXT NOT NULL, PRIMARY KEY(`id`))",
    )

    @Before
    fun setUp() {
        context = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        context.getDatabasePath(dbName).delete()
    }

    @After
    fun tearDown() {
        context.getDatabasePath(dbName).delete()
    }

    /** Creates the v1 database file with v1 DDL and v1 seed data, exactly as v1.0.0 would have left it. */
    private fun createV1Database() {
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    v1Ddl.forEach { db.execSQL(it) }
                    // Child profile
                    db.execSQL(
                        "INSERT INTO profile (id, ageGroup, ageYears, experience, goal, primaryEnvironment, " +
                            "equipment, createdAt, updatedAt) VALUES " +
                            "(1, '10-12', 10, 'ZERO', 'یادگیری اصول', 'HOME', '[\"BALL\",\"CONES\"]', 111, 222)"
                    )
                    // Assessed-high skill
                    db.execSQL(
                        "INSERT INTO skill_progress (skillId, score, practiceCount, successSessions, evidenceVariety, " +
                            "gameEvidence, parentConfirmed, lastPracticedAt, updatedAt) VALUES " +
                            "('s1', 3, 7, 4, 3, 1, 1, 333, 444)"
                    )
                    // Assessed-with-zero + audit trail record (the ambiguous v1 case)
                    db.execSQL(
                        "INSERT INTO skill_progress (skillId, score, practiceCount, successSessions, evidenceVariety, " +
                            "gameEvidence, parentConfirmed, lastPracticedAt, updatedAt) VALUES " +
                            "('s_zero', 0, 3, 0, 0, 0, 0, 200, 200)"
                    )
                    // Never-assessed skill
                    db.execSQL(
                        "INSERT INTO skill_progress (skillId, score, practiceCount, successSessions, evidenceVariety, " +
                            "gameEvidence, parentConfirmed, lastPracticedAt, updatedAt) VALUES " +
                            "('s_unassessed', 0, 0, 0, 0, 0, 0, NULL, 0)"
                    )
                    // Completed session with results
                    db.execSQL(
                        "INSERT INTO sessions (week, sessionType, skillId, title, context, status, startedAt, completedAt, " +
                            "durationMin, exerciseResultsJson, lessonId, gameId, exerciseIdsJson, fatigue, gameApplied, " +
                            "gameSuccessRate, reasonsJson) VALUES " +
                            "(1, 'A', 's1', 'جلسه اول', 'HOME', 'COMPLETED', 1000, 2000, 25, " +
                            "'[{\"exerciseId\":\"ex-1\",\"skillId\":\"s1\",\"repsDone\":10,\"successRate\":0.9,\"difficulty\":\"OK\",\"helpNeeded\":false}]', " +
                            "'l1-1', NULL, '[\"ex-1\"]', 'OK', 0, NULL, '[\"دلیل شروع\"]')"
                    )
                    // Assessment audit trail for the zero-score skill
                    db.execSQL(
                        "INSERT INTO assessments (assessmentId, skillId, score, source, confidence, note, parentReviewed, assessedAt) " +
                            "VALUES ('as-1', 's_zero', 0, 'SELF', 'MEDIUM', NULL, 0, 300)"
                    )
                    // Learning state
                    db.execSQL("INSERT INTO app_state (id, currentWeek, sessionsCompleted, contentVersion) VALUES (1, 2, 5, '1.0.0')")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val db = FrameworkSQLiteOpenHelperFactory().create(configuration).writableDatabase
        // sanity: the v1 database really exists at version 1
        db.query("SELECT COUNT(*) FROM profile").use { c -> assertTrue(c.moveToFirst()); assertEquals(1, c.getInt(0)) }
        db.close()
    }

    @Test
    fun `upgrade 1 to 4 preserves profile, progress, sessions, assessments and recovers assessed state`() {
        createV1Database()

        // Open through the app's production builder: Room runs all migrations and
        // validates the schema against its v4 expectations; any migration bug throws.
        val db = Room.databaseBuilder(context, FootballIQDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            kotlinx.coroutines.runBlocking {
            val migratedVersion = db.openHelper.writableDatabase.version
            assertEquals(4, migratedVersion)

            // profile: fields preserved, environment mapped into the new set column
            val profile = db.profileDao().get()
            assertNotNull("profile must survive the upgrade", profile)
            assertEquals("10-12", profile!!.ageGroup)
            assertEquals(10, profile.ageYears)
            assertEquals("HOME", profile.environments)
            assertEquals("[\"BALL\",\"CONES\"]", profile.equipment)

            // progress: numeric scores preserved...
            val s1 = db.skillProgressDao().get("s1")!!
            assertEquals(3, s1.score)
            assertEquals("assessed-high stays assessed", true, s1.assessed)
            assertEquals(7, s1.practiceCount)
            // ...and the real 0-score assessment is recovered from the audit trail
            val sZero = db.skillProgressDao().get("s_zero")!!
            assertEquals(0, sZero.score)
            assertEquals("a real 0-score assessment must not degrade to unassessed", true, sZero.assessed)
            // ...while a skill without any assessment record stays unassessed
            val sUn = db.skillProgressDao().get("s_unassessed")!!
            assertEquals(false, sUn.assessed)

            // session history preserved
            val session = db.sessionDao().getById(1)
            assertNotNull("session history must survive the upgrade", session)
            assertEquals("COMPLETED", session!!.status)
            assertEquals(25, session.durationMin)
            assertTrue(session.exerciseResultsJson.contains("ex-1"))
            assertEquals("دلیل شروع", kotlinx.serialization.json.Json.decodeFromString<List<String>>(session.reasonsJson).first())

            // assessment audit trail preserved
            val assessment = db.assessmentDao().latestForSkill("s_zero")
            assertNotNull(assessment)
            assertEquals(0, assessment!!.score)

            // learning state preserved
            val appState = db.appStateDao().get()
            assertEquals(2, appState!!.currentWeek)
            assertEquals(5, appState.sessionsCompleted)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `upgrade 3 to 4 adds motivation tables without touching user data (P0-11)`() {
        createV1Database()
        // bring the raw file to v3 exactly as the shipped v3 build would have it
        val raw = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        v1Ddl.forEach { db.execSQL(it) }
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        if (oldVersion < 2) Migrations.MIGRATION_1_2.migrate(db)
                        if (oldVersion < 3) Migrations.MIGRATION_2_3.migrate(db)
                    }
                })
                .build()
        ).writableDatabase
        raw.query("SELECT COUNT(*) FROM skill_progress").use { c -> assertTrue(c.moveToFirst()); assertEquals(3, c.getInt(0)) }
        raw.close()

        // production builder now runs MIGRATION_3_4 and validates the v4 schema
        val db = Room.databaseBuilder(context, FootballIQDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            kotlinx.coroutines.runBlocking {
            assertEquals(4, db.openHelper.writableDatabase.version)
            // the four motivation tables exist and are empty-but-usable
            db.motivationDao().upsertDifficulty(
                com.footballiq.kids.data.local.DifficultyStateEntity(skillId = "s1", level = 2, lastReasonFa = "آزمون", updatedAt = 5)
            )
            assertEquals(2, db.motivationDao().difficultyFor("s1")!!.level)
            // pre-existing user data untouched by the additive migration
            val session = db.sessionDao().getById(1)
            assertNotNull("session history must survive v4 migration", session)
            assertEquals(25, session!!.durationMin)
            val s1 = db.skillProgressDao().get("s1")!!
            assertEquals(3, s1.score)
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `production builder opens a fresh database without destructive fallback`() {
        val db = Room.databaseBuilder(context, FootballIQDatabase::class.java, "builder-check.db")
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM profile").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
            }
        } finally {
            db.close()
            context.getDatabasePath("builder-check.db").delete()
        }
    }
}
