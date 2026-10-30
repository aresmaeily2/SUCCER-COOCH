package com.footballiq.kids.engine

import com.footballiq.kids.domain.engine.PromotionPolicy
import com.footballiq.kids.domain.model.Difficulty
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.domain.model.SessionResult
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromotionPolicyTest {

    private val policy = PromotionPolicy()

    private fun session(rate: Float, day: Long) = SessionResult(
        sessionId = day, week = 1, sessionType = "A", skillId = "s1",
        context = Environment.HOME, durationMin = 25,
        completedAt = day * 86_400_000L,
        exerciseResults = listOf(ExerciseResult("ex-2", "s1", 10, rate, Difficulty.OK, false)),
    )

    @Test
    fun `promotes with 70 percent success in two separate sessions plus variety`() {
        val progress = SkillProgress(
            skillId = "s1", score = SkillScore.INDEPENDENT_UNSTABLE,
            assessed = true, evidenceVariety = 2, successSessions = 2,
        )
        val result = policy.evaluate(progress, listOf(session(0.8f, 1), session(0.75f, 3)))
        assertTrue(result.canPromote)
        assertTrue(result.reasonsFa.isNotEmpty())
    }

    @Test
    fun `does not promote with only one qualifying session`() {
        val progress = SkillProgress(
            skillId = "s1", score = SkillScore.INDEPENDENT_UNSTABLE,
            assessed = true, evidenceVariety = 2,
        )
        val result = policy.evaluate(progress, listOf(session(0.9f, 1), session(0.5f, 2)))
        assertFalse(result.canPromote)
        assertTrue(result.missingFa.any { it.contains("جلسه") })
    }

    @Test
    fun `two high scores on the SAME day count as one session`() {
        val progress = SkillProgress(
            skillId = "s1", score = SkillScore.INDEPENDENT_UNSTABLE,
            assessed = true, evidenceVariety = 2,
        )
        val result = policy.evaluate(progress, listOf(session(0.9f, 1), session(0.85f, 1)))
        assertFalse(result.canPromote)
    }

    @Test
    fun `does not promote without context variety and without game evidence`() {
        val progress = SkillProgress(
            skillId = "s1", score = SkillScore.INDEPENDENT_UNSTABLE,
            assessed = true, evidenceVariety = 1, gameEvidence = false,
        )
        val result = policy.evaluate(progress, listOf(session(0.8f, 1), session(0.8f, 3)))
        assertFalse(result.canPromote)
    }

    @Test
    fun `game evidence satisfies the variety requirement`() {
        val progress = SkillProgress(
            skillId = "s1", score = SkillScore.INDEPENDENT_UNSTABLE,
            assessed = true, evidenceVariety = 1, gameEvidence = true,
        )
        val result = policy.evaluate(progress, listOf(session(0.8f, 1), session(0.72f, 3)))
        assertTrue(result.canPromote)
    }

    @Test
    fun `does not promote a skill still needing help`() {
        val progress = SkillProgress(
            skillId = "s1", score = SkillScore.WITH_HELP,
            assessed = true, evidenceVariety = 2,
        )
        val result = policy.evaluate(progress, listOf(session(0.9f, 1), session(0.9f, 3)))
        assertFalse(result.canPromote)
    }
}
