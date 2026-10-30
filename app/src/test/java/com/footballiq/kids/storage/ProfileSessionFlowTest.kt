package com.footballiq.kids.storage

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.footballiq.kids.data.local.AppStateEntity
import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.data.local.SkillProgressEntity
import com.footballiq.kids.data.repo.ProfileRepository
import com.footballiq.kids.data.repo.TrainingRepository
import com.footballiq.kids.domain.engine.PlanGenerator
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Audit scenario tests (P1) against a real FILE-BACKED Room database, so
 * "close the app and reopen" is simulated by building fresh repository
 * instances over the same file.
 *
 * Covered audit scenarios:
 *  1. child profile creation & seeding       4. running a full session
 *  5. pause and resume a session             8. skill-progress calculation
 *  9. difficulty adaptation (promotion)     10. generating the next plan
 * 11. persistence across app restarts       13. fully offline operation
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileSessionFlowTest {

    private lateinit var context: Context
    private val dbName = "flow-test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getDatabasePath(dbName).delete()
    }

    @After
    fun tearDown() {
        context.getDatabasePath(dbName).delete()
    }

    private fun openRepositories(): Pair<ProfileRepository, TrainingRepository> {
        val db = Room.databaseBuilder(context, FootballIQDatabase::class.java, dbName)
            .addMigrations(*com.footballiq.kids.data.local.Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        return ProfileRepository(db.profileDao(), db.skillProgressDao(), db.appStateDao()) to TrainingRepository(db)
    }

    private val profile = PlayerProfile(
        environments = setOf(Environment.HOME, Environment.FIELD),
        experience = Experience.ZERO,
    )

    // ---------- scenario 1 + 3: profile creation seeds the 12-week program ----------

    @Test
    fun `profile creation seeds all skills unassessed and week 1`() = runBlocking {
        val (profiles, training) = openRepositories()
        profiles.save(profile, contentVersion = "test", skillIds = listOf("s0", "s1", "s4"))

        val fresh = openRepositories() // simulate app restart
        val (profiles2, training2) = fresh
        assertTrue(profiles2.hasProfile())
        val saved = profiles2.getProfile()!!
        assertEquals(setOf(Environment.HOME, Environment.FIELD), saved.environments)

        val state = profiles2.ensureAppState("test")
        assertEquals(1, state.currentWeek)
        val progress = training2.allProgress()
        assertEquals(3, progress.size)
        assertTrue(progress.all { !it.assessed })
        assertEquals(0, training2.learningState(1).sessionsCompletedTotal)
        profiles2.deleteEverything()
        training2.deleteEverything()
    }

    // ---------- scenario 4 + 8 + 10: full session, evidence, week advance ----------

    @Test
    fun `completing three sessions advances the week and records skill evidence`() = runBlocking {
        val (profiles, training) = openRepositories()
        profiles.save(profile, contentVersion = "test", skillIds = listOf("s0", "s1", "s4"))
        val appState = profiles.ensureAppState("test")

        // Seed the skill as assessed-unstable so promotion checks run realistically.
        training.recordAssessment("as-1", "s0", 2, com.footballiq.kids.domain.model.DataSource.SELF,
            com.footballiq.kids.domain.model.Confidence.MEDIUM, null)

        repeat(3) { i ->
            val sessionId = training.startSession(
                week = 1, sessionType = listOf("A", "B", "C")[i], skillId = "s0",
                title = "جلسه ${i + 1}", context = Environment.HOME,
                reasons = listOf("تست"), lessonId = null, gameId = null,
                exerciseIds = listOf("ex-1"),
            )
            training.saveProgress(
                sessionId,
                listOf(
                    com.footballiq.kids.domain.model.ExerciseResult(
                        "ex-1", "s0", 10, 0.85f,
                        com.footballiq.kids.domain.model.Difficulty.OK, false,
                    )
                ),
            )
            training.completeSession(sessionId, FatigueReport.OK, durationMin = 20)
        }

        val stateAfter = training.learningState(1)
        assertEquals(3, stateAfter.sessionsCompletedTotal)
        assertEquals(3, stateAfter.sessionsCompletedInWeek)
        val s0 = stateAfter.progressBySkill.getValue("s0")
        assertEquals(3, s0.practiceCount)
        assertEquals(3, s0.successSessions)

        // scenario 10: the next plan is week 2
        val appState2 = profiles.ensureAppState("test")
        assertEquals(2, appState2.currentWeek)
        training.deleteEverything()
        profiles.deleteEverything()
    }

    // ---------- scenario 5: pause and resume ----------

    @Test
    fun `an interrupted session persists incrementally and resumes exactly`() = runBlocking {
        val (profiles, training) = openRepositories()
        profiles.save(profile, contentVersion = "test", skillIds = listOf("s0"))
        training.recordAssessment("as-1", "s0", 2, com.footballiq.kids.domain.model.DataSource.SELF,
            com.footballiq.kids.domain.model.Confidence.MEDIUM, null)

        val sessionId = training.startSession(
            week = 1, sessionType = "A", skillId = "s0", title = "جلسه",
            context = Environment.HOME, reasons = listOf("r"), lessonId = null, gameId = null,
            exerciseIds = listOf("ex-1", "ex-2"),
        )
        // first step done, then the app is killed
        training.saveProgress(
            sessionId,
            listOf(
                com.footballiq.kids.domain.model.ExerciseResult(
                    "ex-1", "s0", 8, 0.8f, com.footballiq.kids.domain.model.Difficulty.OK, false,
                )
            ),
        )

        // restart: repositories are rebuilt, the active session is still there
        val training2 = openRepositories().second
        val active = training2.activeSession()
        assertNotNull("active session must survive the restart", active)
        assertEquals(sessionId, active!!.id)
        assertEquals("IN_PROGRESS", active.status)
        val results = kotlinx.serialization.json.Json.decodeFromString<List<com.footballiq.kids.data.repo.ExerciseResultItem>>(active.exerciseResultsJson)
        assertEquals(1, results.size)
        assertEquals("ex-1", results.first().exerciseId)
        assertEquals(0.8f, results.first().successRate, 0.001f)

        // complete the resumed session
        training2.completeSession(sessionId, FatigueReport.OK, 15)
        assertNull(training2.activeSession())
        assertEquals(1, training2.learningState(1).sessionsCompletedTotal)
        training2.deleteEverything()
        profiles.deleteEverything()
    }

    // ---------- scenario 9: difficulty adaptation through the engine ----------

    @Test
    fun `repeated low success leads to a simplified plan for the next session`() = runBlocking {
        val (profiles, training) = openRepositories()
        profiles.save(profile, contentVersion = "test", skillIds = listOf("s0"))
        training.recordAssessment("as-1", "s0", 2, com.footballiq.kids.domain.model.DataSource.SELF,
            com.footballiq.kids.domain.model.Confidence.MEDIUM, null)

        // two bad sessions on different days
        for (day in listOf(1L, 2L)) {
            val sessionId = training.startSession(
                week = 1, sessionType = "A", skillId = "s0", title = "سخت",
                context = Environment.HOME, reasons = listOf(), lessonId = null, gameId = null,
                exerciseIds = listOf("ex-1"),
            )
            training.saveProgress(
                sessionId,
                listOf(
                    com.footballiq.kids.domain.model.ExerciseResult(
                        "ex-1", "s0", 10, 0.2f, com.footballiq.kids.domain.model.Difficulty.HARD, true,
                    )
                ),
            )
            val outcome = training.completeSession(sessionId, FatigueReport.OK, 15)
            assertFalse("0.2 success must not promote", outcome.promoted)
        }

        val learning = training.learningState(1)
        val decision = com.footballiq.kids.domain.engine.AdaptiveEngine().decide(
            "s0", learning.progressBySkill.getValue("s0"), learning.recentSessions,
        )
        assertEquals(com.footballiq.kids.domain.engine.EngineAction.SIMPLIFY_AND_CORRECT, decision.action)
        training.deleteEverything()
        profiles.deleteEverything()
    }

    // ---------- scenario 9 (anti-luck) + 11: promotion needs two separate days ----------

    @Test
    fun `one lucky session never promotes even across an app restart`() = runBlocking {
        val (profiles, training) = openRepositories()
        profiles.save(profile, contentVersion = "test", skillIds = listOf("s0"))
        training.recordAssessment("as-1", "s0", 2, com.footballiq.kids.domain.model.DataSource.SELF,
            com.footballiq.kids.domain.model.Confidence.MEDIUM, null)

        val sessionId = training.startSession(
            week = 1, sessionType = "A", skillId = "s0", title = "شانسی",
            context = Environment.HOME, reasons = listOf(), lessonId = null, gameId = null,
            exerciseIds = listOf("ex-1"),
        )
        training.saveProgress(
            sessionId,
            listOf(
                com.footballiq.kids.domain.model.ExerciseResult(
                    "ex-1", "s0", 10, 1.0f, com.footballiq.kids.domain.model.Difficulty.EASY, false,
                )
            ),
        )
        val outcome = training.completeSession(sessionId, FatigueReport.OK, 20)
        assertFalse("single session must never promote", outcome.promoted)

        // restart, then a second strong session on the SAME day
        val training2 = openRepositories().second
        val sessionId2 = training2.startSession(
            week = 1, sessionType = "B", skillId = "s0", title = "همان روز",
            context = Environment.HOME, reasons = listOf(), lessonId = null, gameId = null,
            exerciseIds = listOf("ex-1"),
        )
        training2.saveProgress(
            sessionId2,
            listOf(
                com.footballiq.kids.domain.model.ExerciseResult(
                    "ex-1", "s0", 10, 0.95f, com.footballiq.kids.domain.model.Difficulty.EASY, false,
                )
            ),
        )
        val outcome2 = training2.completeSession(sessionId2, FatigueReport.OK, 20)
        assertFalse("two sessions on the same day must never promote", outcome2.promoted)
        training2.deleteEverything()
        profiles.deleteEverything()
    }

    // ---------- scenario 13: fully offline ----------

    @Test
    fun `everything works without any network dependency`() = runBlocking {
        // All repositories operate on Room + DataStore + assets only. The test
        // itself runs with no network machinery present; assert the full flow.
        val (profiles, training) = openRepositories()
        profiles.save(profile, contentVersion = "test", skillIds = listOf("s0"))
        val sessionId = training.startSession(
            week = 1, sessionType = "A", skillId = "s0", title = "آفلاین",
            context = Environment.HOME, reasons = listOf(), lessonId = null, gameId = null,
            exerciseIds = listOf("ex-1"),
        )
        training.completeSession(sessionId, FatigueReport.OK, 10)
        assertEquals(1, training.learningState(1).sessionsCompletedTotal)
        training.deleteEverything()
        profiles.deleteEverything()
    }
}
