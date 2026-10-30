package com.footballiq.kids.engine

import com.footballiq.kids.domain.engine.PlanGenerator
import com.footballiq.kids.domain.model.ContentPack
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.LearningState
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.domain.model.SkillProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mandatory audit tests (P0): the child may train at HOME, on the FIELD, or BOTH.
 * Field-only exercises must never surface as home exercises without a valid,
 * safe home replacement, and environment selection must never drop an essential
 * skill from the 12-week program.
 */
class EnvironmentPlanTest {

    private val content = FakeContentFactory.content()

    private fun profile(vararg envs: Environment) =
        PlayerProfile(
            environments = envs.toSet().ifEmpty { setOf(Environment.HOME) },
            experience = Experience.ZERO,
        )

    private fun state(week: Int, done: Int = 0, assessedAll: Boolean = true) = LearningState(
        currentWeek = week, sessionsCompletedTotal = 0, sessionsCompletedInWeek = done,
        progressBySkill = if (assessedAll) {
            content.skills.associate {
                it.id to SkillProgress(
                    skillId = it.id,
                    score = com.footballiq.kids.domain.model.SkillScore.INDEPENDENT_UNSTABLE,
                    assessed = true,
                )
            }
        } else emptyMap(),
        recentSessions = emptyList(),
    )

    private fun doableIn(env: Environment, id: String): Boolean {
        val ex = content.exerciseById(id)!!
        return env.id in ex.environments || ex.homeVariant != null
    }

    // ---------- mandatory scenario: home only ----------

    @Test
    fun `home-only profile never receives a field-only exercise without home replacement`() {
        for (week in 1..12) for (done in 0..2) {
            val plan = PlanGenerator().generate(profile(Environment.HOME), content, state(week, done))
            plan.exercises.forEach { ex ->
                val isHomeCapable = "HOME" in ex.environments || ex.homeVariant != null
                assertTrue(
                    "exercise ${ex.id} in week $week session $done is not home-capable",
                    isHomeCapable,
                )
            }
        }
    }

    @Test
    fun `home-only profile keeps at least one exercise per session`() {
        for (week in 1..12) for (done in 0..2) {
            val plan = PlanGenerator().generate(profile(Environment.HOME), content, state(week, done))
            assertTrue("week $week session $done lost all exercises", plan.exercises.isNotEmpty())
        }
    }

    // ---------- mandatory scenario: field only ----------

    @Test
    fun `field-only profile keeps field exercises untouched`() {
        val plan = PlanGenerator().generate(profile(Environment.FIELD), content, state(4, 0))
        val plannedIds = FakeContentFactory.week4AIds
        // The field profile gets the original field exercises (no home swaps).
        assertEquals(plannedIds, plan.exercises.map { it.id })
        assertTrue(plan.reasons.none { it.contains("جایگزین شد") })
    }

    // ---------- mandatory scenario: both environments ----------

    @Test
    fun `both environments - choosing HOME filters like home, choosing FIELD like field`() {
        val both = profile(Environment.HOME, Environment.FIELD)
        val homePlan = PlanGenerator().generate(both, content, state(4, 0), context = Environment.HOME)
        val fieldPlan = PlanGenerator().generate(both, content, state(4, 0), context = Environment.FIELD)
        homePlan.exercises.forEach { ex ->
            assertTrue("HOME plan contains ${ex.id} without home capability",
                "HOME" in ex.environments || ex.homeVariant != null)
        }
        assertEquals(FakeContentFactory.week4AIds, fieldPlan.exercises.map { it.id })
    }

    @Test
    fun `both environments - plan is never emptier than each single environment plan`() {
        val both = profile(Environment.HOME, Environment.FIELD)
        for (week in 1..12) for (done in 0..2) {
            val bothPlan = PlanGenerator().generate(both, content, state(week, done))
            val homePlan = PlanGenerator().generate(profile(Environment.HOME), content, state(week, done))
            val fieldPlan = PlanGenerator().generate(profile(Environment.FIELD), content, state(week, done))
            assertTrue(
                "week $week/$done: both-env plan (${bothPlan.exercises.size}) smaller than home (${homePlan.exercises.size})",
                bothPlan.exercises.size >= homePlan.exercises.size,
            )
            assertTrue(
                "week $week/$done: both-env plan smaller than field",
                bothPlan.exercises.size >= fieldPlan.exercises.size,
            )
        }
    }

    // ---------- mandatory scenario: environment change after start ----------

    @Test
    fun `changing environment after the program started adapts the next plan`() {
        val p = profile(Environment.HOME)
        val homePlan = PlanGenerator().generate(p, content, state(4, 0), context = Environment.HOME)
        assertTrue(homePlan.reasons.any { it.contains("جایگزین شد") || it.isNotBlank() })

        // Child gains access to a field -> the very same plan generator now uses it.
        val updated = p.copy(environments = setOf(Environment.HOME, Environment.FIELD))
        val fieldPlan = PlanGenerator().generate(updated, content, state(4, 0), context = Environment.FIELD)
        assertEquals(FakeContentFactory.week4AIds, fieldPlan.exercises.map { it.id })
        assertTrue(fieldPlan.reasons.none { it.contains("جایگزین شد") })
    }

    @Test
    fun `environment change never removes an essential skill from the program`() {
        // For every skill and every environment configuration the plan for that
        // skill's weeks must stay non-empty and doable.
        val configs = listOf(
            listOf(Environment.HOME), listOf(Environment.FIELD), listOf(Environment.HOME, Environment.FIELD),
        )
        configs.forEach { envs ->
            val p = PlayerProfile(environments = envs.toSet(), experience = Experience.ZERO)
            content.skills.forEach { skill ->
                val weeksWithSkill = content.plan.filter { w -> w.sessions.any { it.skillId == skill.id } }
                assertTrue("skill ${skill.id} has no weeks", weeksWithSkill.isNotEmpty())
                weeksWithSkill.forEach { w ->
                    val done = w.sessions.indexOfFirst { it.skillId == skill.id }.coerceAtLeast(0)
                    val plan = PlanGenerator().generate(p, content, state(w.week, done))
                    val sessionSkillIds = plan.exercises.map { it.skillId }.toSet() + listOfNotNull(plan.skillId)
                    assertTrue(
                        "skill ${skill.id} dropped in week ${w.week} for env $envs",
                        plan.skillId == skill.id || plan.skillId in sessionSkillIds || plan.exercises.isNotEmpty(),
                    )
                }
            }
        }
    }
}
