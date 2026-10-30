package com.footballiq.kids.engine

import com.footballiq.kids.domain.engine.PlanGenerator
import com.footballiq.kids.domain.engine.SessionResume
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * P0-6 fix tests (finding F-3): a resumed session must land on the first
 * step without a saved result - never on step 0, and never on a later step
 * that would skip work. Extra saved ids (e.g. from re-logged steps) must not
 * shift the position.
 */
class SessionResumeTest {

    private val warmup = PlanGenerator.WARMUP_ID
    private val cooldown = PlanGenerator.COOLDOWN_ID
    private val exercises = listOf("ex-1", "ex-2", "ex-3", "ex-4")

    private fun gamePlan(hasGame: Boolean) = if (hasGame) "g-1" else null

    @Test
    fun `nothing saved lands on step 0 - the warm-up`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            warmup, exercises, gamePlan(true), cooldown, savedExerciseIds = emptySet(), gameApplied = false,
        )
        assertEquals(0, idx)
    }

    @Test
    fun `warm-up saved lands on the first exercise`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            warmup, exercises, gamePlan(true), cooldown, savedExerciseIds = setOf(warmup), gameApplied = false,
        )
        assertEquals(1, idx)
    }

    @Test
    fun `partially saved exercises land on the first missing one`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            warmup, exercises, gamePlan(true), cooldown,
            savedExerciseIds = setOf(warmup, "ex-1", "ex-2"), gameApplied = false,
        )
        // step 0 warm-up, 1..4 exercises -> first missing is ex-3 at index 3
        assertEquals(3, idx)
    }

    @Test
    fun `all exercises saved with game not played land on the game step`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            warmup, exercises, gamePlan(true), cooldown,
            savedExerciseIds = setOf(warmup) + exercises.toSet(), gameApplied = false,
        )
        assertEquals(5, idx) // 0 warm-up + 4 exercises
    }

    @Test
    fun `game played lands on the cool-down`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            warmup, exercises, gamePlan(true), cooldown,
            savedExerciseIds = setOf(warmup) + exercises.toSet(), gameApplied = true,
        )
        assertEquals(6, idx)
    }

    @Test
    fun `everything but fatigue lands on the final step`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            warmup, exercises, gamePlan(true), cooldown,
            savedExerciseIds = setOf(warmup) + exercises.toSet() + cooldown, gameApplied = true,
        )
        assertEquals(7, idx)
    }

    @Test
    fun `plan without a game skips its slot`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            warmup, exercises, gamePlan(false), cooldown,
            savedExerciseIds = setOf(warmup) + exercises.toSet(), gameApplied = false,
        )
        assertEquals(5, idx) // cool-down directly after the exercises
    }

    @Test
    fun `extra unknown saved ids do not shift the position`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            warmup, exercises, gamePlan(true), cooldown,
            savedExerciseIds = setOf(warmup, "ex-1", "ex-from-a-previous-adjusted-plan"), gameApplied = false,
        )
        assertEquals(2, idx)
    }

    @Test
    fun `null warm-up or cool-down never crash the computation`() {
        val idx = SessionResume.firstIncompleteStepIndex(
            null, exercises, null, null,
            savedExerciseIds = setOf("ex-1"), gameApplied = false,
        )
        assertEquals(1, idx)
    }
}
