package com.footballiq.kids.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.footballiq.kids.ui.components.ScoreScaleRow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.ui.semantics.SemanticsActions

/**
 * Audit scenario 15: the Persian UI must render correctly and RTL.
 * Compose UI tests executed on the JVM through Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PersianRtlUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `score scale renders the four rubric levels with corrected persian labels`() {
        composeRule.setContent { ScoreScaleRow(selected = null, onSelect = {}) }
        // 0 must be the corrected 'cannot do it yet' label, never 'ارزیابی نشده'
        composeRule.onNodeWithText("۰\nهنوز نمی‌تواند", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("۱\nبا راهنمایی", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("۲\nمستقل/ناپایدار", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("۳\nقابل اتکا", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("ارزیابی نشده").fetchSemanticsNodes().let {
            assertTrue("the old ambiguous 'ارزیابی نشده' label must be gone from the scale", it.isEmpty())
        }
    }

    @Test
    fun `rtl layout orders the scale right to left`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ScoreScaleRow(selected = null, onSelect = {})
            }
        }
        composeRule.waitForIdle()
        val first = composeRule.onNodeWithText("۰\nهنوز نمی‌تواند", substring = true).fetchSemanticsNode()
        val last = composeRule.onNodeWithText("۳\nقابل اتکا", substring = true).fetchSemanticsNode()
        // In RTL the FIRST rubric level (score 0) sits to the RIGHT of the last one.
        assertTrue(
            "score 0 (x=${first.positionInRoot.x}) must be right of score 3 (x=${last.positionInRoot.x})",
            first.positionInRoot.x > last.positionInRoot.x,
        )
    }
}
