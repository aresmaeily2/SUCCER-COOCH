package com.footballiq.kids.engine

import com.footballiq.kids.domain.progress.ParentReportBuilder
import com.footballiq.kids.domain.progress.SessionSummary
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mandatory audit tests (P0): "never assessed" and "assessed with score 0"
 * must stay two different, visible states everywhere - model, report and
 * training-plan impact.
 */
class AssessmentSemanticsTest {

    // ---------- model ----------

    @Test
    fun `score 0 maps to NOT_YET and never to a not-assessed state`() {
        assertEquals(SkillScore.NOT_YET, SkillScore.from(0))
        assertEquals(0, SkillScore.NOT_YET.value)
    }

    @Test
    fun `default progress is unassessed even though its numeric score is 0`() {
        val unassessed = SkillProgress(skillId = "s0")
        assertFalse(unassessed.assessed)
        assertEquals("هنوز ارزیابی نشده", unassessed.scoreLabelFa)
    }

    @Test
    fun `assessed with score zero keeps a distinct visible label`() {
        val assessedZero = SkillProgress(skillId = "s0", score = SkillScore.NOT_YET, assessed = true)
        assertTrue(assessedZero.assessed)
        assertNotEquals(
            SkillProgress(skillId = "s0").scoreLabelFa,
            assessedZero.scoreLabelFa,
        )
        assertEquals("هنوز نمی‌تواند انجام دهد", assessedZero.scoreLabelFa)
    }

    @Test
    fun `intermediate and top scores keep their meaning`() {
        assertEquals(SkillScore.WITH_HELP, SkillScore.from(1))
        assertEquals(SkillScore.INDEPENDENT_UNSTABLE, SkillScore.from(2))
        assertEquals(SkillScore.RELIABLE, SkillScore.from(3))
        assertEquals(
            listOf(SkillScore.NOT_YET, SkillScore.WITH_HELP, SkillScore.INDEPENDENT_UNSTABLE, SkillScore.RELIABLE),
            listOf(0, 1, 2, 3).map { SkillScore.from(it) },
        )
    }

    // ---------- parent report impact ----------

    @Test
    fun `assessed score zero counts as needing practice but is never reported as learned`() {
        val assessedZero = SkillProgress(
            skillId = "s0", score = SkillScore.NOT_YET, assessed = true, practiceCount = 1,
        )
        val unassessedPracticed = SkillProgress(skillId = "s1", practiceCount = 2)
        val reliable = SkillProgress(
            skillId = "s2", score = SkillScore.RELIABLE, assessed = true, practiceCount = 5,
        )
        val report = ParentReportBuilder.buildReport(
            sessions = emptyList<SessionSummary>(),
            progress = listOf(assessedZero, unassessedPracticed, reliable),
            currentWeek = 1,
            skillTitles = mapOf("s0" to "آشنایی", "s1" to "کنترل", "s2" to "پاس"),
        )
        assertTrue(report.learnedSkills.none { it.skillId == "s0" })
        assertTrue(report.learnedSkills.any { it.skillId == "s2" })
        assertTrue(report.skillsNeedingPractice.any { it.skillId == "s0" })
        assertTrue(report.skillsNeedingPractice.any { it.skillId == "s1" })
        // A skill that was never assessed is never silently reported as "learned".
        assertTrue(report.learnedSkills.all { it.assessed })
    }

    @Test
    fun `achievements never fire from an unassessed score`() {
        val unassessedHighPractice = SkillProgress(skillId = "s0", practiceCount = 9)
        val achievements = ParentReportBuilder.achievements(
            totalSessions = 10, totalMinutes = 300, progress = listOf(unassessedHighPractice), weeksDone = 4,
        )
        assertFalse(achievements.first { it.id == "first_control" }.earned)
        assertFalse(achievements.first { it.id == "reliable_skill" }.earned)
        assertTrue(achievements.first { it.id == "first_session" }.earned)
    }
}
