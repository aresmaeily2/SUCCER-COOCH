package com.footballiq.kids.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Single-row table (id = 1). No name, no birth date - privacy by design (PRD 12). */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val ageGroup: String,
    val ageYears: Int?,
    val experience: String,
    val goal: String,
    /** v3 (audit fix): CSV of environment ids, e.g. "HOME,FIELD" - both may be selected. */
    val environments: String,
    /** JSON array of equipment ids */
    val equipment: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "skill_progress")
data class SkillProgressEntity(
    @PrimaryKey val skillId: String,
    val score: Int = 0,
    /** v2 (audit fix): distinguishes "never assessed" from "assessed with score 0". */
    @ColumnInfo(defaultValue = "0")
    val assessed: Boolean = false,
    val practiceCount: Int = 0,
    val successSessions: Int = 0,
    val evidenceVariety: Int = 0,
    val gameEvidence: Boolean = false,
    val parentConfirmed: Boolean = false,
    val lastPracticedAt: Long? = null,
    val updatedAt: Long = 0L,
)

/**
 * Training session with automatic incremental persistence: the row is written
 * as IN_PROGRESS and updated after every step, so an abrupt app kill never
 * loses the session (PRD 10 - storage & offline).
 */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val week: Int,
    val sessionType: String,
    val skillId: String,
    val title: String,
    val context: String, // HOME | FIELD
    val status: String, // IN_PROGRESS | COMPLETED
    val startedAt: Long,
    val completedAt: Long? = null,
    val durationMin: Int = 0,
    /** JSON list of ExerciseResultItem */
    val exerciseResultsJson: String = "[]",
    /** Planned structure so an abruptly-killed session can resume exactly (PRD 10). */
    val lessonId: String? = null,
    val gameId: String? = null,
    val exerciseIdsJson: String = "[]",
    val fatigue: String? = null,
    val gameApplied: Boolean = false,
    val gameSuccessRate: Float? = null,
    /** JSON list of engine reason strings shown for this session */
    val reasonsJson: String = "[]",
)

@Entity(tableName = "assessments")
data class AssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val assessmentId: String,
    val skillId: String,
    val score: Int, // 0..3 PRD scale
    val source: String, // SELF | PARENT | ENGINE
    val confidence: String, // LOW | MEDIUM | HIGH
    val note: String? = null,
    val parentReviewed: Boolean = false,
    val assessedAt: Long,
)

/** Single-row table (id = 1) for cross-restart learning state. */
@Entity(tableName = "app_state")
data class AppStateEntity(
    @PrimaryKey val id: Int = 1,
    val currentWeek: Int = 1,
    val sessionsCompleted: Int = 0,
    val contentVersion: String = "",
)

// ---------------------------------------------------------------------------
// P0-11: motivation & progress engine tables (schema v4). Purely additive -
// no existing table changed, so the 3 -> 4 migration only CREATEs new tables.
// ---------------------------------------------------------------------------

/** Adaptive in-session difficulty level per skill (0..4), with the explainable reason. */
@Entity(tableName = "difficulty_state")
data class DifficultyStateEntity(
    @PrimaryKey val skillId: String,
    val level: Int = 1,
    val lastReasonFa: String = "",
    val updatedAt: Long = 0L,
)

/** Latest value of one independent progress track (EFFORT / SKILL / PERSISTENCE). */
@Entity(tableName = "track_snapshot")
data class TrackSnapshotEntity(
    @PrimaryKey val trackId: String,
    val value: Int = 0,
    val explainFa: String = "[]", // JSON list of explainable Persian reasons
    val updatedAt: Long = 0L,
)

/** Permanently unlocked achievements - rewards can never be lost (no punishment). */
@Entity(tableName = "achievement_unlock")
data class AchievementUnlockEntity(
    @PrimaryKey val achievementId: String,
    val titleFa: String = "",
    val family: String = "",
    val unlockedAt: Long,
)

/** Motivation event log (for the impact metrics of mission section F). */
@Entity(tableName = "motivation_event")
data class MotivationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val refId: String = "",
    val createdAt: Long,
    val payloadJson: String = "",
)
