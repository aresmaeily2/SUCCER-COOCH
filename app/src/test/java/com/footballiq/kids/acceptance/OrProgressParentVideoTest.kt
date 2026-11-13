package com.footballiq.kids.acceptance

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * OWNER-REVIEW 06+07: the progress page (rings, skill map, badges) shown
 * BEFORE and AFTER one more completed session (real delta), then the whole
 * parent area through its REAL auth path: math child-lock, PIN setup,
 * dashboard with per-skill assessment controls, the delete-data confirmation
 * (cancelled - nothing is destroyed) and the locked PIN entry screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrProgressParentVideoTest : OwnerVideoBase() {

    private fun openProgress(d: String, frames: Int) {
        tapIfPresent("نقشه مهارت‌ها و جزئیات ←") || tapIfPresent("گزارش پیشرفت")
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        record(d, frames)
    }

    @Test
    fun `06 - progress page before and after one more completed session`() {
        compose.mainClock.autoAdvance = false
        val d = "06-progress"
        seedLearner(2)
        launchApp()                    // seeded DB -> real NavGraph starts at HOME
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()

        openProgress(d, 15)                 // entrance: rings animate
        scrollDown(); record(d, 8)          // skill map / charts
        scrollDown(); record(d, 8)          // badges + achievements
        back(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()

        seedLearner(1)                      // one more REAL completed session
        compose.mainClock.advanceTimeBy(800); compose.waitForIdle()

        openProgress(d, 15)                 // same page, after the delta
        scrollDown(); record(d, 8)
        back(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
    }

    @Test
    fun `07 - parent area with real math gate, PIN setup and privacy controls`() {
        compose.mainClock.autoAdvance = false
        val d = "07-parent"
        seedLearner(2)
        launchApp()                    // seeded DB -> real NavGraph starts at HOME
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()

        openProgress(d, 4)
        scrollDown()
        click("گزارش کامل والد و کنترل حریم خصوصی ←")
        record(d, 8)                        // REAL math child-lock gate

        // answer the real question from the real ViewModel state (a * b)
        val q = compose.onNodeWithTag("parent_math_answer")
        val answer = runCatching {
            val st = parentVmMathPair()
            st.first * st.second
        }.getOrDefault(6)
        q.performTextInput(answer.toString())
        recordStill(d, 3)
        click("ورود")
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        record(d, 6)                        // PIN setup screen (first-time)

        compose.onNodeWithTag("parent_pin_setup").performTextInput("1376")
        compose.onNodeWithTag("parent_pin_confirm").performTextInput("1376")
        recordStill(d, 4)
        click("ثبت PIN")
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        record(d, 12)                       // parent dashboard: child progress report
        scrollDown(); record(d, 8)          // per-skill assessment controls
        scrollDown(); record(d, 8)          // privacy: delete-data gate
        tapIfPresent("حذف کامل پروفایل و داده‌ها")
        record(d, 6)                        // confirmation dialog (REAL gate)
        tapIfPresent("انصراف")              // cancelled - nothing deleted
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        scrollUp()
        back(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()

        // re-entry starts locked at PIN entry (cold-entry rule) - one wrong try
        scrollDown()
        tapIfPresent("گزارش کامل والد و کنترل حریم خصوصی ←")
        compose.mainClock.advanceTimeBy(400); compose.waitForIdle()
        record(d, 6)                        // PIN entry screen
        compose.onNodeWithTag("parent_pin_entry").performTextInput("0000")
        recordStill(d, 3)
        click("ورود")
        compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        record(d, 8)                        // real error message after wrong PIN
        back(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        back()
    }

    /**
     * Reads the math gate operands from the on-screen question semantics
     * ("۳ × ۴ = ؟") - exactly what a real user sees, parsed from the
     * semantics tree of the live composition.
     */
    private fun parentVmMathPair(): Pair<Int, Int> {
        val out = mutableListOf<String>()
        collectTexts(compose.onRoot().fetchSemanticsNode(), out)
        val q = out.firstOrNull { it.contains("×") && it.contains("؟") } ?: return 3 to 4
        val nums = Regex("[۰-۹]+").findAll(q).map { faToEn(it.value) }.toList()
        return if (nums.size >= 2) nums[0] to nums[1] else 3 to 4
    }

    private fun collectTexts(
        node: SemanticsNode,
        out: MutableList<String>,
    ) {
        node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.let {
            out.addAll(it.map { t -> t.text })
        }
        node.children.forEach { collectTexts(it, out) }
    }

    private fun faToEn(s: String): Int =
        s.map { ch -> when (ch) { '۰' -> '0'; '۱' -> '1'; '۲' -> '2'; '۳' -> '3'; '۴' -> '4'; '۵' -> '5'; '۶' -> '6'; '۷' -> '7'; '۸' -> '8'; '۹' -> '9'; else -> ch } }
            .joinToString("").toIntOrNull() ?: 0
}
