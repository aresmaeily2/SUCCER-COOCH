package com.footballiq.kids.domain.engine

import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.domain.model.SessionResult

/**
 * Rule-based adaptive engine (PRD section 7).
 * Every decision carries a Persian, player-readable reason - PRD requires that
 * "هر تصمیم موتور باید دلیل قابل مشاهده داشته باشد".
 *
 * Rule order (safety first):
 *   6. fatigue / pain -> rest
 *   1. unassessed skill -> introductory practice
 *   2. repeated errors -> simplify + corrective training
 *   3. independent but unstable -> consolidation
 *   5. game weaker than practice -> simpler applied practice
 *   4. reliable across sessions & contexts -> advance (via PromotionPolicy)
 *   else -> continue
 */
enum class EngineAction {
    REST,
    INTRODUCE,
    SIMPLIFY_AND_CORRECT,
    CONSOLIDATE,
    SIMPLIFY_APPLIED,
    ADVANCE,
    CONTINUE,
}

data class EngineDecision(
    val skillId: String,
    val action: EngineAction,
    val reasonFa: String,
)

class AdaptiveEngine(private val promotionPolicy: PromotionPolicy = PromotionPolicy()) {

    fun decide(
        skillId: String,
        progress: SkillProgress,
        recentSessionsForSkill: List<SessionResult>,
    ): EngineDecision {
        val last = recentSessionsForSkill.maxByOrNull { it.completedAt }

        // Rule 6 - fatigue or pain overrides everything (safety).
        if (last != null && last.fatigue == FatigueReport.PAIN) {
            return EngineDecision(
                skillId, EngineAction.REST,
                "در آخرین جلسه درد یا ناراحتی گزارش شده است؛ امروز تمرین متوقف می‌شود و بعد از بهبود ادامه می‌دهیم."
            )
        }
        if (last != null && last.fatigue == FatigueReport.TIRED) {
            return EngineDecision(
                skillId, EngineAction.REST,
                "در آخرین جلسه خستگی گزارش شده است؛ امروز فقط تمرین کوتاه و سبک پیشنهاد می‌شود."
            )
        }

        // Rule 1a - skill never assessed -> introductory practice.
        // Audit fix: "not assessed" is checked with the explicit flag, never
        // inferred from a numeric score of 0.
        if (!progress.assessed) {
            return EngineDecision(
                skillId, EngineAction.INTRODUCE,
                "این مهارت هنوز ارزیابی نشده است؛ با تمرین مقدماتی شروع می‌کنیم."
            )
        }

        // Rule 1b - assessed with the lowest rubric score (0 = "cannot perform the
        // movement yet") is a REAL assessment result, not a missing one: it leads
        // to simplified, help-based practice instead of the standard plan.
        if (progress.score == SkillScore.NOT_YET) {
            return EngineDecision(
                skillId, EngineAction.SIMPLIFY_AND_CORRECT,
                "ارزیابی انجام شده و اجرای حرکت هنوز ممکن نیست؛ اشکالی ندارد! با نسخه ساده‌تر و کمک بزرگ‌ترها ادامه می‌دهیم."
            )
        }

        // Rule 2 - repeated errors across recent sessions -> simplify + correction.
        val lastTwo = recentSessionsForSkill.sortedByDescending { it.completedAt }.take(2)
        if (lastTwo.size == 2 && lastTwo.all { it.successRate < REPEATED_ERROR_RATE }) {
            return EngineDecision(
                skillId, EngineAction.SIMPLIFY_AND_CORRECT,
                "در دو جلسه اخیر اجرای موفق کم بوده است؛ تمرین ساده‌تر همراه با آموزش اصلاح اشتباه پیشنهاد می‌شود."
            )
        }

        // Rule 5 - game application weaker than practice -> simpler applied practice.
        val gameSessions = recentSessionsForSkill.filter { it.gameApplied && it.gameSuccessRate != null }
        val practiceSessions = recentSessionsForSkill.filter { !it.gameApplied }
        val avgGame = gameSessions.mapNotNull { it.gameSuccessRate }.average()
        val avgPractice = practiceSessions.map { it.successRate.toDouble() }.average()
        if (gameSessions.isNotEmpty() && practiceSessions.isNotEmpty() &&
            avgGame < avgPractice - GAME_GAP && avgGame < GAME_FAIL_RATE
        ) {
            return EngineDecision(
                skillId, EngineAction.SIMPLIFY_APPLIED,
                "در بازی کوچک، اجرای این مهارت از تمرین ضعیف‌تر بوده است؛ یک تمرین کاربردی ساده‌تر پیشنهاد می‌کنیم."
            )
        }

        // Rule 4 - reliable across multiple sessions and contexts -> advance.
        // (Checked before consolidation: strong cross-session evidence outranks it.)
        val promotion = promotionPolicy.evaluate(progress, recentSessionsForSkill)
        if (promotion.canPromote && progress.score.value < SkillScore.RELIABLE.value) {
            return EngineDecision(
                skillId, EngineAction.ADVANCE,
                "این مهارت در چند جلسه و موقعیت متفاوت قابل اتکا بوده است؛ مرحله بعدی پیشنهاد می‌شود. " +
                    promotion.reasonsFa.joinToString(" ")
            )
        }

        // Rule 3 - independent but unstable -> consolidation.
        if (progress.score == SkillScore.INDEPENDENT_UNSTABLE) {
            return EngineDecision(
                skillId, EngineAction.CONSOLIDATE,
                "حرکت را مستقل اجرا می‌کنی ولی هنوز پایدار نیست؛ تمرین تثبیت پیشنهاد می‌شود تا مطمئن شویم."
            )
        }

        return EngineDecision(
            skillId, EngineAction.CONTINUE,
            if (progress.score.value >= SkillScore.RELIABLE.value)
                "این مهارت قابل اتکا است؛ با تمرین‌های متنوع آن را زنده نگه می‌داریم."
            else
                "ادامه تمرین منظم این مهارت برای رسیدن به اجرای قابل اتکا لازم است."
        )
    }

    companion object {
        const val REPEATED_ERROR_RATE = 0.40f
        const val GAME_GAP = 0.20
        const val GAME_FAIL_RATE = 0.55
    }
}
