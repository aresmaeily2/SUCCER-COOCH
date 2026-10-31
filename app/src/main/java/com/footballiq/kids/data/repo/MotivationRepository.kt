package com.footballiq.kids.data.repo

import androidx.room.withTransaction
import com.footballiq.kids.data.local.AchievementUnlockEntity
import com.footballiq.kids.data.local.DifficultyStateEntity
import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.data.local.MotivationEventEntity
import com.footballiq.kids.data.local.TrackSnapshotEntity
import com.footballiq.kids.domain.motivation.AchievementDef
import com.footballiq.kids.domain.motivation.AchievementEngine
import com.footballiq.kids.domain.motivation.AdaptiveDifficultyEngine
import com.footballiq.kids.domain.motivation.AttemptWindow
import com.footballiq.kids.domain.motivation.CoachEvent
import com.footballiq.kids.domain.motivation.CoachFeedback
import com.footballiq.kids.domain.motivation.CoachMessage
import com.footballiq.kids.domain.motivation.DifficultyDecision
import com.footballiq.kids.domain.motivation.FeedbackFacts
import com.footballiq.kids.domain.motivation.JourneyState
import com.footballiq.kids.domain.motivation.PlayerJourney
import com.footballiq.kids.domain.motivation.ProgressTracks
import com.footballiq.kids.domain.motivation.ProgressTracksCalculator
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.SessionResult
import com.footballiq.kids.domain.model.SkillProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * P0-11: persistence + orchestration for the motivation & progress engines.
 *
 * Everything is derived from REAL stored training data (sessions, skill
 * progress) — the same single source of truth the adaptive engine and the
 * parent report use. Fully offline, fully local.
 */
class MotivationRepository(
    private val db: FootballIQDatabase,
    private val settingsRepository: SettingsRepository,
    private val coach: CoachFeedback = CoachFeedback(),
) {
    private val sessionDao = db.sessionDao()
    private val progressDao = db.skillProgressDao()
    private val motivationDao = db.motivationDao()
    private val appStateDao = db.appStateDao()
    private val json = Json { ignoreUnknownKeys = true }

    // ---------- coach anti-repetition memory (persisted) ----------

    @Serializable
    private data class CoachMemory(val last: Map<String, String> = emptyMap())

    private suspend fun loadMemory(): MutableMap<CoachEvent, String> {
        val raw = settingsRepository.settings.first().coachLastMessagesJson
        val parsed = runCatching { json.decodeFromString<CoachMemory>(raw) }.getOrDefault(CoachMemory())
        return mutableMapOf<CoachEvent, String>().apply {
            parsed.last.forEach { (k, v) -> runCatching { put(CoachEvent.valueOf(k), v) } }
        }
    }

    private suspend fun saveMemory(memory: Map<CoachEvent, String>) {
        settingsRepository.setCoachLastMessages(json.encodeToString(CoachMemory(memory.mapKeys { it.key.name })))
    }

    /** Coach message for an event with the anti-repetition memory applied. */
    suspend fun coachMessage(event: CoachEvent, facts: FeedbackFacts): CoachMessage {
        val memory = loadMemory()
        val msg = coach.message(event, facts, memory)
        saveMemory(memory)
        return msg
    }

    // ---------- session completion hook (called by SessionViewModel) ----------

    data class SessionOutcome(
        val tracks: ProgressTracks,
        val journey: JourneyState,
        val newlyUnlocked: List<AchievementDef>,
        val finalMessage: CoachMessage,
        val difficultyNoteFa: String? = null,
    )

    /**
     * Called once right after TrainingRepository.completeSession persisted the
     * session. Recomputes the tracks, unlocks achievements, logs events and
     * refreshes the adaptive difficulty suggestion for the session's skill.
     * [skillLevelOf]/[skillTitleOf] come from the content pack.
     */
    suspend fun onSessionCompleted(
        sessionId: Long,
        promoted: Boolean,
        skillLevelOf: (String) -> Int?,
        skillTitleOf: (String) -> String,
    ): SessionOutcome {
        val session = sessionDao.getById(sessionId)
        val now = System.currentTimeMillis()
        val sessions = sessionDao.recentCompleted(60).map { it.toResult() }
        val progress = progressDao.getAll().associate { it.skillId to it.toDomain() }

        val tracks = ProgressTracksCalculator.compute(sessions, progress, skillCountFrom(progress.keys, skillLevelOf), now)

        // achievements
        val already = motivationDao.unlockedIds().toSet()
        val earned = AchievementEngine.evaluate(sessions, progress, appStateDao.get()?.currentWeek ?: 1, already, skillLevelOf, skillTitleOf)
        val memory = loadMemory()
        val achievementMsgs = earned.map { def ->
            motivationDao.insertUnlock(
                AchievementUnlockEntity(
                    achievementId = def.id, titleFa = def.titleFa, family = def.family.labelFa, unlockedAt = now,
                )
            )
            motivationDao.insertEvent(
                MotivationEventEntity(kind = "ACHIEVEMENT", refId = def.id, createdAt = now, payloadJson = def.titleFa)
            )
            coach.message(CoachEvent.ACHIEVEMENT_UNLOCKED, FeedbackFacts(achievementTitleFa = def.titleFa), memory)
        }


        // adaptive difficulty refresh for the session's skill
        var difficultyNote: String? = null
        session?.let { s ->
            val items = runCatching { json.decodeFromString<List<ExerciseResultItem>>(s.exerciseResultsJson) }.getOrDefault(emptyList())
            if (items.isNotEmpty()) {
                val window = AttemptWindow(
                    successRates = items.map { it.successRate },
                    easyReports = items.count { it.difficulty == "EASY" },
                    hardReports = items.count { it.difficulty == "HARD" },
                    helpNeededCount = items.count { it.helpNeeded },
                )
                val current = motivationDao.difficultyFor(s.skillId) ?: DifficultyStateEntity(skillId = s.skillId)
                val decision = AdaptiveDifficultyEngine.decide(
                    com.footballiq.kids.domain.motivation.DifficultyState(
                        skillId = current.skillId, level = current.level, lastReasonFa = current.lastReasonFa, updatedAt = current.updatedAt,
                    ),
                    window,
                )
                motivationDao.upsertDifficulty(
                    current.copy(level = decision.nextLevel.level, lastReasonFa = decision.reasonFa, updatedAt = now)
                )
                motivationDao.insertEvent(MotivationEventEntity(kind = "DIFFICULTY", refId = s.skillId, createdAt = now, payloadJson = decision.direction.name))
                difficultyNote = decision.reasonFa
            }
        }

        // journey (computed from the FRESH progress so the promoted stage shows)
        val journey = PlayerJourney.evaluate(progress, skillLevelOf)

        // final coach message (promotion > completion feedback)
        val completionRate = sessions.firstOrNull()?.successRate
        val finalMsg = when {
            promoted && session != null -> coach.message(
                CoachEvent.PROMOTED,
                FeedbackFacts(
                    skillTitle = skillTitleOf(session.skillId),
                    stageTitleFa = journey.currentStage.titleFa,
                    successRate = completionRate,
                ),
                memory,
            )
            completionRate != null && completionRate >= 0.7f -> coach.message(CoachEvent.SESSION_COMPLETED_HIGH, FeedbackFacts(successRate = completionRate), memory)
            completionRate != null && completionRate < 0.4f -> coach.message(CoachEvent.SESSION_COMPLETED_LOW, FeedbackFacts(successRate = completionRate), memory)
            else -> coach.message(CoachEvent.SESSION_COMPLETED_MID, FeedbackFacts(successRate = completionRate), memory)
        }
        motivationDao.insertEvent(MotivationEventEntity(kind = "SESSION_COMPLETED", refId = sessionId.toString(), createdAt = now))
        saveMemory(memory)

        // persist track snapshots
        persistTracks(tracks, now)

        return SessionOutcome(
            tracks = tracks,
            journey = journey,
            newlyUnlocked = earned,
            finalMessage = achievementMsgs.firstOrNull() ?: finalMsg,
            difficultyNoteFa = difficultyNote,
        )
    }

    private fun skillCountFrom(ids: Set<String>, levelOf: (String) -> Int?): Int =
        ids.count { levelOf(it) != null }.coerceAtLeast(8)

    private suspend fun persistTracks(tracks: ProgressTracks, now: Long) {
        db.withTransaction {
            tracks.all.forEach { t ->
                motivationDao.upsertTrack(
                    TrackSnapshotEntity(
                        trackId = t.kind.id, value = t.value,
                        explainFa = json.encodeToString(t.explainFa), updatedAt = now,
                    )
                )
            }
        }
    }

    // ---------- read side ----------

    fun observeTracks(): Flow<List<TrackSnapshotEntity>> = motivationDao.observeTracks()

    fun observeAchievements(): Flow<List<AchievementUnlockEntity>> = motivationDao.observeAchievements()

    suspend fun difficultyFor(skillId: String): DifficultyStateEntity? = motivationDao.difficultyFor(skillId)

    suspend fun unlockedAchievements(): List<AchievementUnlockEntity> =
        motivationDao.observeAchievements().first()

    /** Home screen bundle: recomputed tracks + journey + achievements + greeting. */
    data class HomeMotivation(
        val tracks: ProgressTracks,
        val journey: JourneyState,
        val achievements: List<AchievementUnlockEntity>,
        val greeting: CoachMessage,
    )

    suspend fun homeSnapshot(
        skillLevelOf: (String) -> Int?,
        skillTitleOf: (String) -> String,
    ): HomeMotivation {
        val sessions = sessionDao.recentCompleted(60).map { it.toResult() }
        val progress = progressDao.getAll().associate { it.skillId to it.toDomain() }
        val tracks = ProgressTracksCalculator.compute(sessions, progress, skillCountFrom(progress.keys, skillLevelOf))
        val journey = PlayerJourney.evaluate(progress, skillLevelOf)

        // Sync pending achievements here too: badges must appear on the home
        // screen even if a session hook was missed (e.g. app upgrade mid-run).
        val now = System.currentTimeMillis()
        val already = motivationDao.unlockedIds().toSet()
        val earned = AchievementEngine.evaluate(
            sessions, progress, appStateDao.get()?.currentWeek ?: 1, already, skillLevelOf, skillTitleOf,
        )
        earned.forEach { def ->
            motivationDao.insertUnlock(
                AchievementUnlockEntity(
                    achievementId = def.id, titleFa = def.titleFa, family = def.family.labelFa, unlockedAt = now,
                )
            )
            motivationDao.insertEvent(MotivationEventEntity(kind = "ACHIEVEMENT", refId = def.id, createdAt = now, payloadJson = def.titleFa))
        }

        val achievements = unlockedAchievements()
        val memory = loadMemory()
        val greeting = coach.message(CoachEvent.IDLE_HOME, FeedbackFacts(), memory)
        saveMemory(memory)
        return HomeMotivation(tracks, journey, achievements, greeting)
    }

    // ---------- entity mapping (same convention as TrainingRepository) ----------

    private fun com.footballiq.kids.data.local.SessionEntity.toResult(): SessionResult {
        val items = runCatching { json.decodeFromString<List<ExerciseResultItem>>(exerciseResultsJson) }
            .getOrDefault(emptyList())
        return SessionResult(
            sessionId = id, week = week, sessionType = sessionType, skillId = skillId,
            context = Environment.from(context), durationMin = durationMin, completedAt = completedAt ?: 0L,
            exerciseResults = items.map {
                ExerciseResult(
                    exerciseId = it.exerciseId, skillId = it.skillId, repsDone = it.repsDone,
                    successRate = it.successRate,
                    difficulty = com.footballiq.kids.domain.model.Difficulty.from(it.difficulty),
                    helpNeeded = it.helpNeeded,
                )
            },
            fatigue = com.footballiq.kids.domain.model.FatigueReport.from(fatigue ?: "OK"),
            gameApplied = gameApplied, gameSuccessRate = gameSuccessRate,
        )
    }

    private fun com.footballiq.kids.data.local.SkillProgressEntity.toDomain(): SkillProgress = SkillProgress(
        skillId = skillId,
        score = com.footballiq.kids.domain.model.SkillScore.from(score),
        assessed = assessed,
        practiceCount = practiceCount,
        successSessions = successSessions,
        evidenceVariety = evidenceVariety,
        gameEvidence = gameEvidence,
        parentConfirmed = parentConfirmed,
        lastPracticedAt = lastPracticedAt,
        updatedAt = updatedAt,
    )

    /** Wipe motivation data (used by the parent's delete-everything flow). */
    suspend fun deleteEverything() {
        motivationDao.deleteAllDifficulty()
        motivationDao.deleteAllTracks()
        motivationDao.deleteAllAchievements()
        motivationDao.deleteAllEvents()
    }
}
