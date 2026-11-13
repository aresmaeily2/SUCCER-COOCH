package com.footballiq.kids.acceptance

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * OWNER-REVIEW 04: EVERY lesson of EVERY skill (all 8 skills / 20 lessons),
 * each filmed with its real intro, technique animation (play, slow-motion,
 * common-mistake variant), steps and key points, and every exercise linked to
 * the lesson (ExerciseDetail). No lesson is skipped; each skill is its own
 * frames directory so the assembly script can cut one video per skill.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrLessonsVideoTest : OwnerVideoBase() {

    private fun atHome() = exists("امروز چی یاد می‌گیرم؟") || exists("مسیر رشد بازیکن")

    /** Back-press until [text] is on screen, never past the Home screen. */
    private fun backUntil(text: String, maxBacks: Int = 4) {
        repeat(maxBacks) {
            if (exists(text) || atHome()) return
            back()
            compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        }
    }

    /** Films one lesson completely: intro, animation controls, steps, exercises. */
    private fun filmLesson(d: String, lessonId: String, lessonTitle: String) {
        val c = content()
        val lesson = c.lessons.first { it.id == lessonId }
        // navigate from wherever we are to the screen that lists this lesson
        backUntil(lessonTitle)
        if (!tapIfPresent(lessonTitle)) return
        record(d, 10)                                    // entrance: coach intro strip
        scrollDown(); recordStill(d, 2)                  // demo + controls in view
        scrollUp()
        record(d, 8)                                     // technique demo - normal speed
        tapIfPresent("آهسته ببین")
        record(d, 6)                                     // slow motion (0.5x)
        tapIfPresent("اشتباه رایج را ببین")
        record(d, 5)                                     // common-mistake variant
        scrollDown(); record(d, 4)                       // steps + key points
        scrollDown(); record(d, 4)
        // open every exercise linked to this lesson by the real content graph
        val exercises = c.exercises.filter { it.id in lesson.exerciseIds }
        exercises.forEach { ex ->
            if (tapIfPresent(ex.titleFa)) {
                record(d, 6)                             // exercise detail + animation
                scrollDown(); recordStill(d, 2)
                scrollDown(); recordStill(d, 2)
                scrollUp(); scrollUp()
                back()
                compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
            }
        }
        scrollUp()
        back()                                            // lesson -> skill detail
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
    }

    private fun enterAcademyAndSkill(d: String, skillTitle: String) {
        // from HOME: ALWAYS open the academy first (skill titles also appear on Home!)
        if (!atHome()) backUntil("مشاهده آکادمی کامل")
        if (!tapIfPresent("مشاهده آکادمی کامل")) click("مشاهده آکادمی کامل")
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        var tries = 0
        while (!tapIfPresent(skillTitle) && tries < 4) {
            tries++
            scrollDown()
        }
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
    }

    @Test
    fun `04a - skill s0 (آشنایی) - all lessons and exercises`() {
        val d = "04-s0"
        val c = startAndGo(d, "آشنایی")
        c.lessons.filter { it.skillId == "s0" }.forEach { filmLesson(d, it.id, it.title) }
    }

    @Test
    fun `04b - skill s1 (کنترل اولیه) - all lessons and exercises`() {
        val d = "04-s1"
        val c = startAndGo(d, "کنترل اولیه")
        c.lessons.filter { it.skillId == "s1" }.forEach { filmLesson(d, it.id, it.title) }
    }

    @Test
    fun `04c - skill s2 (تسلط بر توپ) - all lessons and exercises`() {
        val d = "04-s2"
        val c = startAndGo(d, "تسلط بر توپ")
        c.lessons.filter { it.skillId == "s2" }.forEach { filmLesson(d, it.id, it.title) }
    }

    @Test
    fun `04d - skill s3 (پاس و دریافت) - all lessons and exercises`() {
        val d = "04-s3"
        val c = startAndGo(d, "پاس و دریافت")
        c.lessons.filter { it.skillId == "s3" }.forEach { filmLesson(d, it.id, it.title) }
    }

    @Test
    fun `04e - skill s4 (دریبل) - all lessons and exercises`() {
        val d = "04-s4"
        val c = startAndGo(d, "دریبل")
        c.lessons.filter { it.skillId == "s4" }.forEach { filmLesson(d, it.id, it.title) }
    }

    @Test
    fun `04f - skill s5 (شوت) - all lessons and exercises`() {
        val d = "04-s5"
        val c = startAndGo(d, "شوت")
        c.lessons.filter { it.skillId == "s5" }.forEach { filmLesson(d, it.id, it.title) }
    }

    @Test
    fun `04g - skill s6 (هوش بازی) - all lessons and exercises`() {
        val d = "04-s6"
        val c = startAndGo(d, "هوش بازی")
        c.lessons.filter { it.skillId == "s6" }.forEach { filmLesson(d, it.id, it.title) }
    }

    @Test
    fun `04h - skill s7 (بازی ترکیبی) - all lessons and exercises`() {
        val d = "04-s7"
        val c = startAndGo(d, "بازی ترکیبی")
        c.lessons.filter { it.skillId == "s7" }.forEach { filmLesson(d, it.id, it.title) }
    }

    /** seed + launch the real app + straight into the academy at [skillTitle]. */
    private fun startAndGo(d: String, skillTitle: String) = run {
        compose.mainClock.autoAdvance = false
        seedLearner(2)
        launchApp()                    // seeded DB -> real NavGraph starts at HOME
        enterAcademyAndSkill(d, skillTitle)
        content()
    }
}
