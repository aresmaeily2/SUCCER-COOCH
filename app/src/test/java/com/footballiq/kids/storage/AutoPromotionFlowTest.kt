package com.footballiq.kids.storage

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.data.local.SessionEntity
import com.footballiq.kids.data.repo.ExerciseResultItem
import com.footballiq.kids.data.repo.ProfileRepository
import com.footballiq.kids.data.repo.TrainingRepository
import com.footballiq.kids.domain.model.Confidence
import com.footballiq.kids.domain.model.DataSource
import com.footballiq.kids.domain.model.Difficulty
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.domain.model.SkillScore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
 * Audit scenario (Phase 4) — the POSITIVE end-to-end promotion path.
 *
 * The negative gates are covered elsewhere (PromotionPolicyTest: one session,
 * same-day, no variety, WITH_HELP; ProfileSessionFlowTest: lucky session across
 * a restart). This test closes the remaining gap: when ALL policy gates pass,
 * `TrainingRepository.completeSession` must actually promote — bump the score,
 * keep the assessed flag, and write the ENGINE assessment row with the Persian
 * reasons as the audit trail.
 *
 * Determinism: the two qualifying sessions are seeded directly into Room with
 * hand-set `completedAt` values on two distinct calendar days, so the test
 * never depends on Robolectric's wall clock. The third (trigger) session is a
 * real public-API session.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutoPromotionFlowTest {

    private lateinit var context: Context
    private val dbName = "auto-promo-test.db"
    private val json = Json { ignoreUnknownKeys = true }
    private val dayMs = 86_400_000L

    private lateinit var db: FootballIQDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var training: TrainingRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getDatabasePath(dbName).delete()
        openRepositories()
    }

    @After
    fun tearDown() {
        db.close()
        context.getDatabasePath(dbName).delete()
    }

    private fun openRepositories() {
        db = Room.databaseBuilder(context, FootballIQDatabase::class.java, dbName)
            .addMigrations(*com.footballiq.kids.data.local.Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        profiles = ProfileRepository(db.profileDao(), db.skillProgressDao(), db.appStateDao())
        training = TrainingRepository(db)
    }

    private val profile = PlayerProfile(
        environments = setOf(Environment.HOME, Environment.FIELD),
        experience = Experience.ZERO,
    )

    /** Seeds one COMPLETED session row with an explicit timestamp. */
    private suspend fun seededCompletedSession(type: String, completedAt: Long, exerciseId: String) {
        db.sessionDao().insert(
            SessionEntity(
                week = 1, sessionType = type, skillId = "s0", title = "بذر",
                context = "HOME", status = "COMPLETED",
                startedAt = completedAt - 20 * 60_000L, completedAt = completedAt,
                durationMin = 20,
                exerciseResultsJson = json.encodeToString(
                    listOf(ExerciseResultItem(exerciseId, "s0", 10, 0.9f, "OK", false))
                ),
            )
        )
    }

    @Test
    fun `two strong sessions on distinct days promote and write the engine assessment row`() = runBlocking {
        profiles.save(profile, contentVersion = "test", skillIds = listOf("s0"))
        // Real assessment puts the skill at INDEPENDENT_UNSTABLE (score 2).
        training.recordAssessment("as-1", "s0", 2, DataSource.SELF, Confidence.MEDIUM, null)

        val day1 = 1_000L * dayMs
        seededCompletedSession("A", day1, "ex-1")
        seededCompletedSession("B", day1 + dayMs + 3_600_000L, "ex-2")

        // The trigger session goes through the real public API.
        val sessionId = training.startSession(
            week = 1, sessionType = "C", skillId = "s0", title = "تعیین‌کننده",
            context = Environment.HOME, reasons = listOf("تست ارتقا"), lessonId = null,
            gameId = null, exerciseIds = listOf("ex-1"),
        )
        training.saveProgress(
            sessionId,
            listOf(ExerciseResult("ex-1", "s0", 10, 0.95f, Difficulty.EASY, false)),
        )
        val outcome = training.completeSession(sessionId, FatigueReport.OK, 20)

        assertTrue(
            "all promotion gates pass (score 2, ≥70% success on two distinct days, variety 2) " +
                "so the session outcome must be promoted=true",
            outcome.promoted,
        )

        // Score bumped 2 -> 3 (RELIABLE); assessed stays true — the "not assessed"
        // invariant must never be broken by an auto-promotion.
        val s0 = training.allProgress().first { it.skillId == "s0" }
        assertEquals(SkillScore.RELIABLE.value, s0.score.value)
        assertTrue(s0.assessed)

        // Audit trail: the ENGINE assessment row carries the new score and the
        // Persian promotion reasons, distinguishable from child/parent entries.
        val engineRow = db.assessmentDao().observeAll().first()
            .firstOrNull { it.assessmentId == "auto-promotion" && it.skillId == "s0" }
        assertNotNull("auto-promotion must write an ENGINE assessment row", engineRow)
        assertEquals(SkillScore.RELIABLE.value, engineRow!!.score)
        assertEquals(DataSource.ENGINE.id, engineRow.source)
        assertEquals(Confidence.MEDIUM.id, engineRow.confidence)
        assertTrue("promotion reasons must be recorded for explainability", !engineRow.note.isNullOrBlank())
    }

    @Test
    fun `promotion never repeats once the skill is RELIABLE`() = runBlocking {
        profiles.save(profile, contentVersion = "test", skillIds = listOf("s0"))
        training.recordAssessment("as-1", "s0", 2, DataSource.SELF, Confidence.MEDIUM, null)

        val day1 = 2_000L * dayMs
        seededCompletedSession("A", day1, "ex-1")
        seededCompletedSession("B", day1 + dayMs + 3_600_000L, "ex-2")
        val sessionId = training.startSession(
            week = 1, sessionType = "C", skillId = "s0", title = "اول",
            context = Environment.HOME, reasons = listOf(), lessonId = null,
            gameId = null, exerciseIds = listOf("ex-1"),
        )
        training.saveProgress(
            sessionId,
            listOf(ExerciseResult("ex-1", "s0", 10, 0.95f, Difficulty.EASY, false)),
        )
        assertTrue(training.completeSession(sessionId, FatigueReport.OK, 20).promoted)
        assertEquals(SkillScore.RELIABLE.value, training.allProgress().first { it.skillId == "s0" }.score.value)

        // Another excellent session must NOT push beyond RELIABLE (score stays 3,
        // no second auto-promotion row is written).
        seededCompletedSession("A", day1 + 2 * dayMs, "ex-2")
        val sessionId2 = training.startSession(
            week = 1, sessionType = "A", skillId = "s0", title = "دوم",
            context = Environment.HOME, reasons = listOf(), lessonId = null,
            gameId = null, exerciseIds = listOf("ex-1"),
        )
        training.saveProgress(
            sessionId2,
            listOf(ExerciseResult("ex-1", "s0", 10, 1.0f, Difficulty.EASY, false)),
        )
        val outcome2 = training.completeSession(sessionId2, FatigueReport.OK, 20)
        assertEquals("RELIABLE is the ceiling for auto-promotion", false, outcome2.promoted)
        assertEquals(
            SkillScore.RELIABLE.value,
            training.allProgress().first { it.skillId == "s0" }.score.value,
        )
        assertEquals(
            1,
            db.assessmentDao().observeAll().first().count { it.assessmentId == "auto-promotion" },
        )
    }
}
