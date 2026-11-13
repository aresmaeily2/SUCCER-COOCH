package com.footballiq.kids.acceptance

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * OWNER-REVIEW 01+02: full first-run onboarding through the REAL NavGraph,
 * then the complete Home walkthrough (cards, coach, why-dialog, links to
 * lesson / academy / progress / settings, all via real taps).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrOnboardingHomeVideoTest : OwnerVideoBase() {

    @Test
    fun `01 - real onboarding, all four steps, then first home entrance`() {
        compose.mainClock.autoAdvance = false
        val d = "01-onboarding"
        launchApp()                    // fresh DB -> the real NavGraph starts at ONBOARDING
        record(d, 20)                  // welcome screen, entrance stagger
        click("شروع کنیم!")            // step 0 -> 1
        record(d, 8)
        click("۱۰")                    // age chip (real FilterChip)
        click("بدون تجربه (از صفر)")
        recordStill(d, 6)
        click("بعدی")                  // step 1 -> 2
        record(d, 6)
        click("خانه")
        click("فضای باز / زمین")
        recordStill(d, 6)
        click("بعدی")                  // step 2 -> 3
        record(d, 6)
        click("مخروط یا بطری", substring = true)   // BALL is pre-selected; do NOT deselect it
        recordStill(d, 8)
        click("ساخت پروفایل و شروع!")  // REAL profile save -> navigate(HOME)
        record(d, 55)                  // first home entrance: stagger + Nima idle bob/blink
    }

    @Test
    fun `02 - full home walkthrough with real navigation to every section`() {
        compose.mainClock.autoAdvance = false
        val d = "02-home"
        launchApp()                    // fresh DB -> onboarding first
        // quick walk to step 3, then seed two completed sessions BEFORE entering home
        click("شروع کنیم!")
        click("۱۰")
        click("بدون تجربه (از صفر)")
        click("بعدی")
        click("خانه")
        click("فضای باز / زمین")
        click("بعدی")
        click("مخروط یا بطری", substring = true)   // BALL is pre-selected; do NOT deselect it
        recordStill(d, 6)
        seedLearner(2)
        click("ساخت پروفایل و شروع!")  // REAL save -> navigate(HOME) -> Home loads seeded state
        record(d, 25)

        // why-this-practice dialog (real showReasons state)
        click("چرا این تمرین؟")
        record(d, 10)
        tapIfPresent("فهمیدم") || tapIfPresent("فهمیدم")
        compose.waitForIdle()
        check(!exists("فهمیدم")) { "reason dialog did not close" }

        // open the linked lesson from the plan card (only shown for lesson plans)
        if (tapIfPresent("آموزش این مهارت را ببین")) {
            record(d, 10)
            back(); compose.mainClock.advanceTimeBy(600); compose.waitForIdle()
        }

        // scroll through every home card
        scrollDown(); record(d, 8)
        scrollDown(); record(d, 8)
        scrollUp(); scrollUp()
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()

        // open the full academy
        click("مشاهده آکادمی کامل")
        record(d, 10)
        back(); compose.mainClock.advanceTimeBy(600); compose.waitForIdle()

        // open progress
        tapIfPresent("نقشه مهارت‌ها و جزئیات ←") || tapIfPresent("گزارش پیشرفت")
        record(d, 10)
        back(); compose.mainClock.advanceTimeBy(600); compose.waitForIdle()

        // open settings from the top bar (content-desc "تنظیمات")
        compose.onNodeWithContentDescription("تنظیمات").performClick()
        compose.waitForIdle()
        record(d, 10)
        back(); compose.mainClock.advanceTimeBy(600); compose.waitForIdle()
        record(d, 10)
    }
}
