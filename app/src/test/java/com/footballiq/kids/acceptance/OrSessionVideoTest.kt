package com.footballiq.kids.acceptance

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * OWNER-REVIEW 05: a complete REAL practice session from the Home button
 * through warm-up (with the live timer and the technique-animation modal),
 * exercise recording (slider, difficulty, help), the coach's live feedback,
 * the game step, the cool-down, the fatigue check and the final celebration
 * with the three motivation tracks - all driven by real taps on the real UI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrSessionVideoTest : OwnerVideoBase() {

    @Test
    fun `05 - complete real practice session with feedback and celebration`() {
        compose.mainClock.autoAdvance = false
        val d = "05-session"
        seedLearner(2)
        launchApp()                    // seeded DB -> real NavGraph starts at HOME
        record(d, 10)
        click("شروع جلسه")
        record(d, 10)

        // Some profiles can train in more than one environment -> context chooser.
        tapIfPresent("خانه") || tapIfPresent("فضای باز / زمین") || tapIfPresent("شروع جلسه")
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()

        // The real plan: warm-up -> exercise(s) -> game -> cooldown -> fatigue.
        var guard = 0
        while (exists("ثبت و مرحله بعد") && guard < 10) {
            guard++
            record(d, 6)                                  // step entrance
            if (tapIfPresent("شروع زمان‌سنج")) {
                record(d, 6)                              // live timer ticks
                tapIfPresent("توقف زمان‌سنج")
            }
            if (tapIfPresent("جزئیات و انیمیشن")) {
                record(d, 8)                              // exercise detail + animation
                scrollDown(); recordStill(d, 2)
                scrollUp()
                back()
                compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
            }
            if (exists("چند درصد تکرارها خوب اجرا شد؟")) {
                setFirstSlider(0.85f)                     // real SetProgress action
                recordStill(d, 3)
                tapIfPresent("مناسب بود")
            }
            if (exists("معیار موفقیت")) {                  // game step
                setFirstSlider(0.8f)
                recordStill(d, 3)
            }
            recordStill(d, 2)
            click("ثبت و مرحله بعد")
            compose.mainClock.advanceTimeBy(600); compose.waitForIdle()
            record(d, 4)                                  // coach feedback after each step
        }

        // fatigue check (real child-safety gate)
        if (tapIfPresent("حالم خوب است")) {
            record(d, 4)
        }

        // finished: celebration burst + coach + tracks
        record(d, 40)

        // back to home - progress reflects the completed session
        tapIfPresent("پایان") || tapIfPresent("بازگشت به خانه") || tapIfPresent("بازگشت")
        compose.mainClock.advanceTimeBy(800); compose.waitForIdle()
        record(d, 10)
    }
}
