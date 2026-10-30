package com.footballiq.kids.storage

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.data.repo.ProfileRepository
import com.footballiq.kids.data.repo.TrainingRepository
import com.footballiq.kids.domain.engine.PlanGenerator
import com.footballiq.kids.domain.engine.SessionResume
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.PlayerProfile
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
 * P0-6 fix tests (finding F-3), on a real file-backed Room database.
 * "Closing the app" is simulated by building fresh repository instances over
 * the same file - exactly what happens after a process kill.
 *
 * Covered behaviour:
 *  - an interrupted session keeps every saved step result
 *  - reopening lands the child on the FIRST step without a saved result
 *  - a conscious restart clears step results (never happens automatically)
 *  - completing the session keeps all results and closes the active session
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionResumeFlowTest {

    private lateinit var context: Context
    private val dbName = "resume-test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getDatabasePath(dbName).delete()
    }

    @After
    fun tearDown() {
        context.getDatabasePath(dbName).delete()
    }

    private fun openTraining(): TrainingRepository {
        val db = Room.databaseBuilder(context, FootballIQDatabase::class.java, dbName)
            .addMigrations(*com.footballiq.kids.data.local.Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        return TrainingRepository(db)
    }

    private val exercises = listOf("ex-1", "ex-2", "ex-3")

    private fun startPausedSession(training: TrainingRepository): Long = runBlocking {
        val id = training.startSession(
            week = 1, sessionType = "A", skillId = "s0", title = "جلسه آزمون",
            context = Environment.HOME, reasons = listOf("تست"),
            lessonId = null, gameId = "g-1", exerciseIds = exercises,
        )
        // The child does the warm-up and the first exercise, then the app dies.
        training.saveProgress(
            id,
            listOf(
                result(PlanGenerator.WARMUP_ID, 0.9f),
                result("ex-1", 0.8f),
            ),
        )
        id
    }

    private fun result(exerciseId: String, rate: Float) = ExerciseResult(
        exerciseId = exerciseId, skillId = "s0", repsDone = 8,
        successRate = rate, difficulty = com.footballiq.kids.domain.model.Difficulty.OK, helpNeeded = false,
    )

    @Test
    fun `abrupt exit keeps saved results and reopening lands on the first missing step`() = runBlocking {
        val training = openTraining()
        val sessionId = startPausedSession(training)

        // ---- app process dies; a fresh instance opens the same DB file ----
        val reopened = openTraining()
        val active = reopened.activeSession()
        assertNotNull("interrupted session must still be active", active)
        assertEquals(sessionId, active!!.id)
        assertEquals(2, active.exerciseResultsJson.count { it == '{' }.let { jsonItems(active) }.size)

        val landingStep = SessionResume.firstIncompleteStepIndex(
            warmupId = PlanGenerator.WARMUP_ID,
            exerciseIds = jsonExerciseIds(active.exerciseIdsJson),
            gameId = active.gameId,
            cooldownId = PlanGenerator.COOLDOWN_ID,
            savedExerciseIds = jsonItems(active).map { it.exerciseId }.toSet(),
            gameApplied = active.gameApplied,
        )
        // 0 warm-up (saved), 1 ex-1 (saved), 2 ex-3? no - ex-2 is the next missing
        assertEquals("must land on ex-2, not on the warm-up", 2, landingStep)
        Unit
    }

    @Test
    fun `conscious restart clears step results and lands back on step 0`() = runBlocking {
        val training = openTraining()
        val sessionId = startPausedSession(training)

        training.restartSession(sessionId)

        // fresh view = what the UI reads after restart
        val active = openTraining().activeSession()!!
        assertTrue("results must be empty after an explicit restart", jsonItems(active).isEmpty())
        assertFalse("game evidence must be cleared too", active.gameApplied)

        val landingStep = SessionResume.firstIncompleteStepIndex(
            warmupId = PlanGenerator.WARMUP_ID,
            exerciseIds = jsonExerciseIds(active.exerciseIdsJson),
            gameId = active.gameId,
            cooldownId = PlanGenerator.COOLDOWN_ID,
            savedExerciseIds = emptySet(),
            gameApplied = active.gameApplied,
        )
        assertEquals(0, landingStep)
        Unit
    }

    @Test
    fun `resume then complete keeps every result and closes the session`() = runBlocking {
        val training = openTraining()
        val sessionId = startPausedSession(training)

        // child finishes ex-2, ex-3 and the game after reopening
        val reopened = openTraining()
        val active = reopened.activeSession()!!
        val savedBefore = jsonItems(active)
        assertEquals(2, savedBefore.size)

        reopened.saveProgress(
            sessionId,
            savedBefore.map {
                ExerciseResult(
                    it.exerciseId, it.skillId, it.repsDone, it.successRate,
                    com.footballiq.kids.domain.model.Difficulty.from(it.difficulty), it.helpNeeded,
                )
            } + listOf(result("ex-2", 0.75f), result("ex-3", 0.8f)),
            gameApplied = true, gameSuccessRate = 0.7f,
        )
        val outcome = reopened.completeSession(sessionId, FatigueReport.OK, durationMin = 25)

        assertNull("session must be closed after completion", reopened.activeSession())
        assertEquals(1, reopened.learningState(1).sessionsCompletedTotal)
        assertTrue("session success must reflect all four saved steps", outcome.successRate >= 0.7f)
        Unit
    }

    // ---------- json helpers (mirror the ViewModel parsing) ----------

    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    @kotlinx.serialization.Serializable
    private data class Item(
        val exerciseId: String,
        val skillId: String,
        val repsDone: Int = 0,
        val successRate: Float = 0f,
        val difficulty: String = "OK",
        val helpNeeded: Boolean = false,
    )

    private fun jsonItems(entity: com.footballiq.kids.data.local.SessionEntity): List<Item> =
        json.decodeFromString<List<Item>>(entity.exerciseResultsJson)

    private fun jsonExerciseIds(raw: String): List<String> =
        json.decodeFromString<List<String>>(raw)
}
