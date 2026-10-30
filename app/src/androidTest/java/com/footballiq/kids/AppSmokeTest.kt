package com.footballiq.kids

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Smoke test: app context and content pack presence (PRD 15-14: basic UI tests
 * for the main screens need a device/emulator and are listed as pending work).
 */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @Test
    fun packageName_isCorrect() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.footballiq.kids", context.packageName)
    }

    @Test
    fun contentPack_assetsExist() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = context.assets.list("content").orEmpty()
        assertEquals(
            true,
            files.containsAll(listOf("skills.json", "lessons.json", "exercises_a.json", "exercises_b.json", "assessments.json", "games.json", "animations.json", "plan.json")),
        )
    }
}
