package com.footballiq.kids.domain.engine

import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import com.footballiq.kids.domain.model.SessionResult

/**
 * Promotion policy (PRD section 7 - "سیاست ارتقای مهارت").
 *
 * Experimental initial threshold: at least 70% successful execution in TWO
 * separate sessions, plus evidence of appropriate execution in one varied
 * exercise or a small game. A single lucky execution must never promote.
 * Values are configurable because they must be tuned with a real coach.
 */
data class PromotionResult(
    val canPromote: Boolean,
    val reasonsFa: List<String>,
    val missingFa: List<String>,
)

class PromotionPolicy(
    val successThreshold: Double = 0.70,
    val requiredSessions: Int = 2,
) {

    fun evaluate(
        progress: SkillProgress,
        recentSessionsForSkill: List<SessionResult>,
    ): PromotionResult {
        val reasons = mutableListOf<String>()
        val missing = mutableListOf<String>()

        // Must already be independent (score >= 2).
        if (progress.score.value < SkillScore.INDEPENDENT_UNSTABLE.value) {
            missing.add("مهارت باید حداقل «مستقل» ارزیابی شود.")
        } else {
            reasons.add("مهارت در سطح مستقل ارزیابی شده است.")
        }

        // Two separate sessions (distinct days) above threshold.
        val qualifying = recentSessionsForSkill
            .filter { it.successRate >= successThreshold }
            .distinctBy { it.completedAt / DAY_MS } // distinct calendar days
        if (qualifying.size < requiredSessions) {
            missing.add("حداقل $requiredSessions جلسه مجزا با اجرای موفق ۷۰٪ یا بیشتر لازم است؛ فعلاً ${qualifying.size} جلسه ثبت شده است.")
        } else {
            reasons.add("در ${qualifying.size} جلسه مجزا اجرای موفق بالای آستانه ثبت شده است.")
        }

        // Evidence in more than one context (different exercises / game).
        val hasVariety = progress.evidenceVariety >= 2 || progress.gameEvidence
        if (!hasVariety) {
            missing.add("شواهد اجرای مناسب در یک تمرین متنوع یا بازی کوچک لازم است.")
        } else {
            reasons.add("شواهد اجرا در موقعیت‌های متنوع (تمرین/بازی) ثبت شده است.")
        }

        // Parent confirmation adds trust but is not blocking in the MVP.
        if (progress.parentConfirmed) reasons.add("والد ارزیابی را تأیید کرده است.")

        return PromotionResult(
            canPromote = missing.isEmpty(),
            reasonsFa = reasons,
            missingFa = missing,
        )
    }

    companion object {
        private const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
