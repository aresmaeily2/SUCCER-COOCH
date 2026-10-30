package com.footballiq.kids.domain.model

import kotlinx.serialization.Serializable

/**
 * Versioned football-training content pack (PRD section 6 & 13).
 * Loaded from the JSON files under `assets/content` by ContentRepository and kept immutable in memory.
 */

@Serializable
data class ContentPack(
    val contentVersion: String,
    val skills: List<Skill>,
    val lessons: List<Lesson>,
    val exercises: List<Exercise>,
    val assessments: List<Assessment>,
    val games: List<GameScenario>,
    val animations: List<MotionAnimation>,
    val plan: List<WeekPlan>,
) {
    fun exerciseById(id: String): Exercise? = exercises.firstOrNull { it.id == id }
    fun lessonById(id: String): Lesson? = lessons.firstOrNull { it.id == id }
    fun skillById(id: String): Skill? = skills.firstOrNull { it.id == id }
    fun gameById(id: String): GameScenario? = games.firstOrNull { it.id == id }
    fun assessmentById(id: String): Assessment? = assessments.firstOrNull { it.id == id }
    fun animationById(id: String): MotionAnimation? = animations.firstOrNull { it.id == id }
    fun skillOfLevel(level: Int): Skill? = skills.firstOrNull { it.level == level }
}

@Serializable
data class Skill(
    val id: String,
    val level: Int, // 0..7, matches PRD section 5 ladder
    val title: String,
    val titleEn: String,
    val goal: String,
    val lessonIds: List<String>,
)

@Serializable
data class Mistake(
    val mistake: String,
    val fix: String,
)

@Serializable
data class Lesson(
    val id: String,
    val skillId: String,
    val title: String,
    val summary: String,
    val objective: String,
    val animationId: String? = null,
    val errorAnimationId: String? = null,
    val steps: List<String>,
    val keyPoints: List<String>,
    val commonMistakes: List<Mistake>,
    val exerciseIds: List<String>,
    val safety: List<String>,
    val equipment: List<String>,
)

/** A single drill record; every mandatory PRD section-6 field is present. */
@Serializable
data class Exercise(
    val id: String,
    val titleFa: String,
    val titleEn: String = "",
    val lessonId: String? = null,
    val skillId: String,
    val level: Int,
    val ageRange: String,
    val objective: String,
    val prerequisites: List<String> = emptyList(),
    val equipment: List<String> = emptyList(),
    val environments: List<String> = listOf("HOME", "FIELD"),
    val durationMin: Int,
    val reps: String,
    val steps: List<String>,
    val animationId: String? = null,
    val tips: List<String> = emptyList(),
    val commonMistakes: List<Mistake> = emptyList(),
    val easier: String? = null,
    val harder: String? = null,
    val successCriteria: String,
    val evaluationMethod: String,
    val safety: List<String> = emptyList(),
    val homeVariant: String? = null,
    val outdoorVariant: String? = null,
    val contentVersion: String = "1.0.0",
)

@Serializable
data class Assessment(
    val id: String,
    val title: String,
    val skillId: String,
    val type: String, // INITIAL | SKILL | PERIODIC
    val exerciseId: String? = null,
    val instructions: String,
    /** score ("0".."3") -> observable behaviour description, PRD section 8 */
    val criteria: Map<String, String>,
    val checks: List<String>,
    val safety: List<String> = emptyList(),
)

@Serializable
data class GameScenario(
    val id: String,
    val title: String,
    val week: Int,
    val skillId: String,
    val players: String,
    val setup: String,
    val rules: List<String>,
    val successCriteria: String,
    val safety: List<String> = emptyList(),
    /** Audit fix (P0): a real single-player adaptation, required for every game that needs another person. */
    val soloVariant: String? = null,
    val animationId: String? = null,
    /**
     * P0-6 fix (finding F-1): environments the whole game is playable in.
     * Default is BOTH environments so older content packs that predate this
     * field keep working unchanged - a missing field must never cause a game
     * to be silently dropped (backward compatibility requirement). New packs
     * must declare it explicitly and the content validator enforces non-empty,
     * valid values.
     */
    val environments: List<String> = listOf("HOME", "FIELD"),
) {
    /** True when the game can run in the given environment id (HOME/FIELD). */
    fun playableIn(environmentId: String): Boolean = environments.contains(environmentId)
}

/** Data-driven 2D motion diagram rendered by MotionDiagram composable. */
@Serializable
data class MotionAnimation(
    val id: String,
    val title: String,
    val type: String, // CORRECT | ERROR
    val correctsErrorOf: String? = null, // for ERROR type: id of the CORRECT animation it explains
    val view: String = "TOP",
    val durationSec: Int = 6,
    val elements: List<AnimElement>,
)

@Serializable
data class AnimElement(
    val kind: String, // PLAYER | BALL | CONE | GOAL | ARROW | ZONE | LABEL
    val x: Float = 0f,
    val y: Float = 0f,
    /** Audit fix (P1): ZONE elements define their size in relative units (0..1). */
    val w: Float = 0f,
    val h: Float = 0f,
    val path: List<List<Float>> = emptyList(),
    val label: String? = null,
    val side: String? = null,
)

@Serializable
data class WeekPlan(
    val week: Int,
    val theme: String,
    val sessions: List<PlannedSession>,
)

@Serializable
data class PlannedSession(
    val type: String, // A | B | C
    val title: String,
    val skillId: String,
    val lessonId: String? = null,
    val exerciseIds: List<String> = emptyList(),
    val gameId: String? = null,
)
