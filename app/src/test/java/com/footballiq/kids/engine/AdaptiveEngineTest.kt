package com.footballiq.kids.engine

import com.footballiq.kids.domain.engine.AdaptiveEngine
import com.footballiq.kids.domain.engine.EngineAction
import com.footballiq.kids.domain.model.Difficulty
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.domain.model.SessionResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveEngineTest {

    private val engine = AdaptiveEngine()

    private fun session(
        successRate: Float,
        daysAgo: Long = 1,
        fatigue: FatigueReport = FatigueReport.OK,
        game: Boolean = false,
        gameRate: Float? = null,
    ) = SessionResult(
        sessionId = daysAgo, week = 1, sessionType = "A", skillId = "s0",
        context = Environment.HOME, durationMin = 30,
        completedAt = System.currentTimeMillis() - daysAgo * 86_400_000L,
        exerciseResults = listOf(
            ExerciseResult("ex-1", "s0", 10, successRate, Difficulty.OK, false),
        ),
        fatigue = fatigue, gameApplied = game, gameSuccessRate = gameRate,
    )

    @Test
    fun `rule 1a - never-assessed skill gets introductory practice`() {
        // Default SkillProgress has assessed=false - a real "not assessed" state.
        val decision = engine.decide("s0", SkillProgress(skillId = "s0"), emptyList())
        assertEquals(EngineAction.INTRODUCE, decision.action)
        assertTrue(decision.reasonFa.contains("ارزیابی نشده"))
    }

    @Test
    fun `rule 1b - assessed with score zero is NOT unassessed and leads to simplified practice`() {
        // Audit fix regression test: a real assessment with the lowest score (0 =
        // "cannot perform yet") must produce a DIFFERENT decision than unassessed.
        val assessedZero = SkillProgress(skillId = "s0", score = SkillScore.NOT_YET, assessed = true)
        val decision = engine.decide("s0", assessedZero, emptyList())
        assertEquals(EngineAction.SIMPLIFY_AND_CORRECT, decision.action)
        assertTrue(decision.reasonFa.contains("ارزیابی انجام شده"))
        assertTrue(decision.reasonFa.contains("ساده‌تر"))
    }

    @Test
    fun `rule 6 - pain overrides everything and leads to rest`() {
        val progress = SkillProgress(skillId = "s0", score = SkillScore.RELIABLE, assessed = true)
        val decision = engine.decide("s0", progress, listOf(session(1f, fatigue = FatigueReport.PAIN)))
        assertEquals(EngineAction.REST, decision.action)
        assertTrue(decision.reasonFa.contains("درد"))
    }

    @Test
    fun `rule 6 - tiredness leads to rest`() {
        val progress = SkillProgress(skillId = "s0", score = SkillScore.INDEPENDENT_UNSTABLE, assessed = true)
        val decision = engine.decide("s0", progress, listOf(session(0.9f, fatigue = FatigueReport.TIRED)))
        assertEquals(EngineAction.REST, decision.action)
    }

    @Test
    fun `rule 2 - repeated failures lead to simplification`() {
        val progress = SkillProgress(skillId = "s0", score = SkillScore.WITH_HELP, assessed = true)
        val decision = engine.decide("s0", progress, listOf(session(0.2f, daysAgo = 1), session(0.3f, daysAgo = 2)))
        assertEquals(EngineAction.SIMPLIFY_AND_CORRECT, decision.action)
        assertTrue(decision.reasonFa.contains("ساده‌تر"))
    }

    @Test
    fun `rule 3 - independent but unstable gets consolidation`() {
        val progress = SkillProgress(skillId = "s0", score = SkillScore.INDEPENDENT_UNSTABLE, assessed = true)
        val decision = engine.decide("s0", progress, listOf(session(0.6f)))
        assertEquals(EngineAction.CONSOLIDATE, decision.action)
        assertTrue(decision.reasonFa.contains("تثبیت"))
    }

    @Test
    fun `rule 5 - weak game application gets simpler applied practice`() {
        val progress = SkillProgress(skillId = "s0", score = SkillScore.RELIABLE, assessed = true)
        val decision = engine.decide(
            "s0", progress,
            listOf(session(0.9f, game = false), session(0.2f, game = true, gameRate = 0.2f)),
        )
        assertEquals(EngineAction.SIMPLIFY_APPLIED, decision.action)
        assertTrue(decision.reasonFa.contains("بازی"))
    }

    @Test
    fun `rule 4 - reliable evidence proposes advancement`() {
        val progress = SkillProgress(
            skillId = "s0", score = SkillScore.INDEPENDENT_UNSTABLE,
            assessed = true, evidenceVariety = 2, successSessions = 2,
        )
        val decision = engine.decide("s0", progress, listOf(session(0.8f, daysAgo = 1), session(0.85f, daysAgo = 3)))
        assertEquals(EngineAction.ADVANCE, decision.action)
    }

    @Test
    fun `single lucky session never promotes`() {
        val progress = SkillProgress(
            skillId = "s0", score = SkillScore.INDEPENDENT_UNSTABLE,
            assessed = true, evidenceVariety = 2,
        )
        val decision = engine.decide("s0", progress, listOf(session(0.95f)))
        // One good session is not enough for promotion; the unstable score stays
        // in consolidation instead of advancing.
        assertEquals(EngineAction.CONSOLIDATE, decision.action)
    }

    @Test
    fun `every decision carries a visible Persian reason`() {
        val progress = SkillProgress(skillId = "s0", score = SkillScore.WITH_HELP, assessed = true)
        val decision = engine.decide("s0", progress, listOf(session(0.6f)))
        assertTrue(decision.reasonFa.isNotBlank())
    }
}
