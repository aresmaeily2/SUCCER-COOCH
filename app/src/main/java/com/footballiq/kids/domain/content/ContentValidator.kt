package com.footballiq.kids.domain.content

import com.footballiq.kids.domain.model.ContentPack

/**
 * Fail-fast validation of the content pack (PRD 6/13 + audit P0 rules).
 * Kept in the domain layer so the same rules are unit-testable without Android.
 */
object ContentValidator {

    fun validate(pack: ContentPack) {
        val errors = mutableListOf<String>()
        val lessonIds = pack.lessons.map { it.id }.toSet()
        val exerciseIds = pack.exercises.map { it.id }.toSet()
        val gameIds = pack.games.map { it.id }.toSet()
        val animationIds = pack.animations.map { it.id }.toSet()
        val skillIds = pack.skills.map { it.id }.toSet()

        pack.lessons.forEach { l ->
            if (l.skillId !in skillIds) errors.add("lesson ${l.id}: unknown skill ${l.skillId}")
            l.exerciseIds.forEach { if (it !in exerciseIds) errors.add("lesson ${l.id}: unknown exercise $it") }
        }
        pack.exercises.forEach { e ->
            if (e.skillId !in skillIds) errors.add("exercise ${e.id}: unknown skill ${e.skillId}")
            e.animationId?.let { if (it !in animationIds) errors.add("exercise ${e.id}: unknown animation $it") }
        }
        pack.games.forEach { g ->
            if (g.skillId !in skillIds) errors.add("game ${g.id}: unknown skill ${g.skillId}")
            g.animationId?.let { if (it !in animationIds) errors.add("game ${g.id}: unknown animation $it") }
            // P0-6 fix (F-1): games must declare where they can actually run.
            val validEnvIds = setOf("HOME", "FIELD")
            if (g.environments.isEmpty()) errors.add("game ${g.id}: no environments defined")
            g.environments.filter { it !in validEnvIds }
                .forEach { errors.add("game ${g.id}: unknown environment $it") }
        }
        pack.plan.forEach { w ->
            w.sessions.forEach { s ->
                s.lessonId?.let { if (it !in lessonIds) errors.add("week ${w.week}: unknown lesson $it") }
                s.exerciseIds.forEach { if (it !in exerciseIds) errors.add("week ${w.week}: unknown exercise $it") }
                s.gameId?.let { if (it !in gameIds) errors.add("week ${w.week}: unknown game $it") }
            }
        }
        pack.animations.forEach { a ->
            a.correctsErrorOf?.let { if (it !in animationIds) errors.add("animation ${a.id}: unknown correctsErrorOf $it") }
        }
        // Audit fix (P0): no active content without safety instructions, and no
        // multiplayer game without a real single-player adaptation.
        pack.exercises.forEach { e ->
            if (e.safety.isEmpty()) errors.add("exercise ${e.id}: missing safety warnings")
            if (e.environments.isEmpty()) errors.add("exercise ${e.id}: no environments defined")
        }
        pack.lessons.forEach { l ->
            if (l.safety.isEmpty()) errors.add("lesson ${l.id}: missing safety warnings")
        }
        pack.games.forEach { g ->
            if (g.safety.isEmpty()) errors.add("game ${g.id}: missing safety warnings")
            if (g.soloVariant.isNullOrBlank()) errors.add("game ${g.id}: missing soloVariant")
        }
        pack.assessments.forEach { a ->
            if (a.safety.isEmpty()) errors.add("assessment ${a.id}: missing safety warnings")
        }
        if (pack.plan.size != 12) errors.add("plan must contain 12 weeks, found ${pack.plan.size}")
        if (errors.isNotEmpty()) {
            throw IllegalStateException(
                "Content pack invalid (${errors.size} issues): ${errors.take(10).joinToString("; ")}"
            )
        }
    }
}
