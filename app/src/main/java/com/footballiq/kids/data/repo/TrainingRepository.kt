package com.footballiq.kids.data.repo

import com.footballiq.kids.data.local.AppStateDao
import com.footballiq.kids.data.local.AppStateEntity
import com.footballiq.kids.data.local.AssessmentDao
import com.footballiq.kids.data.local.AssessmentEntity
import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.data.local.SessionDao
import com.footballiq.kids.data.local.SessionEntity
import com.footballiq.kids.data.local.SkillProgressDao
import com.footballiq.kids.data.local.SkillProgressEntity
import com.footballiq.kids.domain.engine.CoachMessages
import com.footballiq.kids.domain.engine.PromotionPolicy
import com.footballiq.kids.domain.model.Confidence
import com.footballiq.kids.domain.model.DataSource
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.domain.model.SessionResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ExerciseResultItem(
    val exerciseId: String,
    val skillId: String,
    val repsDone: Int = 0,
    val successRate: Float = 0f,
    val difficulty: String = "OK",
    val helpNeeded: Boolean = false,
)

/**
 * Training + progress persistence. The engine reads aggregated, cross-session
 * evidence; promotion only happens through PromotionPolicy - never on one lucky run.
 */
class TrainingRepository(
    private val db: FootballIQDatabase,
    private val promotionPolicy: PromotionPolicy = PromotionPolicy(),
) {
    private val sessionDao: SessionDao = db.sessionDao()
    private val progressDao: SkillProgressDao = db.skillProgressDao()
    private val assessmentDao: AssessmentDao = db.assessmentDao()
    private val appStateDao: AppStateDao = db.appStateDao()
    private val json = Json { ignoreUnknownKeys = true }

    // ---------- sessions ----------

    suspend fun startSession(
        week: Int, sessionType: String, skillId: String, title: String,
        context: Environment, reasons: List<String>,
        lessonId: String?, gameId: String?, exerciseIds: List<String>,
    ): Long = sessionDao.insert(
        SessionEntity(
            week = week, sessionType = sessionType, skillId = skillId, title = title,
            context = context.id, status = "IN_PROGRESS", startedAt = System.currentTimeMillis(),
            reasonsJson = json.encodeToString(reasons),
            lessonId = lessonId, gameId = gameId,
            exerciseIdsJson = json.encodeToString(exerciseIds),
        )
    )

    suspend fun getSession(id: Long): SessionEntity? = sessionDao.getById(id)

    suspend fun activeSession(): SessionEntity? = sessionDao.getActive()

    /**
     * P0-6 fix (finding F-3): explicit, user-initiated restart of an unfinished
     * session. Clears the saved step results so the child replays the session
     * from the beginning; the session row itself (and its plan) is kept. This
     * is NEVER called automatically - normal resume lands on the first
     * incomplete step (see domain/engine/SessionResume.kt).
     */
    suspend fun restartSession(sessionId: Long) {
        val session = sessionDao.getById(sessionId) ?: return
        sessionDao.update(
            session.copy(
                exerciseResultsJson = "[]",
                gameApplied = false,
                gameSuccessRate = null,
            )
        )
    }

    fun observeActiveSession(): Flow<SessionEntity?> = sessionDao.observeActive()

    /** Autosave after every exercise step. */
    suspend fun saveProgress(
        sessionId: Long, results: List<ExerciseResult>,
        gameApplied: Boolean = false, gameSuccessRate: Float? = null,
    ) {
        val session = sessionDao.getById(sessionId) ?: return
        sessionDao.update(
            session.copy(
                exerciseResultsJson = json.encodeToString(
                    results.map {
                        ExerciseResultItem(
                            exerciseId = it.exerciseId, skillId = it.skillId, repsDone = it.repsDone,
                            successRate = it.successRate, difficulty = it.difficulty.id, helpNeeded = it.helpNeeded,
                        )
                    }
                ),
                gameApplied = gameApplied || session.gameApplied,
                gameSuccessRate = gameSuccessRate ?: session.gameSuccessRate,
            )
        )
    }

    /**
     * Completes the session, updates skill evidence and (possibly) promotes the
     * skill score via the policy. Returns the coach message + whether promoted.
     */
    suspend fun completeSession(
        sessionId: Long, fatigue: FatigueReport, durationMin: Int,
    ): CompleteOutcome {
        val session = sessionDao.getById(sessionId) ?: return CompleteOutcome(false, "جلسه پیدا نشد.", 0f)
        val items = runCatching {
            json.decodeFromString<List<ExerciseResultItem>>(session.exerciseResultsJson)
        }.getOrDefault(emptyList())
        val now = System.currentTimeMillis()
        sessionDao.update(
            session.copy(
                status = "COMPLETED", completedAt = now, fatigue = fatigue.id,
                durationMin = durationMin, exerciseResultsJson = session.exerciseResultsJson,
            )
        )

        val result = SessionResult(
            sessionId = session.id, week = session.week, sessionType = session.sessionType,
            skillId = session.skillId, context = Environment.from(session.context),
            durationMin = durationMin, completedAt = now,
            exerciseResults = items.map {
                ExerciseResult(
                    exerciseId = it.exerciseId, skillId = it.skillId, repsDone = it.repsDone,
                    successRate = it.successRate, difficulty = com.footballiq.kids.domain.model.Difficulty.from(it.difficulty),
                    helpNeeded = it.helpNeeded,
                )
            },
            fatigue = fatigue, gameApplied = session.gameApplied, gameSuccessRate = session.gameSuccessRate,
        )

        updateSkillEvidence(result)
        val promoted = maybePromote(session.skillId)
        val state = appStateDao.get()
        val weekDone = sessionDao.completedCountInWeek(session.week) >= 3
        // Bug found by the audit scenario tests: a second upsert with the stale
        // snapshot used to overwrite the week bump, so the program NEVER left
        // week 1. The week advance is now kept in the same write.
        var currentWeek = state?.currentWeek ?: 1
        if (weekDone && state != null && state.currentWeek == session.week && state.currentWeek < 12) {
            currentWeek += 1
        }
        appStateDao.upsert(
            (state ?: AppStateEntity(id = 1)).copy(
                currentWeek = currentWeek,
                sessionsCompleted = sessionDao.completedCount(),
            )
        )

        return CompleteOutcome(
            promoted = promoted,
            message = CoachMessages.afterSession(result.successRate, promoted),
            successRate = result.successRate,
        )
    }

    data class CompleteOutcome(val promoted: Boolean, val message: String, val successRate: Float)

    private suspend fun updateSkillEvidence(result: SessionResult) {
        val current = progressDao.get(result.skillId) ?: SkillProgressEntity(skillId = result.skillId)
        val successItems = result.exerciseResults.filter { it.successRate >= 0.7f }
        val previouslySeenExercises = previousSuccessExercises(result.skillId)
        val newVariety = (previouslySeenExercises + successItems.map { it.exerciseId }).distinct().size
        progressDao.upsert(
            current.copy(
                practiceCount = current.practiceCount + 1,
                successSessions = if (result.successRate >= 0.7f) current.successSessions + 1 else current.successSessions,
                evidenceVariety = newVariety,
                gameEvidence = current.gameEvidence || (result.gameApplied && (result.gameSuccessRate ?: 0f) >= 0.7f),
                lastPracticedAt = result.completedAt,
                updatedAt = result.completedAt,
            )
        )
    }

    private suspend fun previousSuccessExercises(skillId: String): List<String> =
        sessionDao.recentCompletedForSkill(skillId, 20)
            .flatMap { s ->
                runCatching { json.decodeFromString<List<ExerciseResultItem>>(s.exerciseResultsJson) }
                    .getOrDefault(emptyList())
            }
            .filter { it.skillId == skillId && it.successRate >= 0.7f }
            .map { it.exerciseId }

    private suspend fun maybePromote(skillId: String): Boolean {
        val progressEntity = progressDao.get(skillId) ?: return false
        val progress = progressEntity.toDomain()
        if (progress.score.value >= SkillScore.RELIABLE.value) return false
        val recent = sessionDao.recentCompletedForSkill(skillId, 10).map { it.toResult() }
        val promotion = promotionPolicy.evaluate(progress, recent)
        if (promotion.canPromote) {
            val newScore = SkillScore.from(progress.score.value + 1)
            progressDao.upsert(
                progressEntity.copy(
                    score = newScore.value, assessed = true, updatedAt = System.currentTimeMillis()
                )
            )
            assessmentDao.insert(
                AssessmentEntity(
                    assessmentId = "auto-promotion", skillId = skillId, score = newScore.value,
                    source = DataSource.ENGINE.id, confidence = Confidence.MEDIUM.id,
                    note = promotion.reasonsFa.joinToString(" "),
                    assessedAt = System.currentTimeMillis(),
                )
            )
            return true
        }
        return false
    }

    private fun SessionEntity.toResult(): SessionResult {
        val items = runCatching { json.decodeFromString<List<ExerciseResultItem>>(exerciseResultsJson) }
            .getOrDefault(emptyList())
        return SessionResult(
            sessionId = id, week = week, sessionType = sessionType, skillId = skillId,
            context = Environment.from(context), durationMin = durationMin,
            completedAt = completedAt ?: startedAt,
            exerciseResults = items.map {
                ExerciseResult(
                    exerciseId = it.exerciseId, skillId = it.skillId, repsDone = it.repsDone,
                    successRate = it.successRate,
                    difficulty = com.footballiq.kids.domain.model.Difficulty.from(it.difficulty),
                    helpNeeded = it.helpNeeded,
                )
            },
            fatigue = fatigue?.let { FatigueReport.from(it) } ?: FatigueReport.OK,
            gameApplied = gameApplied, gameSuccessRate = gameSuccessRate,
        )
    }

    // ---------- learning state snapshot ----------

    suspend fun learningState(currentWeek: Int): com.footballiq.kids.domain.model.LearningState {
        val progressEntities = progressDao.getAll()
        val recent = sessionDao.recentCompleted(20).map { it.toResult() }
        return com.footballiq.kids.domain.model.LearningState(
            currentWeek = currentWeek,
            sessionsCompletedTotal = sessionDao.completedCount(),
            sessionsCompletedInWeek = sessionDao.completedCountInWeek(currentWeek),
            progressBySkill = progressEntities.associate { it.skillId to it.toDomain() },
            recentSessions = recent,
        )
    }

    fun observeCompletedCount(): Flow<Int> = sessionDao.observeCompletedCount()
    fun observeTotalMinutes(): Flow<Int> = sessionDao.observeTotalMinutes().map { it ?: 0 }

    // ---------- assessments ----------

    suspend fun recordAssessment(
        assessmentId: String, skillId: String, score: Int,
        source: DataSource, confidence: Confidence, note: String?,
    ) {
        val now = System.currentTimeMillis()
        assessmentDao.insert(
            AssessmentEntity(
                assessmentId = assessmentId, skillId = skillId, score = score,
                source = source.id, confidence = confidence.id, note = note, assessedAt = now,
            )
        )
        val current = progressDao.get(skillId) ?: SkillProgressEntity(skillId = skillId)
        // Only direct assessments (SELF/PARENT) overwrite the score; engine auto-promotions
        // are already applied by maybePromote.
        // Audit fix: a real assessment with score 0 is still an assessment - it must
        // store assessed=true and must NOT degrade into the "never assessed" state.
        if (source != DataSource.ENGINE) {
            progressDao.upsert(current.copy(score = score, assessed = true, updatedAt = now))
        }
    }

    fun observeAssessments(): Flow<List<AssessmentEntity>> = assessmentDao.observeAll()

    suspend fun parentAdjustAssessment(id: Long, score: Int, confidence: Confidence, note: String?) {
        assessmentDao.parentAdjust(id, score, confidence.id, note)
    }

    suspend fun applyParentAssessment(skillId: String, score: Int) {
        val current = progressDao.get(skillId) ?: return
        progressDao.upsert(
            current.copy(
                score = score, assessed = true, parentConfirmed = true, updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun confirmParent(skillId: String) {
        val current = progressDao.get(skillId) ?: return
        progressDao.upsert(current.copy(parentConfirmed = true, updatedAt = System.currentTimeMillis()))
    }

    fun observeAllProgress(): Flow<List<SkillProgressEntity>> = progressDao.observeAll()

    suspend fun allProgress(): List<SkillProgress> = progressDao.getAll().map { it.toDomain() }

    // ---------- privacy ----------

    suspend fun deleteEverything() {
        sessionDao.deleteAll()
        progressDao.deleteAll()
        assessmentDao.deleteAll()
        appStateDao.delete()
    }

    private fun SkillProgressEntity.toDomain() = SkillProgress(
        skillId = skillId, score = SkillScore.from(score), assessed = assessed,
        practiceCount = practiceCount,
        successSessions = successSessions, evidenceVariety = evidenceVariety,
        gameEvidence = gameEvidence, parentConfirmed = parentConfirmed,
        lastPracticedAt = lastPracticedAt, updatedAt = updatedAt,
    )
}
