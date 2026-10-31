package com.footballiq.kids.domain.motivation

import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.SessionResult
import com.footballiq.kids.domain.model.SkillProgress

/**
 * P0-11: the achievement system (mission section A2.6).
 *
 * Families: Skill Badges, Milestone Rewards, Personal Best, Consistency
 * Recognition, Technique Mastery, Practice Completion, Exploration Rewards.
 *
 * Hard rules (each covered by a test):
 *  - Rewards are LOW-COST and LOW-PRESSURE: they are derived only from real
 *    training data and can never be lost. Nothing here encourages volume over
 *    quality (no reward for excessive sessions) - milestones are capped and
 *    "personal best" compares the child only with their own earlier best.
 *  - No leaderboard, no humiliation, no absence penalty: an unlocked
 *    achievement is permanent; rest days earn the "return-strong" recognition
 *    instead of any punishment.
 */
enum class AchievementFamily(val labelFa: String) {
    PRACTICE("تکمیل تمرین"),
    SKILL_BADGE("نشان مهارت"),
    MASTERY("تسلط بر تکنیک"),
    PERSONAL_BEST("رکورد شخصی"),
    MILESTONE("نقطه عطف"),
    CONSISTENCY("استمراری که استراحت را هم می‌فهمد"),
    PERSISTENCE("پشتکار"),
    EXPLORATION("کاوش"),
}

data class AchievementDef(
    val id: String,
    val titleFa: String,
    val descriptionFa: String,
    val family: AchievementFamily,
)

object AchievementEngine {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    /**
     * Returns the definitions that SHOULD be unlocked given the real data,
     * excluding [alreadyUnlocked]. Pure and deterministic.
     *
     * [sessions] all completed sessions (newest first or any order),
     * [progressBySkill] current mastery records, [currentWeek] the program week,
     * [skillLevelOf]/[skillTitleOf] curriculum accessors.
     */
    fun evaluate(
        sessions: List<SessionResult>,
        progressBySkill: Map<String, SkillProgress>,
        currentWeek: Int,
        alreadyUnlocked: Set<String>,
        skillLevelOf: (String) -> Int?,
        skillTitleOf: (String) -> String,
    ): List<AchievementDef> {
        val earned = mutableListOf<AchievementDef>()
        val sorted = sessions.sortedBy { it.completedAt }
        val count = sorted.size

        // ---- Practice Completion ----
        if (count >= 1) earned += AchievementDef(
            "practice-first", "اولین قدم", "اولین جلسه تمرینت را کامل کردی.", AchievementFamily.PRACTICE,
        )
        if (count >= 10) earned += AchievementDef(
            "practice-10", "ده تمرین پیوسته", "ده جلسه کامل: تمرین منظم دارد برایت عادت می‌شود.", AchievementFamily.PRACTICE,
        )
        if (count >= 25) earned += AchievementDef(
            "practice-25", "بیست‌وپنج جلسه", "بیست‌وپنج جلسه تمرین کامل شد؛ مسیر طولانی را قدم‌به‌قدم رفتی.", AchievementFamily.PRACTICE,
        )

        // ---- Skill Badges + Technique Mastery ----
        progressBySkill.forEach { (skillId, p) ->
            val title = skillTitleOf(skillId)
            if (p.assessed && p.score.value >= 2) earned += AchievementDef(
                "skill-badge-$skillId", "نشان «$title»", "این مهارت را مستقل اجرا می‌کنی.", AchievementFamily.SKILL_BADGE,
            )
            if (p.assessed && p.score.value >= 3) earned += AchievementDef(
                "mastery-$skillId", "تسلط: $title", "اجرای این تکنیک برایت قابل اتکا شده است.", AchievementFamily.MASTERY,
            )
        }

        // ---- Personal Best (only against the child's own earlier best) ----
        sessions.groupBy { it.skillId }.forEach { (skillId, list) ->
            val ordered = list.sortedBy { it.completedAt }
            if (ordered.size >= 2) {
                val bestBefore = ordered.dropLast(1).maxOf { it.successRate }
                val last = ordered.last()
                if (last.successRate > bestBefore) {
                    val title = skillTitleOf(skillId)
                    earned += AchievementDef(
                        "personal-best-$skillId", "رکورد جدید: $title",
                        "امروز بهتر از همیشه تمرین را اجرا کردی.", AchievementFamily.PERSONAL_BEST,
                    )
                }
            }
        }

        // ---- Milestones ----
        if (currentWeek > 4) earned += AchievementDef(
            "milestone-weeks-4", "یک‌ماهه فوتبالی", "چهار هفته از برنامه را طی کردی.", AchievementFamily.MILESTONE,
        )
        if (currentWeek > 12) earned += AchievementDef(
            "milestone-weeks-12", "یک فصل کامل", "دوازده هفته برنامه را کامل کردی.", AchievementFamily.MILESTONE,
        )

        // ---- Consistency Recognition (rest-friendly, never punitive) ----
        val returnedAfterBreak = sorted.zipWithNext().any { (prev, next) ->
            next.completedAt - prev.completedAt >= 3 * DAY_MS
        }
        if (returnedAfterBreak) earned += AchievementDef(
            "return-strong", "بازگشت قهرمانانه", "بعد از چند روز استراحت، دوباره به تمرین برگشتی. استراحت هم بخشی از تمرین است.", AchievementFamily.CONSISTENCY,
        )

        // ---- Persistence-flavoured challenge ----
        val hardButDone = sorted.any { s ->
            s.exerciseResults.any { it.difficulty.name == "HARD" } && s.successRate >= 0.6f
        }
        if (hardButDone) earned += AchievementDef(
            "hard-challenge", "چالش سخت را تمام کردی", "تمرینی را که سخت بود، نصفه رها نکردی.", AchievementFamily.PERSISTENCE,
        )

        // ---- Exploration ----
        val contexts = sorted.map { it.context }.toSet()
        if (Environment.HOME in contexts && Environment.FIELD in contexts) earned += AchievementDef(
            "explorer-home-field", "خانه و زمین", "هم در خانه و هم در زمین تمرین کردی.", AchievementFamily.EXPLORATION,
        )
        val variety4 = progressBySkill.values.any { it.evidenceVariety >= 4 }
        if (variety4) earned += AchievementDef(
            "variety-4", "چهار تمرین، یک مهارت", "در یک مهارت، چهار تمرین متفاوت را خوب اجرا کردی.", AchievementFamily.EXPLORATION,
        )

        return earned.filter { it.id !in alreadyUnlocked }
    }
}
