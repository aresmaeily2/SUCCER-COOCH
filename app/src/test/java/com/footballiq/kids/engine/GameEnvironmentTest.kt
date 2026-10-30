package com.footballiq.kids.engine

import com.footballiq.kids.domain.engine.PlanGenerator
import com.footballiq.kids.domain.model.ContentPack
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.GameScenario
import com.footballiq.kids.domain.model.LearningState
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.domain.model.PlannedSession
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.model.SkillScore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * P0-6 fix tests (finding F-1): games, like exercises, must respect the
 * session environment. A field-only game must never surface as a home game;
 * a same-skill playable game is the only acceptable replacement (a
 * different-skill game would corrupt the engine's game evidence); with no
 * same-skill alternative the game is dropped with an explicit warning while
 * the exercises keep carrying the skill. Older content packs without the
 * `environments` field keep working (default = both environments).
 */
class GameEnvironmentTest {

    private val content = FakeContentFactory.content()

    private fun profile(vararg envs: Environment) =
        PlayerProfile(
            environments = envs.toSet().ifEmpty { setOf(Environment.HOME) },
            experience = Experience.ZERO,
        )

    /** RELIABLE everywhere so the engine does not consolidate on C (game) days. */
    private fun state(week: Int, done: Int = 2) = LearningState(
        currentWeek = week, sessionsCompletedTotal = 0, sessionsCompletedInWeek = done,
        progressBySkill = content.skills.associate {
            it.id to SkillProgress(skillId = it.id, score = SkillScore.RELIABLE, assessed = true)
        },
        recentSessions = emptyList(),
    )

    // ---------- backward compatibility: old content without the field ----------

    @Test
    fun `old content without environments field defaults to both and is never dropped`() {
        val oldGame = GameScenario(
            id = "g-old", title = "بازی قدیمی", week = 1, skillId = "s0",
            players = "۲ نفر", setup = "زمین", rules = listOf("قانون"),
            successCriteria = "معیار", safety = listOf("ایمنی"),
            soloVariant = "تنهایی: تمرین انفرادی با توپ و دیوار.",
        )
        assertTrue("missing field must default to HOME", oldGame.playableIn(Environment.HOME.id))
        assertTrue("missing field must default to FIELD", oldGame.playableIn(Environment.FIELD.id))
        assertEquals(listOf("HOME", "FIELD"), oldGame.environments)
    }

    // ---------- the real shipped pack: every game declares valid environments ----------

    @Serializable
    private data class GamesFile(val games: List<GameScenario>)
    @Serializable
    private data class PlanFile(val plan: List<com.footballiq.kids.domain.model.WeekPlan>)

    private fun realJson(name: String): String {
        val candidates = listOf(
            File("src/main/assets/content/$name"),
            File("app/src/main/assets/content/$name"),
        )
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun `real content pack - every game has non-empty valid environments`() {
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val games = json.decodeFromString<GamesFile>(realJson("games.json")).games
        val valid = setOf("HOME", "FIELD")
        assertTrue("pack must contain games", games.isNotEmpty())
        games.forEach { g ->
            assertTrue("game ${g.id} has no environments", g.environments.isNotEmpty())
            g.environments.forEach { e ->
                assertTrue("game ${g.id} has unknown environment $e", e in valid)
            }
        }
    }

    @Test
    fun `real content pack - field-only planned games never reach a HOME plan`() {
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val games = json.decodeFromString<GamesFile>(realJson("games.json")).games
        val plan = json.decodeFromString<PlanFile>(realJson("plan.json")).plan
        val byId = games.associateBy { it.id }
        val fieldOnlyWeeks = plan
            .filter { w -> w.sessions.any { it.gameId != null && !byId[it.gameId]!!.playableIn("HOME") } }
            .map { it.week }
        assertTrue("test precondition: pack must contain field-only planned games", fieldOnlyWeeks.isNotEmpty())

        fieldOnlyWeeks.forEach { week ->
            (0..2).forEach { done ->
                val p = PlanGenerator().generate(profile(Environment.HOME), content, state(week, done))
                p.game?.let { g ->
                    assertTrue(
                        "week $week done $done: field-only game ${g.id} leaked into a HOME plan",
                        g.playableIn("HOME"),
                    )
                }
            }
        }
    }

    // ---------- replacement / removal behaviour in both contexts ----------

    @Test
    fun `home context - same-skill home game replaces the field-only game`() {
        val pack = packWithGames(
            fieldGame(skillId = "s0", week = 1, id = "g-field"),
            homeGame(skillId = "s0", week = 1, id = "g-home-alt"),
        )
        val plan = PlanGenerator().generate(profile(Environment.HOME), pack, state(week = 1))
        assertNotNull("same-skill home game should replace the field-only game", plan.game)
        assertEquals("g-home-alt", plan.game?.id)
        assertTrue(plan.reasons.any { it.contains("جایگزین") })
    }

    @Test
    fun `home context - without a same-skill alternative the game is dropped with a warning`() {
        val pack = packWithGames(fieldGame(skillId = "s0", week = 1, id = "g-field"))
        val plan = PlanGenerator().generate(profile(Environment.HOME), pack, state(week = 1))
        assertNull("a different-skill or missing alternative must NOT be used", plan.game)
        assertTrue(plan.warnings.any { it.contains("بازی") && it.contains("حذف") })
        // The skill must stay covered by the exercises of the same session.
        assertTrue("exercises keep carrying the skill", plan.exercises.isNotEmpty())
    }

    @Test
    fun `field context - a home-only game would be replaced or dropped the same way`() {
        val pack = packWithGames(homeGame(skillId = "s0", week = 1, id = "g-home-only"))
        val plan = PlanGenerator().generate(profile(Environment.FIELD), pack, state(week = 1))
        assertNull("home-only game must not surface in a FIELD plan", plan.game)
        assertTrue(plan.warnings.any { it.contains("حذف") })
    }

    @Test
    fun `both-context game is never touched by the environment filter`() {
        val both = homeGame(skillId = "s0", week = 1, id = "g-both")
            .copy(environments = listOf("HOME", "FIELD"))
        val pack = packWithGames(both)
        val planHome = PlanGenerator().generate(profile(Environment.HOME), pack, state(week = 1))
        val planField = PlanGenerator().generate(profile(Environment.FIELD), pack, state(week = 1))
        assertEquals("g-both", planHome.game?.id)
        assertEquals("g-both", planField.game?.id)
        assertTrue(planHome.warnings.isEmpty())
    }

    // ---------- helpers ----------

    private fun fieldGame(skillId: String, week: Int, id: String) = GameScenario(
        id = id, title = "بازی زمین", week = week, skillId = skillId,
        players = "۲ نفر", setup = "زمین باز", rules = listOf("قانون"),
        successCriteria = "معیار", safety = listOf("ایمنی"),
        soloVariant = "تنهایی: تمرین انفرادی مطابق همان بازی در زمین باز.",
        environments = listOf("FIELD"),
    )

    private fun homeGame(skillId: String, week: Int, id: String) = GameScenario(
        id = id, title = "بازی خانگی", week = week, skillId = skillId,
        players = "۲ نفر", setup = "فضای ۳ در ۳ متر", rules = listOf("قانون"),
        successCriteria = "معیار", safety = listOf("ایمنی"),
        soloVariant = "تنهایی: تمرین انفرادی مطابق همان بازی در خانه.",
        environments = listOf("HOME"),
    )

    /** A minimal 1-week pack whose C (game) session plays the first given game. */
    private fun packWithGames(vararg games: GameScenario): ContentPack {
        val base = FakeContentFactory.content()
        val game = games.first()
        return base.copy(
            games = games.toList(),
            plan = listOf(
                base.plan.first().copy(
                    sessions = listOf(
                        base.plan.first().sessions[0],
                        base.plan.first().sessions[1],
                        base.plan.first().sessions[2].let { s: PlannedSession -> s.copy(gameId = game.id) },
                    )
                )
            ),
        )
    }
}
