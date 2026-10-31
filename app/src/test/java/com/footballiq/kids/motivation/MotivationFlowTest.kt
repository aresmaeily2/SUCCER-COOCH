package com.footballiq.kids.motivation

import com.footballiq.kids.AppContainer
import com.footballiq.kids.data.repo.SettingsRepository
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.FatigueReport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P0-11: the real integration path - a real session completed through the
 * real TrainingRepository, then the MotivationRepository hook computes tracks,
 * unlocks achievements, stores difficulty and produces the coach finale.
 * Uses the production AppContainer (no mocks) - same convention as the
 * parent-auth tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MotivationFlowTest {

    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        runBlocking {
            SettingsRepository(context).wipeAll()
            val fresh = AppContainer(context)
            fresh.trainingRepository.deleteEverything()
            fresh.profileRepository.deleteEverything()
            fresh.motivationRepository.deleteEverything()
        }
        container = AppContainer(context)
    }

    private val forbidden = listOf("ضعیف", "شکست خوردی", "تنبل", "دیر آمدی", "دیگران", "شرمنده")

    private fun content() = runBlocking { container.contentRepository.load() }

    private fun seedProfileAndCompleteSession(successRate: Float): Long {
        val content = content()
        runBlocking {
            container.profileRepository.save(
                com.footballiq.kids.domain.model.PlayerProfile(
                    ageGroup = "10-12",
                    experience = com.footballiq.kids.domain.model.Experience.ZERO,
                    environments = setOf(Environment.HOME),
                    equipment = setOf(com.footballiq.kids.domain.model.Equipment.BALL),
                ),
                content.contentVersion,
                content.skills.map { it.id },
            )
        }
        val appState = runBlocking { container.profileRepository.ensureAppState(content.contentVersion) }
        val sessionId = runBlocking {
            container.trainingRepository.startSession(
                week = appState.currentWeek, sessionType = "A",
                skillId = content.skills.first().id, title = "جلسه آزمون",
                context = Environment.HOME, reasons = listOf("آزمون"),
                lessonId = null, gameId = null,
                exerciseIds = listOf("ex-1"),
            )
        }
        runBlocking {
            container.trainingRepository.saveProgress(
                sessionId,
                listOf(
                    com.footballiq.kids.domain.model.ExerciseResult(
                        exerciseId = "ex-1", skillId = content.skills.first().id,
                        repsDone = 10, successRate = successRate,
                        difficulty = com.footballiq.kids.domain.model.Difficulty.OK, helpNeeded = false,
                    )
                ),
            )
        }
        runBlocking { container.trainingRepository.completeSession(sessionId, FatigueReport.OK, 25) }
        return sessionId
    }

    @Test
    fun `a completed session produces tracks, achievements, difficulty and an honest coach finale`() {
        val content = content()
        val levelOf = content.skills.associate { it.id to it.level }
        val titleOf = content.skills.associate { it.id to it.title }
        val sessionId = seedProfileAndCompleteSession(successRate = 0.85f)

        val outcome = runBlocking {
            container.motivationRepository.onSessionCompleted(
                sessionId, promoted = false,
                skillLevelOf = { levelOf[it] },
                skillTitleOf = { id -> titleOf[id] ?: id },
            )
        }

        // tracks: real values with explainable reasons
        assertTrue(outcome.tracks.effort.value > 0)
        assertTrue(outcome.tracks.all.all { it.explainFa.isNotEmpty() })
        // achievement: the first completed session
        assertTrue(outcome.newlyUnlocked.any { it.id == "practice-first" })
        // persisted
        runBlocking {
            assertTrue(container.motivationRepository.unlockedAchievements().any { it.achievementId == "practice-first" })
            assertNotNull(container.motivationRepository.observeTracks())
        }
        // coach finale: non-blank, no forbidden phrases
        assertTrue(outcome.finalMessage.text.isNotBlank())
        forbidden.forEach { assertFalse(it in outcome.finalMessage.text) }
        // difficulty state now exists for the session skill
        val skillId = content.skills.first().id
        runBlocking {
            assertNotNull(container.motivationRepository.difficultyFor(skillId))
        }
    }

    @Test
    fun `a weak completed session still gets supportive - not shaming - feedback`() {
        val content = content()
        val levelOf = content.skills.associate { it.id to it.level }
        val titleOf = content.skills.associate { it.id to it.title }
        val sessionId = seedProfileAndCompleteSession(successRate = 0.2f)

        val outcome = runBlocking {
            container.motivationRepository.onSessionCompleted(
                sessionId, promoted = false,
                skillLevelOf = { levelOf[it] },
                skillTitleOf = { id -> titleOf[id] ?: id },
            )
        }
        forbidden.forEach { assertFalse(it in outcome.finalMessage.text) }
        // persistence track must still credit finishing a hard session
        assertTrue(outcome.tracks.persistence.value > 0)
    }

    @Test
    fun `home snapshot delivers journey, tracks and greeting`() {
        val content = content()
        val levelOf = content.skills.associate { it.id to it.level }
        val titleOf = content.skills.associate { it.id to it.title }
        seedProfileAndCompleteSession(0.9f)
        val snapshot = runBlocking {
            container.motivationRepository.homeSnapshot(
                skillLevelOf = { levelOf[it] },
                skillTitleOf = { id -> titleOf[id] ?: id },
            )
        }
        assertEquals(com.footballiq.kids.domain.motivation.JourneyStage.ROOKIE, snapshot.journey.currentStage)
        assertTrue(snapshot.greeting.text.isNotBlank())
        assertTrue(snapshot.achievements.isNotEmpty())
    }

    @Test
    fun `deleteEverything clears the motivation tables`() {
        val content = content()
        val levelOf = content.skills.associate { it.id to it.level }
        val titleOf = content.skills.associate { it.id to it.title }
        val sessionId = seedProfileAndCompleteSession(0.9f)
        runBlocking {
            container.motivationRepository.onSessionCompleted(
                sessionId, false, skillLevelOf = { levelOf[it] }, skillTitleOf = { id -> titleOf[id] ?: id },
            )
        }
        runBlocking { container.motivationRepository.deleteEverything() }
        runBlocking {
            assertTrue(container.motivationRepository.unlockedAchievements().isEmpty())
        }
    }
}
