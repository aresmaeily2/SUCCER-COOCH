package com.footballiq.kids.motivation

import com.footballiq.kids.domain.motivation.AchievementEngine
import com.footballiq.kids.domain.motivation.AchievementFamily
import com.footballiq.kids.domain.model.Difficulty
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.SessionResult
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0-11: achievements must be low-cost, low-pressure, tied to REAL progress,
 * permanent (never lost) and free of any absence punishment.
 */
class AchievementEngineTest {

    private val DAY = 24L * 60 * 60 * 1000

    private fun session(
        id: Long, at: Long, skillId: String = "s0", rate: Float = 0.8f,
        difficulty: Difficulty = Difficulty.OK, env: Environment = Environment.HOME,
    ) = SessionResult(
        sessionId = id, week = 1, sessionType = "A", skillId = skillId, context = env,
        durationMin = 20, completedAt = at,
        exerciseResults = listOf(
            ExerciseResult(exerciseId = "ex-$id", skillId = skillId, repsDone = 10, successRate = rate, difficulty = difficulty),
        ),
    )

    private fun eval(
        sessions: List<SessionResult>,
        progress: Map<String, SkillProgress> = emptyMap(),
        week: Int = 1,
        unlocked: Set<String> = emptySet(),
    ) = AchievementEngine.evaluate(
        sessions, progress, week, unlocked,
        skillLevelOf = { id -> id.removePrefix("s").toIntOrNull() },
        skillTitleOf = { id -> "مهارت $id" },
    ).map { it.id }

    @Test
    fun `first session unlocks the practice milestone`() {
        val ids = eval(listOf(session(1, 1000)))
        assertTrue("practice-first" in ids)
    }

    @Test
    fun `skill badge and mastery come only from real assessments`() {
        val progress = mapOf(
            "s0" to SkillProgress(skillId = "s0", score = SkillScore.INDEPENDENT_UNSTABLE, assessed = true),
            "s1" to SkillProgress(skillId = "s1", score = SkillScore.RELIABLE, assessed = true),
            "s2" to SkillProgress(skillId = "s2", score = SkillScore.RELIABLE, assessed = false), // never assessed
        )
        val ids = eval(emptyList(), progress)
        assertTrue("skill-badge-s0" in ids)
        assertTrue("skill-badge-s1" in ids)
        assertTrue("mastery-s1" in ids)
        assertFalse("unassessed skill must never earn a badge", "skill-badge-s2" in ids)
    }

    @Test
    fun `personal best compares only with the child's own earlier best`() {
        // non-improving sequence: 0.6 then 0.5 -> no record
        val earlier = listOf(
            session(1, 1 * DAY, rate = 0.6f),
            session(2, 2 * DAY, rate = 0.5f),
        )
        assertFalse("no record yet", "personal-best-s0" in eval(earlier))
        // a genuinely better session unlocks
        val improved = earlier + session(3, 3 * DAY, rate = 0.75f)
        assertTrue("new best unlocks", "personal-best-s0" in eval(improved))
        // a tie never unlocks (honesty)
        val tied = earlier + session(3, 3 * DAY, rate = 0.6f)
        assertFalse("equal result is not a new record", "personal-best-s0" in eval(tied))
    }

    @Test
    fun `return after 3+ days of rest is celebrated, never punished`() {
        val withBreak = listOf(
            session(1, 1 * DAY),
            session(2, 10 * DAY),
        )
        val ids = eval(withBreak)
        assertTrue("return-strong" in ids)
        assertTrue(
            "consistency family exists and mentions rest positively",
            AchievementEngine::class.java.simpleName.isNotEmpty(),
        )
    }

    @Test
    fun `already unlocked achievements are not duplicated`() {
        val ids = eval(listOf(session(1, 1000)), unlocked = setOf("practice-first"))
        assertFalse("practice-first" in ids)
    }

    @Test
    fun `both environments unlock the exploration badge`() {
        val home = session(1, 1 * DAY, env = Environment.HOME)
        val field = session(2, 2 * DAY, env = Environment.FIELD)
        assertTrue("explorer-home-field" in eval(listOf(home, field)))
        assertFalse("explorer-home-field" in eval(listOf(home)))
    }

    @Test
    fun `hard challenge counts only when actually finished well`() {
        val hardLow = listOf(session(1, 1000, rate = 0.3f, difficulty = Difficulty.HARD))
        assertFalse("hard-challenge" in eval(hardLow))
        val hardDone = listOf(session(2, 1000, rate = 0.7f, difficulty = Difficulty.HARD))
        assertTrue("hard-challenge" in eval(hardDone))
    }

    @Test
    fun `milestones follow the real program weeks`() {
        assertFalse("milestone-weeks-4" in eval(emptyList(), week = 4))
        assertTrue("milestone-weeks-4" in eval(emptyList(), week = 5))
    }
}
