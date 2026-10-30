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

    /** Fail fast at startup if the content pack is inconsistent (domain rules in ContentValidator). */
    private fun validate(pack: ContentPack) = com.footballiq.kids.domain.content.ContentValidator.validate(pack)
}

