package com.footballiq.kids.storage

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.footballiq.kids.data.local.AppStateEntity
import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.data.local.SkillProgressEntity
import com.footballiq.kids.domain.model.Confidence
import com.footballiq.kids.domain.model.DataSource
import com.footballiq.kids.data.repo.TrainingRepository
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Mandatory audit tests (P0): storing and re-loading assessments must preserve
 * the difference between "never assessed" and "assessed with score 0".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssessmentStorageTest {

    private lateinit var db: FootballIQDatabase
    private lateinit var repo: TrainingRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, FootballIQDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TrainingRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seedSkill(skillId: String) {
        db.skillProgressDao().upsert(SkillProgressEntity(skillId = skillId, updatedAt = 1L))
    }

    @Test
    fun `a fresh skill is stored as never assessed`() = runBlocking {
        seedSkill("s0")
        val entity = db.skillProgressDao().get("s0")!!
        assertFalse(entity.assessed)
        assertEquals(0, entity.score)
    }

    @Test
    fun `recording an assessment with score zero stays a real assessment after reload`() = runBlocking {
        seedSkill("s0")
        repo.recordAssessment("as-1", "s0", score = 0, source = DataSource.SELF, confidence = Confidence.MEDIUM, note = null)

        // Reload from storage (simulates app restart) through the repository mapping.
        val entity = db.skillProgressDao().get("s0")!!
        val domain = SkillProgress(
            skillId = entity.skillId,
            score = SkillScore.from(entity.score),
            assessed = entity.assessed,
        )
        assertTrue("score 0 must keep assessed=true", domain.assessed)
        assertEquals(SkillScore.NOT_YET, domain.score)
        assertEquals("هنوز نمی‌تواند انجام دهد", domain.scoreLabelFa)
        // and the audit trail keeps the raw record
        val record = db.assessmentDao().latestForSkill("s0")!!
        assertEquals(0, record.score)
    }

    @Test
    fun `recording intermediate and top scores preserves their values`() = runBlocking {
        seedSkill("s1")
        for (score in listOf(1, 2, 3)) {
            repo.recordAssessment("as-1", "s1", score, DataSource.SELF, Confidence.HIGH, null)
            val entity = db.skillProgressDao().get("s1")!!
            assertTrue(entity.assessed)
            assertEquals(score, entity.score)
        }
    }

    @Test
    fun `assessment on a skill without prior row creates an assessed row`() = runBlocking {
        repo.recordAssessment("as-2", "s2", score = 0, DataSource.PARENT, Confidence.LOW, null)
        val entity = db.skillProgressDao().get("s2")!!
        assertTrue(entity.assessed)
        assertEquals(0, entity.score)
    }

    @Test
    fun `parent adjustment with score zero also counts as assessed`() = runBlocking {
        seedSkill("s3")
        repo.applyParentAssessment("s3", 0)
        val entity = db.skillProgressDao().get("s3")!!
        assertTrue(entity.assessed)
        assertEquals(0, entity.score)
        assertTrue(entity.parentConfirmed)
    }

    @Test
    fun `app state helper is independent of assessments`() = runBlocking {
        db.appStateDao().upsert(AppStateEntity(id = 1, currentWeek = 1, sessionsCompleted = 0, contentVersion = "test"))
        assertEquals(1, db.appStateDao().get()!!.currentWeek)
    }
}
