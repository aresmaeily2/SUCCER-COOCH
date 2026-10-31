package com.footballiq.kids.domain.motivation

import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.domain.model.SessionResult
import com.footballiq.kids.domain.model.SkillProgress

/**
 * P0-11: three INDEPENDENT progress tracks (mission section A2.2).
 *
 * Weakness in one track must never hide growth in the others: a child who
 * trains hard but is still building a skill still SEES effort and persistence
 * grow. Every number is derived ONLY from real stored training data, is
 * computed over a rolling window and is NEVER decreased by absence (no
 * punishment for rest days). Each value ships with an explainable, non-shaming
 * Persian breakdown so a parent can ask "why this number?" and get a real
 * answer.
 */
enum class TrackKind(val id: String, val labelFa: String, val descriptionFa: String) {
    EFFORT("EFFORT", "تلاش", "شروع، ادامه دادن و بازگشت به تمرین"),
    SKILL("SKILL", "مهارت", "اجرای دقیق‌تر و مستقل‌تر تکنیک‌ها"),
    PERSISTENCE("PERSISTENCE", "پشتکار", "امتحان دوباره بعد از اشتباه و ادامه مسیر دشوار"),
}

data class TrackValue(
    val kind: TrackKind,
    /** 0..100 */
    val value: Int,
    /** Explainable reasons for the current value. */
    val explainFa: List<String>,
)

data class ProgressTracks(
    val effort: TrackValue,
    val skill: TrackValue,
    val persistence: TrackValue,
) {
    val all: List<TrackValue> get() = listOf(effort, skill, persistence)
}

object ProgressTracksCalculator {

    /** Rolling window used for the "recent behaviour" parts of the tracks. */
    const val WINDOW_DAYS = 14
    private const val WINDOW_MS = WINDOW_DAYS * 24L * 60L * 60L * 1000L
    private const val THREE_DAYS_MS = 3L * 24 * 60 * 60 * 1000

    /**
     * [sessions] = completed sessions (any order),
     * [progressBySkill] = current skill mastery records,
     * [skillCount] = total number of curriculum skills (for the coverage term),
     * [now] = "current time" (injectable for tests).
     */
    fun compute(
        sessions: List<SessionResult>,
        progressBySkill: Map<String, SkillProgress>,
        skillCount: Int,
        now: Long = System.currentTimeMillis(),
    ): ProgressTracks {
        val recent = sessions.filter { now - it.completedAt <= WINDOW_MS }
        return ProgressTracks(
            effort = effort(recent),
            skill = skill(progressBySkill, skillCount),
            persistence = persistence(recent, progressBySkill, now),
        )
    }

    private fun effort(recent: List<SessionResult>): TrackValue {
        val reasons = mutableListOf<String>()
        var value = 0

        val completed = recent.size
        value += (completed * 15).coerceAtMost(60)
        if (completed > 0) {
            reasons += "در ${faDigits(WINDOW_DAYS)} روز گذشته ${faDigits(completed)} جلسه تمرین را کامل کردی."
        } else {
            reasons += "با کامل کردن اولین جلسه، حلقه تلاش شروع به پر شدن می‌کند."
        }

        // "return after difficulty": a session that followed a weak one within 3 days.
        val sorted = recent.sortedBy { it.completedAt }
        val returned = sorted.zipWithNext().any { (prev, next) ->
            prev.successRate < 0.5f && next.completedAt - prev.completedAt <= THREE_DAYS_MS
        }
        if (returned) {
            value += 20
            reasons += "بعد از یک تمرین سخت، برگشتی و دوباره امتحان کردی. این یعنی تلاش واقعی."
        }

        // "meaningful attempts": exercises actually attempted (reps recorded).
        val withReps = recent.flatMap { it.exerciseResults }
        if (withReps.isNotEmpty() && withReps.all { it.repsDone > 0 }) {
            value += 20
            reasons += "تمرین‌ها را واقعاً انجام دادی؛ تکرارها ثبت شده‌اند."
        }

        return TrackValue(TrackKind.EFFORT, value.coerceIn(0, 100), reasons)
    }

    private fun skill(progressBySkill: Map<String, SkillProgress>, skillCount: Int): TrackValue {
        val reasons = mutableListOf<String>()
        val assessed = progressBySkill.values.filter { it.assessed }
        val mastery = if (assessed.isEmpty()) 0f
        else assessed.map { it.score.value / 3f }.average().toFloat()
        val coverage = if (skillCount <= 0) 0f else assessed.size.toFloat() / skillCount
        val value = ((mastery * 80f) + (coverage * 20f)).toInt().coerceIn(0, 100)

        val independent = assessed.filter { it.score.value >= 2 }
        when {
            independent.isNotEmpty() ->
                reasons += "${faDigits(independent.size)} مهارت را مستقل (یا بهتر) اجرا می‌کنی."
            assessed.isNotEmpty() ->
                reasons += "ارزیابی‌ها مسیر تمرین بعدی را روشن می‌کنند؛ هر تمرین مهارت را دقیق‌تر می‌کند."
            else -> reasons += "با اولین ارزیابی، حلقه مهارت روشن می‌شود."
        }
        return TrackValue(TrackKind.SKILL, value, reasons)
    }

    private fun persistence(
        recent: List<SessionResult>,
        progressBySkill: Map<String, SkillProgress>,
        now: Long,
    ): TrackValue {
        val reasons = mutableListOf<String>()
        var value = 0

        // "retry after error": sessions that finished despite weak exercises.
        val finishedDespiteDifficulty = recent.count { session ->
            session.exerciseResults.isNotEmpty() && session.exerciseResults.any { it.successRate < 0.5f }
        }
        if (finishedDespiteDifficulty > 0) {
            value += (finishedDespiteDifficulty * 25).coerceAtMost(50)
            reasons += "${faDigits(finishedDespiteDifficulty)} بار با تمرین دشوار روبه‌رو شدی و جلسه را تمام کردی."
        }

        // "voluntary return to an unfinished skill" (>=3 days gap since last practice).
        val returns = recent.count { session ->
            val p = progressBySkill[session.skillId]
            val last = p?.lastPracticedAt
            p != null && p.score.value < 2 && last != null &&
                session.completedAt - last >= THREE_DAYS_MS && session.completedAt <= now
        }
        if (returns > 0) {
            value += (returns * 25).coerceAtMost(50)
            reasons += "دوباره سراغ مهارتی رفتی که هنوز کامل نشده بود. این همان پشتکار قهرمان‌هاست."
        }

        if (reasons.isEmpty()) reasons += "هر بار بعد از اشتباه دوباره امتحان کنی، این حلقه پر می‌شود."
        return TrackValue(TrackKind.PERSISTENCE, value.coerceIn(0, 100), reasons)
    }
}
