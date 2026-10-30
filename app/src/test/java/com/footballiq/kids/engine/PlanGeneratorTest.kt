package com.footballiq.kids.engine

import com.footballiq.kids.domain.engine.PlanGenerator
import com.footballiq.kids.domain.model.ContentPack
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Equipment
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.LearningState
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.domain.model.SessionResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanGeneratorTest {

    private val content = FakeContentFactory.content()

    private fun profile(env: Environment = Environment.HOME, equipment: Set<Equipment> = setOf(Equipment.BALL)) =
        PlayerProfile(environments = setOf(env), equipment = equipment, experience = Experience.ZERO)

    private fun state(
        week: Int, doneInWeek: Int, progress: SkillProgress? = null,
        recent: List<SessionResult> = emptyList(),
    ) = LearningState(
        currentWeek = week, sessionsCompletedTotal = 0, sessionsCompletedInWeek = doneInWeek,
        progressBySkill = progress?.let { mapOf(it.skillId to it) } ?: emptyMap(),
        recentSessions = recent,
    )

    @Test
    fun `week 1 session A returns the planned exercise with warmup and cooldown`() {
        val plan = PlanGenerator().generate(profile(), content, state(1, 0))
        assertEquals("A", plan.sessionType)
        assertEquals("ex-w1-a1", plan.exercises.first().id)
        assertNotNull(plan.warmup)
        assertNotNull(plan.cooldown)
    }

    @Test
    fun `session type advances A-B-C with completed sessions`() {
        val b = PlanGenerator().generate(profile(), content, state(1, 1))
        val c = PlanGenerator().generate(profile(), content, state(1, 2))
        assertEquals("B", b.sessionType)
        assertEquals("C", c.sessionType)
    }

    @Test
    fun `fatigue produces an active-rest plan instead of the full session`() {
        val recent = listOf(
            SessionResult(
                sessionId = 1, week = 1, sessionType = "A", skillId = "s0",
                context = Environment.HOME, durationMin = 20, completedAt = System.currentTimeMillis(),
                exerciseResults = listOf(ExerciseResult("ex-w1-a1", "s0", 10, 0.8f)),
                fatigue = FatigueReport.PAIN,
            ),
        )
        val plan = PlanGenerator().generate(profile(), content, state(1, 0, recent = recent))
        assertTrue(plan.exercises.isEmpty())
        assertEquals("استراحت فعال امروز", plan.title)
        assertNotNull(plan.warmup)
    }

    @Test
    fun `field-only exercise is replaced by the home alternative for a home player`() {
        // Week 4 A is a FIELD-only exercise; home alternative ex-w4-alt exists.
        val plan = PlanGenerator().generate(profile(), content, state(4, 0))
        assertTrue(plan.exercises.all { it.environments.contains("HOME") || it.homeVariant != null })
        assertTrue(plan.adjusted)
    }

    @Test
    fun `missing equipment produces a warning`() {
        val plan = PlanGenerator().generate(
            profile(equipment = setOf(Equipment.BALL)),
            content,
            state(2, 0),
        )
        // Week 2 A needs a wall; no WALL equipment -> warning expected
        assertTrue(plan.warnings.isNotEmpty())
    }

    @Test
    fun `rest decision keeps the engine reasons visible`() {
        val plan = PlanGenerator().generate(profile(), content, state(1, 0))
        assertTrue(plan.reasons.isNotEmpty())
    }
}
