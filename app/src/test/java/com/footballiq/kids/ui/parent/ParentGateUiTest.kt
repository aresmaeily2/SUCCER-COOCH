package com.footballiq.kids.ui.parent

import android.content.Context
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.footballiq.kids.AppContainer
import com.footballiq.kids.data.repo.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P0-8 security tests at the UI level: the real ParentScreen composable is
 * rendered and driven exactly like a user would. Proves that the dashboard
 * and its sensitive operations are never reachable without passing the math
 * child-lock AND the PIN credential layer, that the lockout is visible, and
 * that leaving the area re-locks it. Synthetic PINs only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParentGateUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var container: AppContainer

    /** Incrementing this disposes the current parent session and composes a fresh one (exit → re-entry). */
    private val session = mutableIntStateOf(0)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { SettingsRepository(context).wipeAll() }
        container = AppContainer(context)
    }

    // ---------- helpers ----------

    private fun setContent() {
        composeRule.setContent {
            key(session.intValue) { ParentScreen(container = container, onBack = {}) }
        }
        composeRule.waitForIdle()
    }

    private fun leaveAndReenter() {
        session.intValue++
        composeRule.waitForIdle()
    }

    private fun faToLatin(s: String) = buildString {
        for (c in s) append(
            when (c) {
                '۰' -> '0'; '۱' -> '1'; '۲' -> '2'; '۳' -> '3'; '۴' -> '4'
                '۵' -> '5'; '۶' -> '6'; '۷' -> '7'; '۸' -> '8'; '۹' -> '9'
                else -> c
            }
        )
    }

    /** Reads the multiplication question shown on the math gate and solves it. */
    private fun solveMathGate() {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("parent_math_answer").fetchSemanticsNodes().isNotEmpty()
        }
        val node = composeRule.onNodeWithText("؟", substring = true).fetchSemanticsNode()
        val text = node.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text ?: error("question text not found")
        val m = Regex("(\\d+)\\s*×\\s*(\\d+)").find(faToLatin(text)) ?: error("unparsable question: $text")
        val product = (m.groupValues[1].toInt() * m.groupValues[2].toInt()).toString()
        composeRule.onNodeWithTag("parent_math_answer").performTextInput(product)
        composeRule.onNodeWithText("ورود").performClick()
        composeRule.waitForIdle()
    }

    /** First visit: math gate → PIN setup → dashboard fully rendered. */
    private fun fullAuthFirstTime(pin: String = "1357") {
        solveMathGate()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("parent_pin_setup").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("parent_pin_setup").performTextInput(pin)
        composeRule.onNodeWithTag("parent_pin_confirm").performTextInput(pin)
        composeRule.onNodeWithText("ثبت PIN").performClick()
        composeRule.waitUntil(15_000) { dashboardVisible() }
    }

    private fun dashboardVisible() =
        composeRule.onAllNodesWithText("خلاصه گزارش").fetchSemanticsNodes().isNotEmpty()

    private fun pinEntryVisible() =
        composeRule.onAllNodesWithTag("parent_pin_entry").fetchSemanticsNodes().isNotEmpty()

    // ---------- tests ----------

    @Test
    fun `direct access to the parent route opens the math gate - dashboard and sensitive actions are not rendered`() {
        setContent()
        composeRule.onNodeWithText("برای اطمینان از اینکه بزرگسال هستید", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("parent_math_answer").assertIsDisplayed()
        assertFalse("the parent report must not render before authentication", dashboardVisible())
        assertTrue(
            "the deletion button must not exist before authentication",
            composeRule.onAllNodesWithText("حذف کامل پروفایل و داده‌ها").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun `first visit offers secure pin setup and reaches the dashboard`() {
        setContent()
        fullAuthFirstTime()
        assertTrue(
            "after authentication the dashboard must be reachable",
            composeRule.onAllNodesWithText("حذف کامل پروفایل و داده‌ها").fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun `pin setup rejects mismatched confirmation and never reaches the dashboard`() {
        setContent()
        solveMathGate()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("parent_pin_setup").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("parent_pin_setup").performTextInput("1357")
        composeRule.onNodeWithTag("parent_pin_confirm").performTextInput("2468")
        composeRule.onNodeWithText("ثبت PIN").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("تأیید PIN با PIN اصلی مطابقت ندارد", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("تأیید PIN با PIN اصلی مطابقت ندارد", substring = true).assertExists()
        assertFalse("a rejected setup must never unlock the dashboard", dashboardVisible())
    }

    @Test
    fun `wrong pin shows an error and only the correct pin unlocks`() {
        setContent()
        fullAuthFirstTime()
        // leave and come back: a fresh view model demands the PIN again
        leaveAndReenter()
        solveMathGate()
        composeRule.waitUntil(10_000) { pinEntryVisible() }
        composeRule.onNodeWithTag("parent_pin_entry").performTextInput("9999")
        composeRule.onNodeWithText("ورود").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("PIN اشتباه است", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("PIN اشتباه است", substring = true).assertExists()
        assertFalse("a wrong pin must never unlock the dashboard", dashboardVisible())

        composeRule.onNodeWithTag("parent_pin_entry").performTextInput("1357")
        composeRule.onNodeWithText("ورود").performClick()
        composeRule.waitUntil(15_000) { dashboardVisible() }
    }

    @Test
    fun `three wrong pins lock the entry with a visible countdown`() {
        setContent()
        fullAuthFirstTime()
        leaveAndReenter()
        solveMathGate()
        composeRule.waitUntil(10_000) { pinEntryVisible() }
        repeat(3) {
            composeRule.onNodeWithTag("parent_pin_entry").performTextInput("0000")
            composeRule.onNodeWithText("ورود").performClick()
            composeRule.waitForIdle()
        }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("ثانیه غیرفعال است", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("ثانیه غیرفعال است", substring = true).assertExists()
        composeRule.onNodeWithText("ورود").assertIsNotEnabled()
        composeRule.onNodeWithTag("parent_pin_entry").assertIsNotEnabled()
        assertFalse("locked entry must never show the dashboard", dashboardVisible())
    }

    @Test
    fun `leaving the parent area re-locks it and demands the pin again`() {
        setContent()
        fullAuthFirstTime()
        composeRule.onNodeWithContentDescription("بازگشت").performClick()
        composeRule.waitForIdle()

        // back into the parent area: everything is locked again
        leaveAndReenter()
        composeRule.onNodeWithText("برای اطمینان از اینکه بزرگسال هستید", substring = true).assertIsDisplayed()
        assertFalse("after leaving, the dashboard must be locked again", dashboardVisible())
        solveMathGate()
        composeRule.waitUntil(10_000) { pinEntryVisible() }
        composeRule.onNodeWithText("PIN خود را وارد کنید", substring = true).assertExists()
    }
}
