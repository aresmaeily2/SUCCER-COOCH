package com.footballiq.kids.motivation

import com.footballiq.kids.domain.motivation.TrackKind
import com.footballiq.kids.domain.motivation.ProgressTracksCalculator
import com.footballiq.kids.domain.model.Difficulty
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.SessionResult
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0-11: the three INDEPENDENT progress tracks. Mission rules under test:
 *  - weakness in one track never hides growth in the others;
 *  - values derive ONLY from real training data;
 *  - absence never decreases a value (no punishment for rest);
 *  - every value carries an explainable, non-empty Persian reason.
 */
class ProgressTracksTest {

    private fun session(
        id: Long = 1,
        at: Long,
        skillId: String = "s0",
        rate: Float = 0.8f,
        reps: Int = 10,
        difficulty: Difficulty = Difficulty.OK,
        env: Environment = Environment.HOME,
    ) = SessionResult(
        sessionId = id, week = 1, sessionType = "A", skillId = skillId, context = env,
        durationMin = 20, completedAt = at,
        exerciseResults = listOf(
            ExerciseResult(exerciseId = "ex-$id", skillId = skillId, repsDone = reps, successRate = rate, difficulty = difficulty),
        ),
    )

    private val progress = mapOf(
        "s0" to SkillProgress(skillId = "s0", score = SkillScore.INDEPENDENT_UNSTABLE, assessed = true, lastPracticedAt = 0L),
    )

    @Test
    fun `empty history yields zero values with friendly explanations`() {
        val t = ProgressTracksCalculator.compute(emptyList(), emptyMap(), 8, now = 1_000_000L)
        assertEquals(0, t.effort.value)
        assertEquals(0, t.skill.value)
        assertTrue(t.all.all { it.explainFa.isNotEmpty() })
    }

    @Test
    fun `a hard session still grows effort and persistence even when skill is weak`() {
        val now = 100L * 24 * 60 * 60 * 1000
        val hard = session(id = 1, at = now - 1000, rate = 0.2f)
        val t = ProgressTracksCalculator.compute(listOf(hard), progress, 8, now)

        // effort: completion alone (15) + meaningful attempts (20) -> at least 35
        assertTrue("effort must grow from real completion", t.effort.value >= 35)
        // persistence: finished despite difficulty (25)
        assertTrue("persistence must credit finishing a hard session", t.persistence.value >= 25)
        // skill track is independent - it reflects the assessed mastery, not this session
        assertTrue(t.skill.value > 0)
        // and the three tracks are truly separate objects with distinct labels
        assertEquals(setOf(TrackKind.EFFORT, TrackKind.SKILL, TrackKind.PERSISTENCE), t.all.map { it.kind }.toSet())
    }

    @Test
    fun `returning after a weak session within 3 days earns the effort bonus`() {
        val now = 200L * 24 * 60 * 60 * 1000
        val weak = session(id = 1, at = now - 2L * 24 * 60 * 60 * 1000, rate = 0.3f)
        val back = session(id = 2, at = now - 1000, rate = 0.75f)
        val with = ProgressTracksCalculator.compute(listOf(weak, back), progress, 8, now)
        val without = ProgressTracksCalculator.compute(listOf(back), progress, 8, now)
        assertTrue(
            "return-after-difficulty must add the bonus",
            with.effort.value >= without.effort.value + 20,
        )
    }

    @Test
    fun `old sessions outside the window do not count but are never punished`() {
        val now = 300L * 24 * 60 * 60 * 1000
        val old = session(id = 1, at = now - 30L * 24 * 60 * 60 * 1000, rate = 0.9f)
        val t = ProgressTracksCalculator.compute(listOf(old), progress, 8, now)
        assertEquals(0, t.effort.value)
        assertTrue("no shaming explanation for absence", t.effort.explainFa.none { it.contains("دیر") })
    }

    @Test
    fun `skill track reflects real assessed mastery and coverage`() {
        val now = 10L
        val full = mapOf(
            "s0" to SkillProgress(skillId = "s0", score = SkillScore.RELIABLE, assessed = true),
            "s1" to SkillProgress(skillId = "s1", score = SkillScore.INDEPENDENT_UNSTABLE, assessed = true),
            "s2" to SkillProgress(skillId = "s2", assessed = false),
        )
        // mastery mean = (3/3 + 2/3)/2 = 5/6 -> 66.67; coverage 2/3 -> 13.33 => 80
        val t = ProgressTracksCalculator.compute(emptyList(), full, 3, now)
        assertEquals(80, t.skill.value)
    }

    @Test
    fun `voluntary return to an unfinished skill grows persistence`() {
        val now = 400L * 24 * 60 * 60 * 1000
        val unfinished = mapOf(
            "s0" to SkillProgress(skillId = "s0", score = SkillScore.WITH_HELP, assessed = true, lastPracticedAt = now - 5L * 24 * 60 * 60 * 1000),
        )
        val back = session(id = 7, at = now - 1000, skillId = "s0", rate = 0.6f)
        val t = ProgressTracksCalculator.compute(listOf(back), unfinished, 8, now)
        assertTrue(t.persistence.value >= 25)
        assertTrue(t.persistence.explainFa.any { it.contains("پشتکار") || it.contains("کامل نشده") })
    }
}
