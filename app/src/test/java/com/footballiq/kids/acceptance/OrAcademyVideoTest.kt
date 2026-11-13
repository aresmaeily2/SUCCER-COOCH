package com.footballiq.kids.acceptance

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * OWNER-REVIEW 03: the academy journey - every station of the learning path,
 * lock/unlock states, and a full skill detail (lessons + assessment entry).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrAcademyVideoTest : OwnerVideoBase() {

    @Test
    fun `03 - academy journey with all stations and skill details`() {
        compose.mainClock.autoAdvance = false
        val d = "03-academy"
        seedLearner(2)
        launchApp()                    // seeded DB -> real NavGraph starts at HOME
        record(d, 10)                  // home entrance
        click("مشاهده آکادمی کامل")
        record(d, 15)                       // academy entrance + first stations
        scrollDown(); record(d, 8)          // scroll through all 8 stations
        scrollDown(); record(d, 8)
        scrollDown(); record(d, 8)
        scrollUp(); scrollUp(); scrollUp()
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()

        // open every skill detail from its real card (real navigation)
        val skills = content().skills
        skills.forEachIndexed { i, skill ->
            if (tapIfPresent(skill.title)) {
                record(d, 12)               // skill detail: lessons, status, assessment
                scrollDown(); record(d, 6)
                scrollUp()
                back()
                compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
            }
            if (i == 0) { scrollDown() }    // bring lower stations into view for tapping
        }

        // open the first lesson of skill s0 from its detail (real lesson screen)
        tapIfPresent(skills.first().title)
        val firstLesson = content().lessons.first { it.skillId == skills.first().id }
        if (tapIfPresent(firstLesson.title)) {
            record(d, 12)
            back()
        }
        back() // academy -> home
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
    }
}
