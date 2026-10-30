package com.footballiq.kids.content

import com.footballiq.kids.domain.content.ContentValidator
import com.footballiq.kids.domain.model.AnimElement
import com.footballiq.kids.domain.model.Assessment
import com.footballiq.kids.domain.model.ContentPack
import com.footballiq.kids.domain.model.Exercise
import com.footballiq.kids.domain.model.GameScenario
import com.footballiq.kids.domain.model.Lesson
import com.footballiq.kids.domain.model.PlannedSession
import com.footballiq.kids.domain.model.Skill
import com.footballiq.kids.domain.model.WeekPlan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Audit scenario 14: error handling for inconsistent content data.
 * The loader must fail fast with actionable messages instead of rendering
 * broken exercises.
 */
class ContentValidatorTest {

    private fun validPack(): ContentPack {
        val exercise = Exercise(
            id = "ex-1", titleFa = "تپ", skillId = "s0", level = 0, ageRange = "10-12",
            objective = "هدف", durationMin = 5, reps = "۳ ست", steps = listOf("گام"),
            successCriteria = "معیار", evaluationMethod = "روش",
            environments = listOf("HOME", "FIELD"), safety = listOf("زمین صاف"),
        )
        val lesson = Lesson(
            "l-1", "s0", "درس", "خلاصه", "هدف", null, null,
            listOf("گام"), listOf("نکته"), emptyList(), listOf("ex-1"), listOf("ایمنی"), listOf(),
        )
        val game = GameScenario(
            "g-1", "بازی", 1, "s0", "۲ نفر", "زمین", listOf("قانون"), "معیار",
            listOf("ایمنی"), "جایگزین تک‌نفره: با دیوار تمرین کن.", null,
        )
        val assessment = Assessment(
            "as-1", "ارزیابی", "s0", "INITIAL", "ex-1", "راهنما",
            mapOf("0" to "a", "1" to "b", "2" to "c", "3" to "d"), listOf("بررسی"), listOf("ایمنی"),
        )
        return ContentPack(
            contentVersion = "test",
            skills = listOf(Skill("s0", 0, "آشنایی", "Intro", "هدف", listOf("l-1"))),
            lessons = listOf(lesson),
            exercises = listOf(exercise),
            assessments = listOf(assessment),
            games = listOf(game),
            animations = listOf(
                com.footballiq.kids.domain.model.MotionAnimation(
                    "an-1", "حرکت", "CORRECT", null, "TOP", 5,
                    listOf(AnimElement("BALL", 0.2f, 0.3f)),
                )
            ),
            plan = (1..12).map { w ->
                WeekPlan(
                    w, "هفته $w",
                    listOf(PlannedSession("A", "جلسه", "s0", null, listOf("ex-1"), if (w == 1) "g-1" else null)),
                )
            },
        )
    }

    @Test
    fun `a consistent pack passes`() {
        ContentValidator.validate(validPack())
    }

    @Test
    fun `unknown references fail with a clear message`() {
        val pack = validPack().copy(
            lessons = validPack().lessons.map { it.copy(exerciseIds = listOf("ex-unknown")) },
        )
        val error = runCatching { ContentValidator.validate(pack) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.contains("ex-unknown"))
    }

    @Test
    fun `content without safety warnings is rejected`() {
        val pack = validPack().copy(
            exercises = validPack().exercises.map { it.copy(safety = emptyList()) },
        )
        val error = runCatching { ContentValidator.validate(pack) }.exceptionOrNull()
        assertTrue(error!!.message!!.contains("missing safety"))
    }

    @Test
    fun `a multiplayer game without solo variant is rejected`() {
        val pack = validPack().copy(
            games = validPack().games.map { it.copy(soloVariant = null) },
        )
        val error = runCatching { ContentValidator.validate(pack) }.exceptionOrNull()
        assertTrue(error!!.message!!.contains("soloVariant"))
    }

    @Test
    fun `a lesson without safety is rejected`() {
        val pack = validPack().copy(
            lessons = validPack().lessons.map { it.copy(safety = emptyList()) },
        )
        val error = runCatching { ContentValidator.validate(pack) }.exceptionOrNull()
        assertTrue(error!!.message!!.contains("lesson l-1"))
    }

    @Test
    fun `a plan that is not 12 weeks is rejected`() {
        val pack = validPack().copy(plan = validPack().plan.take(11))
        val error = runCatching { ContentValidator.validate(pack) }.exceptionOrNull()
        assertTrue(error!!.message!!.contains("12 weeks"))
    }

    private inline fun <reified T> load(name: String): T =
        kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true }
            .decodeFromString(contentDir().resolve(name).readText())

    private fun contentDir(): java.io.File = listOf(
        java.io.File("src/main/assets/content"),
        java.io.File("app/src/main/assets/content"),
    ).first { it.exists() }

    @Test
    fun `the shipped content pack itself passes validation`() {
        // Loads the REAL shipped files through the same models the app uses.

        @kotlinx.serialization.Serializable
        data class ExercisesFile(val exercises: List<Exercise>)
        @kotlinx.serialization.Serializable
        data class LessonsFile(val lessons: List<Lesson>)
        @kotlinx.serialization.Serializable
        data class AssessmentsFile(val assessments: List<Assessment>)
        @kotlinx.serialization.Serializable
        data class GamesFile(val games: List<GameScenario>)
        @kotlinx.serialization.Serializable
        data class AnimationsFile(val animations: List<com.footballiq.kids.domain.model.MotionAnimation>)
        @kotlinx.serialization.Serializable
        data class SkillsFile(val skills: List<Skill>)
        @kotlinx.serialization.Serializable
        data class PlanFile(val plan: List<WeekPlan>)

        val skills = load<SkillsFile>("skills.json").skills
        val lessons = load<LessonsFile>("lessons.json").lessons
        val exercises = load<ExercisesFile>("exercises_a.json").exercises +
            load<ExercisesFile>("exercises_b.json").exercises
        val assessments = load<AssessmentsFile>("assessments.json").assessments
        val games = load<GamesFile>("games.json").games
        val animations = load<AnimationsFile>("animations.json").animations
        val plan = load<PlanFile>("plan.json").plan

        ContentValidator.validate(
            ContentPack(
                contentVersion = exercises.first().contentVersion,
                skills = skills, lessons = lessons, exercises = exercises,
                assessments = assessments, games = games, animations = animations, plan = plan,
            )
        )
    }
}
