package com.footballiq.kids.domain.motivation

import com.footballiq.kids.domain.model.SkillProgress

/**
 * P0-11: the Player Journey (mission section A2.3).
 *
 * Eight stages mapped ONE-TO-ONE onto the eight real curriculum skills
 * (content levels 0..7). The mission's example stage names were aligned with
 * the real curriculum order (pass before dribble in this app) as the mission
 * itself requires ("ترتیب و معیار عبور باید با برنامه درسی واقعی هماهنگ شود").
 *
 * Promotion is tied ONLY to real mastery (assessment score >= 2, "independent
 * execution"), never to days-of-use or any time component.
 */
enum class JourneyStage(
    val order: Int,
    val titleFa: String,
    val subtitleFa: String,
    val skillLevel: Int,
) {
    ROOKIE(0, "تازه‌کار", "قدم اول: با زمین و توپ آشنا می‌شوی", 0),
    BALL_EXPLORER(1, "کاوشگر توپ", "کنترل اولیه توپ را یاد می‌گیری", 1),
    BALL_CONTROLLER(2, "مسلط به توپ", "توپ زیر فرمان پایت است", 2),
    PASSING_PLAYER(3, "پاس‌کار جوان", "پاس و دریافت، زبان تیم است", 3),
    DRIBBLING_EXPLORER(4, "دریبل‌باز", "با توپ حرکت می‌کنی و جهت عوض می‌کنی", 4),
    FINISHING_PLAYER(5, "گلزن", "شوت و ضربه نهایی", 5),
    SMART_PLAYER(6, "بازیکن باهوش", "تصمیم‌گیری و هوش بازی", 6),
    TEAM_PLAYER(7, "بازیکن تیمی", "همکاری و بازی تیمی", 7),
}

data class JourneyState(
    /** The stage the child is currently working on. */
    val currentStage: JourneyStage,
    /** Progress inside the current stage, 0f..1f (mastery of its skill). */
    val stageProgress: Float,
    /** Stages fully mastered (their skill assessed with score >= 2). */
    val masteredStages: Set<JourneyStage>,
    /** True right after the current stage's skill reached mastery (for the celebration). */
    val justMastered: Boolean = false,
)

object PlayerJourney {

    /** Mastery threshold for advancing a stage: "independent execution" (score 2). */
    const val MASTERY_SCORE = 2

    private val byLevel = JourneyStage.entries.associateBy { it.skillLevel }

    /**
     * [progressBySkill] must be keyed by skill id; [skillLevelOf] maps a skill id
     * to its curriculum level (0..7). The real content pack already provides
     * `Skill.level`; the mapping is injected to keep this engine pure.
     */
    fun evaluate(
        progressBySkill: Map<String, SkillProgress>,
        skillLevelOf: (String) -> Int?,
    ): JourneyState {
        val mastered = mutableSetOf<JourneyStage>()
        JourneyStage.entries.forEach { stage ->
            val p = progressBySkill.entries
                .firstOrNull { skillLevelOf(it.key) == stage.skillLevel }?.value
            if (p != null && p.assessed && p.score.value >= MASTERY_SCORE) mastered += stage
        }
        val current = JourneyStage.entries.firstOrNull { it !in mastered } ?: JourneyStage.TEAM_PLAYER
        val currentProgress = progressBySkill.entries
            .firstOrNull { skillLevelOf(it.key) == current.skillLevel }?.value
        val stageProgress = when {
            currentProgress == null || !currentProgress.assessed -> 0f
            else -> (currentProgress.score.value / 3f).coerceIn(0f, 1f)
        }
        return JourneyState(
            currentStage = current,
            stageProgress = stageProgress,
            masteredStages = mastered.toSet(),
        )
    }

    /** Stage for a raw skill level - used by the zone cards. */
    fun stageForLevel(level: Int): JourneyStage? = byLevel[level]
}
