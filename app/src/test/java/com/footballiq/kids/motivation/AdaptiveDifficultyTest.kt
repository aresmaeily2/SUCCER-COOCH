package com.footballiq.kids.motivation

import com.footballiq.kids.domain.motivation.AttemptWindow
import com.footballiq.kids.domain.motivation.AdaptiveDifficultyEngine
import com.footballiq.kids.domain.motivation.DifficultyDecision
import com.footballiq.kids.domain.motivation.DifficultyLevel
import com.footballiq.kids.domain.motivation.DifficultyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0-11: adaptive difficulty - one step at a time, explainable, clamped,
 * never a sudden jump (mission section A2.5).
 */
class AdaptiveDifficultyTest {

    private val base = DifficultyState(skillId = "s3", level = DifficultyLevel.BASE.level)

    @Test
    fun `easy success raises exactly one level`() {
        val d = AdaptiveDifficultyEngine.decide(
            base,
            AttemptWindow(successRates = listOf(0.9f, 0.85f, 0.9f), easyReports = 1, hardReports = 0, helpNeededCount = 0),
        )
        assertEquals(DifficultyLevel.STEADY, d.nextLevel)
        assertEquals(DifficultyDecision.Direction.UP, d.direction)
        assertTrue(d.reasonFa.isNotBlank())
    }

    @Test
    fun `struggling lowers exactly one level`() {
        val d = AdaptiveDifficultyEngine.decide(
            base,
            AttemptWindow(successRates = listOf(0.2f, 0.3f, 0.35f), easyReports = 0, hardReports = 2, helpNeededCount = 0),
        )
        assertEquals(DifficultyLevel.GENTLE, d.nextLevel)
        assertEquals(DifficultyDecision.Direction.DOWN, d.direction)
    }

    @Test
    fun `moderate performance holds the level`() {
        val d = AdaptiveDifficultyEngine.decide(
            base,
            AttemptWindow(successRates = listOf(0.6f, 0.5f, 0.7f), easyReports = 0, hardReports = 0, helpNeededCount = 0),
        )
        assertEquals(DifficultyLevel.BASE, d.nextLevel)
        assertEquals(DifficultyDecision.Direction.HOLD, d.direction)
    }

    @Test
    fun `never more than one step per decision even at extremes`() {
        val up = AdaptiveDifficultyEngine.decide(
            DifficultyState(skillId = "s", level = 0),
            AttemptWindow(successRates = listOf(1f, 1f, 1f, 1f), easyReports = 2, hardReports = 0, helpNeededCount = 0),
        )
        assertEquals(1, up.nextLevel.level)
        val down = AdaptiveDifficultyEngine.decide(
            DifficultyState(skillId = "s", level = 4),
            AttemptWindow(successRates = listOf(0f, 0f, 0f), easyReports = 0, hardReports = 3, helpNeededCount = 3),
        )
        assertEquals(3, down.nextLevel.level)
    }

    @Test
    fun `levels are clamped to the valid range`() {
        assertEquals(4, AdaptiveDifficultyEngine.clamp(99).level)
        assertEquals(0, AdaptiveDifficultyEngine.clamp(-3).level)
    }

    @Test
    fun `help dependency alone triggers simplification`() {
        val d = AdaptiveDifficultyEngine.decide(
            base,
            AttemptWindow(successRates = listOf(0.8f, 0.75f, 0.8f), easyReports = 0, hardReports = 0, helpNeededCount = 3),
        )
        assertEquals(DifficultyLevel.GENTLE, d.nextLevel)
    }

    @Test
    fun `top level with easy reports holds instead of overflowing`() {
        val d = AdaptiveDifficultyEngine.decide(
            DifficultyState(skillId = "s", level = 4),
            AttemptWindow(successRates = listOf(1f, 1f, 1f), easyReports = 1, hardReports = 0, helpNeededCount = 0),
        )
        assertEquals(DifficultyLevel.ADVANCED, d.nextLevel)
        assertEquals(DifficultyDecision.Direction.HOLD, d.direction)
    }
}
