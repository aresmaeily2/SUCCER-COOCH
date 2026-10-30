package com.footballiq.kids.domain.progress

import com.footballiq.kids.domain.model.SkillProgress
import kotlinx.serialization.Serializable

/** Minimal session summary the report needs - keeps the domain free of storage types. */
data class SessionSummary(val week: Int, val durationMin: Int)

@Serializable
data class WeeklyBucket(val week: Int, val sessions: Int, val minutes: Int)

data class ParentReport(
    val totalSessions: Int,
    val totalMinutes: Int,
    val weekly: List<WeeklyBucket>,
    val learnedSkills: List<SkillProgress>, // assessed and score >= 2
    val skillsNeedingPractice: List<SkillProgress>, // practiced but unassessed or score <= 1
    val nextWeekSuggestionFa: String,
    val streakWeeks: Int,
)

data class Achievement(val id: String, val titleFa: String, val descriptionFa: String, val earned: Boolean)

/**
 * Pure parent-facing report logic (PRD 4.7). Kept free of database types so the
 * report rules are unit-testable without any storage.
 */
object ParentReportBuilder {

    fun buildReport(
        sessions: List<SessionSummary>,
        progress: List<SkillProgress>,
        currentWeek: Int,
        skillTitles: Map<String, String>,
    ): ParentReport {
        val weekly = (1..12).map { week ->
            val inWeek = sessions.filter { it.week == week }
            WeeklyBucket(
                week = week,
                sessions = inWeek.size,
                minutes = inWeek.sumOf { it.durationMin },
            )
        }.filter { it.sessions > 0 }
        // Audit fix: only an ASSESSED skill can be reported as learned; a score
        // value alone (including 0) never implies anything.
        val learned = progress.filter { it.assessed && it.score.value >= 2 }
        // Practiced skills that are still unassessed or assessed at 0/1 need practice too.
        val needing = progress.filter { it.practiceCount > 0 && (!it.assessed || it.score.value <= 1) }
        val streak = weekly.sortedByDescending { it.week }
            .fold(0) { acc, bucket -> if (bucket.sessions >= 3) acc + 1 else acc }

        val suggestion = when {
            needing.isNotEmpty() ->
                "هفته بعد روی «${skillTitles[needing.first().skillId] ?: needing.first().skillId}» تمرکز کنیم؛ این مهارت هنوز به تثبیت نیاز دارد."
            currentWeek < 12 ->
                "برنامه هفته $currentWeek ادامه دارد؛ سه جلسه این هفته را کامل کنید تا هفته بعد فعال شود."
            else -> "برنامه ۱۲ هفته کامل شده است؛ با مرور دوره‌ای مهارت‌ها مسیر را زنده نگه دارید."
        }

        return ParentReport(
            totalSessions = sessions.size,
            totalMinutes = sessions.sumOf { it.durationMin },
            weekly = weekly,
            learnedSkills = learned,
            skillsNeedingPractice = needing,
            nextWeekSuggestionFa = suggestion,
            streakWeeks = streak,
        )
    }

    fun achievements(totalSessions: Int, totalMinutes: Int, progress: List<SkillProgress>, weeksDone: Int): List<Achievement> = listOf(
        Achievement("first_session", "اولین جلسه", "اولین جلسه تمرین را کامل کردی.", totalSessions >= 1),
        Achievement("three_sessions", "سه جلسه پیوسته", "سه جلسه تمرین را پشت سر هم کامل کردی.", totalSessions >= 3),
        Achievement("first_control", "دوست توپ", "اولین مهارت کنترل را یاد گرفتی.", progress.any { it.assessed && it.score.value >= 2 }),
        Achievement("six_sessions", "شش جلسه تمرین", "شش جلسه کامل شدی؛ ثبات یعنی قهرمانی.", totalSessions >= 6),
        Achievement("reliable_skill", "مهارت قابل اتکا", "یک مهارت را به سطح قابل اتکا رساندی.", progress.any { it.assessed && it.score.value >= 3 }),
        Achievement("first_month", "یک ماه فوتبال", "چهار هفته برنامه را کامل کردی.", weeksDone >= 4),
        Achievement("ten_sessions", "ده جلسه تمرین", "ده جلسه کامل شدی؛ آینده‌ات روشن است.", totalSessions >= 10),
        Achievement("full_plan", "دوازده هفته کامل", "کل برنامه ۱۲ هفته را به پایان رساندی!", weeksDone >= 12),
    )
}
