package com.footballiq.kids.motivation

import com.footballiq.kids.domain.motivation.JourneyStage
import com.footballiq.kids.domain.motivation.PlayerJourney
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0-11: the Player Journey - promotion ONLY through real mastery
 * (assessment score >= 2), never through days-of-use or any time component
 * (mission red line). Stages map one-to-one to the 8 real curriculum skills.
 */
class PlayerJourneyTest {

    private val levelOf = mapOf(
        "s0" to 0, "s1" to 1, "s2" to 2, "s3" to 3,
        "s4" to 4, "s5" to 5, "s6" to 6, "s7" to 7,
    )

    private fun mastered(id: String, score: Int = 2) =
        id to SkillProgress(skillId = id, score = SkillScore.from(score), assessed = true)

    @Test
    fun `fresh child starts as rookie with zero stage progress`() {
        val j = PlayerJourney.evaluate(emptyMap(), levelOf::get)
        assertEquals(JourneyStage.ROOKIE, j.currentStage)
        assertEquals(0f, j.stageProgress, 0.001f)
        assertTrue(j.masteredStages.isEmpty())
    }

    @Test
    fun `stage advances only when the current skill reaches real mastery`() {
        // s0 assessed at 1 (with help) -> still ROOKIE, partial progress
        val partial = PlayerJourney.evaluate(mapOf(mastered("s0", 1)), levelOf::get)
        assertEquals(JourneyStage.ROOKIE, partial.currentStage)
        assertEquals(1f / 3f, partial.stageProgress, 0.001f)

        // s0 reaches 2 -> stage 1 (BALL_EXPLORER)
        val advanced = PlayerJourney.evaluate(mapOf(mastered("s0")), levelOf::get)
        assertEquals(JourneyStage.BALL_EXPLORER, advanced.currentStage)
        assertEquals(JourneyStage.ROOKIE, advanced.masteredStages.first())
    }

    @Test
    fun `journey follows the real curriculum order (pass before dribble)`() {
        assertEquals(3, JourneyStage.PASSING_PLAYER.skillLevel)
        assertEquals(4, JourneyStage.DRIBBLING_EXPLORER.skillLevel)
        assertTrue(JourneyStage.PASSING_PLAYER.order < JourneyStage.DRIBBLING_EXPLORER.order)
    }

    @Test
    fun `all stages mastered keeps the final team-player stage`() {
        val all = JourneyStage.entries.associate { mastered("s${it.skillLevel}") }
        val j = PlayerJourney.evaluate(all, levelOf::get)
        assertEquals(JourneyStage.TEAM_PLAYER, j.currentStage)
        assertEquals(8, j.masteredStages.size)
    }

    @Test
    fun `days of use can never promote - only the assessment does`() {
        // simulate "practiced a lot but never assessed": no stage change
        val lotsOfPractice = mapOf(
            "s0" to SkillProgress(skillId = "s0", assessed = false, practiceCount = 100),
        )
        val j = PlayerJourney.evaluate(lotsOfPractice, levelOf::get)
        assertEquals("practice volume without mastery must not promote", JourneyStage.ROOKIE, j.currentStage)
    }
}
