package com.footballiq.kids.domain.model

/**
 * Learning progress models (PRD sections 7 & 8).
 * Score scale 0..3 is the PRD assessment scale; speed is never the criterion.
 *
 * P0 audit fix: "never assessed" and "assessed with score 0" are DIFFERENT
 * states. The assessment content uses score 0 = "the child cannot perform the
 * movement yet", so SkillScore no longer contains an UNASSESSED value and
 * SkillProgress carries an explicit `assessed` flag instead.
 */

enum class SkillScore(val value: Int, val labelFa: String) {
    NOT_YET(0, "هنوز نمی‌تواند انجام دهد"),
    WITH_HELP(1, "با راهنمایی انجام می‌دهد"),
    INDEPENDENT_UNSTABLE(2, "مستقل ولی ناپایدار"),
    RELIABLE(3, "اجرای مستقل و قابل اتکا");

    companion object {
        /**
         * Maps a stored 0..3 rubric value. Unknown values fall back to NOT_YET;
         * whether the skill was assessed at all is carried by SkillProgress.assessed,
         * never inferred from the numeric score.
         */
        fun from(value: Int): SkillScore = entries.firstOrNull { it.value == value } ?: NOT_YET
    }
}

/** Where a recorded number came from - used as the data-confidence field (PRD 4.6). */
enum class DataSource(val id: String, val labelFa: String) {
    SELF("SELF", "خودِ بازیکن"),
    PARENT("PARENT", "والد"),
    ENGINE("ENGINE", "موتور تطبیق");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.id == id } ?: ENGINE
    }
}

enum class Confidence(val id: String, val labelFa: String) {
    LOW("LOW", "کم"),
    MEDIUM("MEDIUM", "متوسط"),
    HIGH("HIGH", "زیاد");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class FatigueReport(val id: String, val labelFa: String) {
    OK("OK", "حالم خوب است"),
    TIRED("TIRED", "کمی خسته‌ام"),
    PAIN("PAIN", "درد یا ناراحتی دارم");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.id == id } ?: OK
    }
}

enum class Difficulty(val id: String, val labelFa: String) {
    EASY("EASY", "آسان بود"),
    OK("OK", "مناسب بود"),
    HARD("HARD", "سخت بود");

    companion object {
        fun from(id: String) = entries.firstOrNull { it.id == id } ?: OK
    }
}

data class ExerciseResult(
    val exerciseId: String,
    val skillId: String,
    val repsDone: Int = 0,
    /** 0f..1f guided self/parent estimate of successful executions */
    val successRate: Float = 0f,
    val difficulty: Difficulty = Difficulty.OK,
    val helpNeeded: Boolean = false,
)

data class SessionResult(
    val sessionId: Long,
    val week: Int,
    val sessionType: String, // A | B | C
    val skillId: String,
    val context: Environment,
    val durationMin: Int,
    val completedAt: Long,
    val exerciseResults: List<ExerciseResult>,
    val fatigue: FatigueReport = FatigueReport.OK,
    val gameApplied: Boolean = false,
    val gameSuccessRate: Float? = null,
) {
    /** Weighted success rate across the session's exercises (0f..1f). */
    val successRate: Float
        get() {
            val items = exerciseResults
            if (items.isEmpty()) return 0f
            return items.map { it.successRate }.average().toFloat().coerceIn(0f, 1f)
        }
}

data class SkillProgress(
    val skillId: String,
    val score: SkillScore = SkillScore.NOT_YET,
    /** True only after a real assessment was recorded. score alone never implies this. */
    val assessed: Boolean = false,
    val practiceCount: Int = 0,
    val successSessions: Int = 0, // sessions with successRate >= 0.70
    val evidenceVariety: Int = 0, // distinct exercises where success was observed
    val gameEvidence: Boolean = false,
    val parentConfirmed: Boolean = false,
    val lastPracticedAt: Long? = null,
    val updatedAt: Long = 0L,
) {
    /** UI label that keeps "not assessed" and "assessed with 0" visibly different. */
    val scoreLabelFa: String
        get() = if (assessed) score.labelFa else "هنوز ارزیابی نشده"
}

/** Overall learner state handed to the adaptive engine and the UI. */
data class LearningState(
    val currentWeek: Int,
    val sessionsCompletedTotal: Int,
    val sessionsCompletedInWeek: Int,
    val progressBySkill: Map<String, SkillProgress>,
    val recentSessions: List<SessionResult>,
)
