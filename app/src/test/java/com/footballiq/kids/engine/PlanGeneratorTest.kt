package com.footballiq.kids.engine

import com.footballiq.kids.domain.engine.PlanGenerator
import com.footballiq.kids.domain.model.AnimElement
import com.footballiq.kids.domain.model.Assessment
import com.footballiq.kids.domain.model.ContentPack
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Equipment
import com.footballiq.kids.domain.model.Exercise
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.GameScenario
import com.footballiq.kids.domain.model.LearningState
import com.footballiq.kids.domain.model.Lesson
import com.footballiq.kids.domain.model.Mistake
import com.footballiq.kids.domain.model.MotionAnimation
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.domain.model.Skill
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.domain.model.SessionResult
import com.footballiq.kids.domain.model.WeekPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanGeneratorTest {

    private val content = fakeContent()

    private fun profile(env: Environment = Environment.HOME, equipment: Set<Equipment> = setOf(Equipment.BALL)) =
        PlayerProfile(primaryEnvironment = env, equipment = equipment, experience = Experience.ZERO)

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

    // ---------- minimal fake content ----------

    private fun fakeContent() = ContentPack(
        contentVersion = "test",
        skills = listOf(
            Skill("s0", 0, "آشنایی", "Intro", "goal", listOf("l0-1")),
            Skill("s1", 1, "کنترل", "Control", "goal", listOf("l1-1")),
            Skill("s4", 4, "دریبل", "Dribble", "goal", listOf("l4-1")),
        ),
        lessons = listOf(
            Lesson("l0-1", "s0", "درس صفر", "خلاصه", "هدف", "anim-a", "err-a",
                listOf("گام"), listOf("نکته"), listOf(Mistake("اشتباه", "اصلاح")), listOf("ex-w1-a1"), listOf(), listOf()),
        ),
        exercises = listOf(
            Exercise(
                id = "ex-w1-a1", titleFa = "تپ‌ها", skillId = "s0", level = 0, ageRange = "10-12",
                objective = "هدف", durationMin = 8, reps = "۳ ست",
                steps = listOf("گام ۱"), successCriteria = "معیار", evaluationMethod = "روش",
                environments = listOf("HOME", "FIELD"),
            ),
            Exercise(
                id = "ex-w2-a1", titleFa = "توقف", skillId = "s1", level = 1, ageRange = "10-12",
                objective = "هدف", durationMin = 10, reps = "۲ ست",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
                equipment = listOf("WALL"), environments = listOf("HOME", "FIELD"),
            ),
            Exercise(
                id = "ex-w4-a1", titleFa = "دریبل پایه", skillId = "s4", level = 4, ageRange = "10-12",
                objective = "هدف", durationMin = 10, reps = "۵ دور",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
                environments = listOf("FIELD"),
            ),
            Exercise(
                id = "ex-w4-alt", titleFa = "دریبل راهرو", skillId = "s4", level = 4, ageRange = "10-12",
                objective = "هدف", durationMin = 8, reps = "۱۰ عبور",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
                environments = listOf("HOME"),
            ),
            Exercise(
                id = "ex-warmup-dynamic", titleFa = "گرم‌کردن", skillId = "s0", level = 0, ageRange = "10-12",
                objective = "هدف", durationMin = 5, reps = "۸ حرکت",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
            ),
            Exercise(
                id = "ex-cooldown", titleFa = "سردکردن", skillId = "s0", level = 0, ageRange = "10-12",
                objective = "هدف", durationMin = 4, reps = "۴ کشش",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
            ),
        ),
        assessments = listOf(
            Assessment("as-1", "ارزیابی", "s0", "INITIAL", "ex-w1-a1", "راهنما",
                mapOf("0" to "a", "1" to "b", "2" to "c", "3" to "d"), listOf("کیفیت")),
        ),
        games = listOf(
            GameScenario("g-w1", "بازی هفته ۱", 1, "s0", "۲ نفر", "زمین",
                listOf("قانون"), "معیار", listOf(), "anim-a"),
        ),
        animations = listOf(
            MotionAnimation("anim-a", "انیمیشن", "CORRECT", null, "TOP", 5,
                listOf(AnimElement("BALL", 0.1f, 0.5f))),
        ),
        plan = listOf(
            WeekPlan(1, "هفته ۱", listOf(
                com.footballiq.kids.domain.model.PlannedSession("A", "جلسه آموزشی", "s0", "l0-1", listOf("ex-w1-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("B", "تثبیت", "s0", "l0-1", listOf("ex-w1-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("C", "بازی", "s0", null, listOf("ex-w1-a1"), "g-w1"),
            )),
            WeekPlan(2, "هفته ۲", listOf(
                com.footballiq.kids.domain.model.PlannedSession("A", "توقف", "s1", null, listOf("ex-w2-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("B", "تثبیت", "s1", null, listOf("ex-w2-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("C", "چالش", "s1", null, listOf("ex-w2-a1"), null),
            )),
            WeekPlan(3, "هفته ۳", listOf(
                com.footballiq.kids.domain.model.PlannedSession("A", "رانندگی", "s2", null, listOf("ex-w2-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("B", "تثبیت", "s2", null, listOf("ex-w2-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("C", "بازی", "s2", null, listOf("ex-w2-a1"), null),
            )),
            WeekPlan(4, "هفته ۴", listOf(
                com.footballiq.kids.domain.model.PlannedSession("A", "دریبل پایه", "s4", null, listOf("ex-w4-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("B", "موانع", "s4", null, listOf("ex-w4-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("C", "بازی", "s4", null, listOf("ex-w4-a1"), null),
            )),
        ).plus((5..12).map { w ->
            WeekPlan(w, "هفته $w", listOf(
                com.footballiq.kids.domain.model.PlannedSession("A", "a", "s0", null, listOf("ex-w1-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("B", "b", "s0", null, listOf("ex-w1-a1"), null),
                com.footballiq.kids.domain.model.PlannedSession("C", "c", "s0", null, listOf("ex-w1-a1"), null),
            ))
        }),
    )
}
