package com.footballiq.kids.data.repo

import android.content.Context
import com.footballiq.kids.domain.model.Assessment
import com.footballiq.kids.domain.model.ContentPack
import com.footballiq.kids.domain.model.Exercise
import com.footballiq.kids.domain.model.GameScenario
import com.footballiq.kids.domain.model.Lesson
import com.footballiq.kids.domain.model.MotionAnimation
import com.footballiq.kids.domain.model.Skill
import com.footballiq.kids.domain.model.WeekPlan
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class SkillsFile(val skills: List<Skill>)
@Serializable
private data class LessonsFile(val lessons: List<Lesson>)
@Serializable
private data class ExercisesFile(val exercises: List<Exercise>)
@Serializable
private data class AssessmentsFile(val assessments: List<Assessment>)
@Serializable
private data class GamesFile(val games: List<GameScenario>)
@Serializable
private data class AnimationsFile(val animations: List<MotionAnimation>)
@Serializable
private data class PlanFile(val plan: List<WeekPlan>)

/**
 * Loads the versioned Persian content pack from assets/content (offline-first,
 * PRD 10). The pack is immutable in memory after load.
 */
class ContentRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Volatile
    private var cached: ContentPack? = null

    suspend fun load(): ContentPack {
        cached?.let { return it }
        val pack = doLoad()
        cached = pack
        return pack
    }

    fun peek(): ContentPack? = cached

    private fun doLoad(): ContentPack {
        val skills = parse<SkillsFile>("skills.json").skills
        val lessons = parse<LessonsFile>("lessons.json").lessons
        val exercises = parse<ExercisesFile>("exercises_a.json").exercises +
            parse<ExercisesFile>("exercises_b.json").exercises
        val assessments = parse<AssessmentsFile>("assessments.json").assessments
        val games = parse<GamesFile>("games.json").games
        val animations = parse<AnimationsFile>("animations.json").animations
        val plan = parse<PlanFile>("plan.json").plan

        val version = exercises.firstOrNull()?.contentVersion ?: "1.0.0"
        val pack = ContentPack(
            contentVersion = version,
            skills = skills.sortedBy { it.level },
            lessons = lessons,
            exercises = exercises,
            assessments = assessments,
            games = games.sortedBy { it.week },
            animations = animations,
            plan = plan.sortedBy { it.week },
        )
        validate(pack)
        return pack
    }

    private inline fun <reified T> parse(asset: String): T =
        context.assets.open("content/$asset").bufferedReader().use { reader ->
            json.decodeFromString(reader.readText())
        }

    /** Fail fast at startup if the content pack is inconsistent. */
    private fun validate(pack: ContentPack) {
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
            throw IllegalStateException("Content pack invalid (${errors.size} issues): ${errors.take(10).joinToString("; ")}")
        }
    }
}
