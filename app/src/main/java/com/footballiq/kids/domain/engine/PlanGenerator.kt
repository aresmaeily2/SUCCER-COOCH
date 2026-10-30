package com.footballiq.kids.domain.engine

import com.footballiq.kids.domain.model.ContentPack
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Equipment
import com.footballiq.kids.domain.model.Exercise
import com.footballiq.kids.domain.model.GameScenario
import com.footballiq.kids.domain.model.LearningState
import com.footballiq.kids.domain.model.Lesson
import com.footballiq.kids.domain.model.PlayerProfile

/**
 * Builds today's training plan from the 12-week calendar (PRD section 5) and then
 * adapts it with the rule engine. The plan follows mastery, not the calendar:
 * if the player is not ready, the week stays and the reason is shown.
 */
data class TodayPlan(
    val week: Int,
    val weekTheme: String,
    val sessionType: String, // A | B | C
    val title: String,
    val skillId: String,
    val lesson: Lesson?,
    val exercises: List<Exercise>,
    val game: GameScenario?,
    val warmup: Exercise?,
    val cooldown: Exercise?,
    val reasons: List<String>,
    val adjusted: Boolean,
    val warnings: List<String>,
)

class PlanGenerator(private val engine: AdaptiveEngine = AdaptiveEngine()) {

    fun generate(
        profile: PlayerProfile,
        content: ContentPack,
        state: LearningState,
        context: Environment = profile.defaultEnvironment,
    ): TodayPlan {
        val week = state.currentWeek.coerceIn(1, 12)
        val weekPlan = content.plan.first { it.week == week }
        val doneInWeek = state.sessionsCompletedInWeek
        val planned = weekPlan.sessions[doneInWeek.coerceIn(0, weekPlan.sessions.size - 1)]

        val skillProgress = state.progressBySkill[planned.skillId]
            ?: com.footballiq.kids.domain.model.SkillProgress(skillId = planned.skillId)
        val recentForSkill = state.recentSessions.filter { it.skillId == planned.skillId }
        val decision = engine.decide(planned.skillId, skillProgress, recentForSkill)

        val reasons = mutableListOf(decision.reasonFa)
        val warnings = mutableListOf<String>()
        var adjusted = false

        // REST (rule 6): only warm-up/cool-down.
        if (decision.action == EngineAction.REST) {
            return TodayPlan(
                week = week, weekTheme = weekPlan.theme, sessionType = planned.type,
                title = "استراحت فعال امروز",
                skillId = planned.skillId, lesson = null,
                exercises = emptyList(),
                game = null,
                warmup = content.exerciseById(WARMUP_ID),
                cooldown = content.exerciseById(COOLDOWN_ID),
                reasons = reasons, adjusted = true, warnings = warnings,
            )
        }

        val lesson = planned.lessonId?.let { content.lessonById(it) }

        // CONSOLIDATE (rule 3): on a C game day, swap the game for a consolidation drill.
        var exerciseIds = planned.exerciseIds.toMutableList()
        var game: GameScenario? = planned.gameId?.let { content.gameById(it) }
        if (decision.action == EngineAction.CONSOLIDATE && planned.type == "C") {
            val consolidation = weekPlan.sessions.firstOrNull { it.type == "B" }
            if (consolidation != null) {
                exerciseIds = consolidation.exerciseIds.toMutableList()
                game = null
                adjusted = true
            }
        }

        // SIMPLIFY_APPLIED (rule 5): replace the game with the previous week's simpler game.
        if (decision.action == EngineAction.SIMPLIFY_APPLIED && game != null && week > 1) {
            val simpler = content.games.lastOrNull { it.week < week && it.skillId == planned.skillId }
                ?: content.games.lastOrNull { it.week < week }
            if (simpler != null && simpler.id != game.id) {
                game = simpler
                adjusted = true
            }
        }

        var exercises = exerciseIds.mapNotNull { content.exerciseById(it) }.toMutableList()

        // INTRODUCE (rule 1a): keep only the first (introductory) exercise.
        if (decision.action == EngineAction.INTRODUCE && exercises.size > 1) {
            exercises = mutableListOf(exercises.first())
            adjusted = true
        }

        // SIMPLIFY_AND_CORRECT (rules 1b/2): the child cannot perform the movement yet
        // or repeated failures were observed -> keep the easiest exercises of the plan
        // so the session stays within reach (the exercise page shows the easier variant).
        if (decision.action == EngineAction.SIMPLIFY_AND_CORRECT && exercises.size > 1) {
            val minLevel = exercises.minOf { it.level }
            exercises = exercises.filter { it.level == minLevel }.toMutableList()
            adjusted = true
        }

        // Environment + equipment filtering (PRD 6: home/outdoor variants).
        // Audit fix (P0): the session context is the environment the child actually
        // trains in NOW (chosen in-app when several are available). A field-only
        // exercise is never shown as a home exercise unless it has a valid, safe
        // home variant or a home alternative of the same skill.
        val env = context
        val usedAlternatives = mutableSetOf<String>()
        val kept = mutableListOf<Exercise>()
        for (ex in exercises) {
            val canDoHere = ex.environments.contains(env.id)
            val alternative = if (canDoHere) null else findAlternative(content, ex, planned.skillId, usedAlternatives)
            when {
                canDoHere -> kept.add(ex)
                // A real alternative exercise of the same skill is preferred.
                alternative != null && alternative.environments.contains(env.id) -> {
                    usedAlternatives += alternative.id
                    kept.add(alternative)
                    adjusted = true
                    reasons.add(
                        "«${ex.titleFa}» برای ${env.labelFa} طراحی شده است؛ نسخه «${alternative.titleFa}» جایگزین شد."
                    )
                }
                // Otherwise the in-place variant text (safe home/outdoor adaptation) is used.
                env == Environment.HOME && ex.homeVariant != null -> {
                    kept.add(ex) // variant text is shown on the exercise page
                }
                env == Environment.FIELD && ex.outdoorVariant != null -> kept.add(ex)
                else -> {
                    warnings.add("تمرین «${ex.titleFa}» در محیط انتخابی شما قابل اجرا نیست و حذف شد.")
                    adjusted = true
                }
            }
        }

        // Equipment check -> warning (never blocks, the exercise page shows alternatives).
        val available = profile.equipment.map { it.id }.toSet()
        val needed = kept.flatMap { it.equipment }.toSet() + (game?.let { setOf("BALL") } ?: emptySet())
        val missing = needed - available
        if (missing.isNotEmpty()) {
            val labels = missing.mapNotNull { Equipment.entries.firstOrNull { e -> e.id == it }?.labelFa }
            warnings.add("برخی تمرین‌ها به این تجهیزات نیاز دارند: ${labels.joinToString("، ")}. نسخه جایگزین در صفحه تمرین آمده است.")
        }

        return TodayPlan(
            week = week,
            weekTheme = weekPlan.theme,
            sessionType = planned.type,
            title = planned.title,
            skillId = planned.skillId,
            lesson = lesson,
            exercises = kept,
            game = game,
            warmup = content.exerciseById(WARMUP_ID),
            cooldown = content.exerciseById(COOLDOWN_ID),
            reasons = reasons,
            adjusted = adjusted || decision.action != EngineAction.CONTINUE,
            warnings = warnings,
        )
    }

    /** Home-friendly alternative exercise for the same skill; never reused inside one plan. */
    private fun findAlternative(
        content: ContentPack,
        ex: Exercise,
        skillId: String,
        usedAlternatives: Set<String>,
    ): Exercise? {
        if (ex.id.endsWith("-alt")) return null
        return content.exercises.firstOrNull {
            it.skillId == skillId && it.id.endsWith("-alt") &&
                it.id != ex.id && it.id !in usedAlternatives
        }
    }

    companion object {
        const val WARMUP_ID = "ex-warmup-dynamic"
        const val COOLDOWN_ID = "ex-cooldown"
    }
}
