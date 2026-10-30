package com.footballiq.kids.data.repo

import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.domain.progress.Achievement
import com.footballiq.kids.domain.progress.ParentReport
import com.footballiq.kids.domain.progress.ParentReportBuilder
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Parent-facing report + player achievements (PRD 4.7). Report logic lives in domain/progress. */
class ProgressRepository(db: FootballIQDatabase) {
    private val sessionDao = db.sessionDao()
    private val progressDao = db.skillProgressDao()
    private val assessmentDao = db.assessmentDao()
    private val appStateDao = db.appStateDao()

    fun observeSessions(): Flow<List<com.footballiq.kids.data.local.SessionEntity>> = sessionDao.observeRecentCompleted(200)

    fun observeProgress(): Flow<List<SkillProgress>> =
        progressDao.observeAll().map { list ->
            list.map {
                SkillProgress(
                    skillId = it.skillId, score = SkillScore.from(it.score), assessed = it.assessed,
                    practiceCount = it.practiceCount,
                    successSessions = it.successSessions, evidenceVariety = it.evidenceVariety,
                    gameEvidence = it.gameEvidence, parentConfirmed = it.parentConfirmed,
                    lastPracticedAt = it.lastPracticedAt, updatedAt = it.updatedAt,
                )
            }
        }

    fun observeAssessments(): Flow<List<com.footballiq.kids.data.local.AssessmentEntity>> = assessmentDao.observeAll()

    fun buildReport(
        sessions: List<com.footballiq.kids.data.local.SessionEntity>,
        progress: List<SkillProgress>,
        currentWeek: Int,
        skillTitles: Map<String, String>,
    ): ParentReport = ParentReportBuilder.buildReport(
        sessions.map { com.footballiq.kids.domain.progress.SessionSummary(it.week, it.durationMin) },
        progress,
        currentWeek,
        skillTitles,
    )

    fun achievements(totalSessions: Int, totalMinutes: Int, progress: List<SkillProgress>, weeksDone: Int): List<Achievement> =
        ParentReportBuilder.achievements(totalSessions, totalMinutes, progress, weeksDone)
}
