package com.footballiq.kids.motivation

import com.footballiq.kids.domain.motivation.CoachEvent
import com.footballiq.kids.domain.motivation.CoachFeedback
import com.footballiq.kids.domain.motivation.CoachMood
import com.footballiq.kids.domain.motivation.FeedbackFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * P0-11: the coach's hard rules (mission section A2.1) — all tested:
 *  1. honesty: improvement claims require the real fact,
 *  2. no repetition back-to-back,
 *  3. no shaming/comparison phrases ever,
 *  4. mood mapping for the character states.
 */
class CoachFeedbackTest {

    private val coach = CoachFeedback(Random(42))
    private val memory = mutableMapOf<CoachEvent, String>()

    private fun msg(event: CoachEvent, facts: FeedbackFacts = FeedbackFacts()) =
        coach.message(event, facts, memory)

    @Test
    fun `improvement claims are gated behind the real fact`() {
        val gated = CoachFeedback(Random(7)).message(
            CoachEvent.STEP_SUCCESS,
            FeedbackFacts(exerciseTitle = "پاس کف پا", improved = false),
            mutableMapOf(),
        )
        assertFalse("no improvement claim without a real fact", gated.text.contains("بهتر شد"))
        assertFalse(gated.text.contains("دقیق‌تر اجرا شد"))

        val withFact = CoachFeedback(Random(7)).message(
            CoachEvent.STEP_SUCCESS,
            FeedbackFacts(exerciseTitle = "پاس کف پا", improved = true),
            mutableMapOf(),
        )
        // with the real fact, improvement templates MAY appear (not all templates claim it)
        assertTrue(withFact.text.isNotBlank())
    }

    @Test
    fun `the same message never repeats back-to-back for the same event`() {
        val m = mutableMapOf<CoachEvent, String>()
        val c = CoachFeedback(Random(3))
        var last: String? = null
        repeat(50) {
            val message = c.message(CoachEvent.IDLE_HOME, FeedbackFacts(), m)
            if (last != null) assertNotEquals("no immediate repetition", last, message.text)
            last = message.text
        }
    }

    @Test
    fun `no shaming or comparison phrase ever appears in any pool message`() {
        val forbidden = listOf(
            "بدتر از بقیه", "از همه", "دیگران", "بقیه بچه", "ضعیف", "شکست خوردی",
            "تنبل", "دیر آمدی", "دیر کردی", "حواست کجاست", "بی‌استعداد", "ناتوان", "شرمنده",
        )
        val c = CoachFeedback(Random(11))
        val m = mutableMapOf<CoachEvent, String>()
        CoachEvent.entries.forEach { event ->
            repeat(12) {
                val text = c.message(event, FeedbackFacts(), m).text
                forbidden.forEach { phrase ->
                    assertFalse("forbidden phrase '$phrase' in [$event]: $text", text.contains(phrase))
                }
            }
        }
    }

    @Test
    fun `every message carries a mood matched to the event family`() {
        assertEquals(CoachMood.GUIDE, msg(CoachEvent.STEP_RETRY_AFTER_MISS).mood)
        assertEquals(CoachMood.REST, msg(CoachEvent.FATIGUE).mood)
        assertEquals(CoachMood.CHEER, msg(CoachEvent.PROMOTED, FeedbackFacts(stageTitleFa = "گلزن")).mood)
        assertEquals(CoachMood.WELCOME, msg(CoachEvent.RETURN_AFTER_BREAK).mood)
    }

    @Test
    fun `rendered facts appear in the message`() {
        val m = CoachFeedback(Random(5)).message(
            CoachEvent.SESSION_COMPLETED_HIGH,
            FeedbackFacts(successRate = 0.85f),
            mutableMapOf(),
        )
        assertTrue("the real rate must be referenced: ${m.text}", m.text.contains("۸۵"))
    }

    @Test
    fun `mistake feedback always contains a concrete next step`() {
        val guidance = (1..12).map { msg(CoachEvent.STEP_RETRY_AFTER_MISS) }
        guidance.forEach { g ->
            assertTrue(
                "guidance must contain an actionable next step: ${g.text}",
                g.text.contains("کن") || g.text.contains("برویم") || g.text.contains("تمرین"),
            )
        }
    }

    @Test
    fun `return after break never mentions lateness`() {
        repeat(10) {
            val m = msg(CoachEvent.RETURN_AFTER_BREAK)
            assertFalse(m.text.contains("دیر"))
        }
    }
}
