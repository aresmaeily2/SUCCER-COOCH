package com.footballiq.kids.acceptance

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * OWNER-REVIEW 08: the settings screen - every real control (sound effects,
 * animations, coach voice, environment chips) including the honest
 * "reminder not implemented yet" section and the privacy/about facts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrSettingsVideoTest : OwnerVideoBase() {

    @Test
    fun `08 - settings walkthrough with every real toggle`() {
        compose.mainClock.autoAdvance = false
        val d = "08-settings"
        seedLearner(1)
        launchApp()                    // seeded DB -> real NavGraph starts at HOME
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()

        compose.onNodeWithContentDescription("تنظیمات").performClick()
        compose.waitForIdle()
        record(d, 12)
        scrollDown(); record(d, 6)

        // every real toggle, actually flipped and reverted (real state writes)
        tapIfPresent("افکت‌های صوتی"); recordStill(d, 3)
        tapIfPresent("افکت‌های صوتی"); recordStill(d, 2)
        tapIfPresent("انیمیشن‌های آموزشی")  // Reduce-Motion equivalent: animations OFF
        record(d, 6)                        // UI now runs without teaching animations
        tapIfPresent("انیمیشن‌های آموزشی")  // back ON
        recordStill(d, 2)
        tapIfPresent("صدای کوچ نیما (راهنمای گفتاری)"); recordStill(d, 3)
        tapIfPresent("صدای کوچ نیما (راهنمای گفتاری)")

        scrollDown(); record(d, 6)          // honest reminder section
        scrollDown(); record(d, 6)          // privacy facts
        scrollDown(); record(d, 6)          // about: version + permissions
        scrollUp(); scrollUp(); scrollUp()
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        back(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        record(d, 6)
    }
}
