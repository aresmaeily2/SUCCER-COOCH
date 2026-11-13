package com.footballiq.kids.acceptance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.footballiq.kids.core.theme.FootballIQTheme
import com.footballiq.kids.domain.motivation.CoachMessage
import com.footballiq.kids.domain.motivation.CoachMood
import com.footballiq.kids.domain.motivation.TrackKind
import com.footballiq.kids.domain.motivation.TrackValue
import com.footballiq.kids.ui.components.CoachCharacter
import com.footballiq.kids.ui.components.CoachStrip
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.SuccessBurst
import com.footballiq.kids.ui.components.TrackRing
import com.footballiq.kids.ui.lesson.LessonDetailScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * OWNER-REVIEW 09: the coach character and motion system at 20 fps - Nima's
 * idle bob & blink up close, his six documented moods (rendered by the real
 * CoachCharacter code), the celebration burst, the motivation rings, and the
 * lesson technique animation in normal vs slow motion.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OrCoachVideoTest : OwnerVideoBase() {

    private enum class Stage { HOME, MOODS, CELEBRATE, LESSON }

    private fun moodLabel(mood: CoachMood) = when (mood) {
        CoachMood.WELCOME -> "خوش‌آمدگویی"
        CoachMood.FOCUS -> "توضیح تمرین"
        CoachMood.CHEER -> "شادی برای موفقیت تو"
        CoachMood.GUIDE -> "راهنمایی بعد از اشتباه"
        CoachMood.REST -> "پیشنهاد استراحت"
        CoachMood.THINK -> "فکر به تمرین بعدی"
    }

    @Test
    fun `09 - coach character moods and the full motion system`() {
        compose.mainClock.autoAdvance = false
        val d = "09-coach"

        val stage = mutableStateOf(Stage.HOME)
        val mood = mutableStateOf(CoachMood.WELCOME)
        val lessonId = content().lessons.first { it.animationId != null }.id

        compose.setContent {
            FootballIQTheme {
                when (stage.value) {
                    Stage.HOME -> androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl,
                    ) {
                        com.footballiq.kids.ui.home.HomeScreen(
                            container = container,
                            onStartSession = {}, onOpenAcademy = {}, onOpenExercise = {},
                            onOpenLesson = {}, onOpenProgress = {}, onOpenSettings = {},
                        )
                    }
                    Stage.MOODS -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                    ) {
                        Text("کوچ نیما — حالت: ${moodLabel(mood.value)}", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(12.dp))
                        CoachCharacter(mood = mood.value, size = 220.dp, animate = true)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "این نمونه واقعی کد شخصیت است؛ با «انیمیشن‌های آموزشی» در تنظیمات همه حرکت‌ها ثابت می‌شوند (Reduce Motion).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Stage.CELEBRATE -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                    ) {
                        Spacer(Modifier.height(16.dp))
                        Text("جلسه ثبت شد!", style = MaterialTheme.typography.headlineMedium)
                        SuccessBurst(visible = true, animate = true)
                        CoachStrip(
                            message = CoachMessage(
                                "جلسه امروز قوی بود (۸۵٪ موفقیت). جلسه بعد یک چالش کمی سخت‌تر داریم!",
                                CoachMood.CHEER,
                            ),
                            characterSize = 72.dp, animate = true,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            TrackRing(TrackValue(TrackKind.EFFORT, 50, listOf("در ۱۴ روز گذشته ۲ جلسه تمرین را کامل کردی.")), animate = true)
                            TrackRing(TrackValue(TrackKind.SKILL, 0, listOf("با اولین ارزیابی، حلقه مهارت روشن می‌شود.")), animate = true)
                            TrackRing(TrackValue(TrackKind.PERSISTENCE, 25, listOf("۱ بار با تمرین دشوار روبه‌رو شدی و جلسه را تمام کردی.")), animate = true)
                        }
                        SectionCard(title = "نشان‌های جدید") {
                            Text("🏆 اولین قدم", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Stage.LESSON -> LessonDetailScreen(
                        container = container, lessonId = lessonId,
                        onBack = {}, onOpenExercise = {},
                    )
                }
            }
        }

        // A: home with idle Nima (20 fps)
        record(d, 50, ms = 50)

        // B: the six moods, 2.5 s each at 20 fps
        listOf(
            CoachMood.WELCOME, CoachMood.FOCUS, CoachMood.CHEER,
            CoachMood.GUIDE, CoachMood.REST, CoachMood.THINK,
        ).forEach { m ->
            compose.runOnIdle { stage.value = Stage.MOODS; mood.value = m }
            record(d, 50, ms = 50)
        }

        // C: celebration components (real FinishedStep pieces)
        compose.runOnIdle { stage.value = Stage.CELEBRATE }
        record(d, 40, ms = 50)

        // D: lesson technique animation - normal vs slow motion vs mistake
        compose.runOnIdle { stage.value = Stage.LESSON }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        record(d, 20, ms = 50)
        compose.onNodeWithText("آهسته ببین").performClick()
        record(d, 20, ms = 50)
        compose.onNodeWithText("اشتباه رایج را ببین").performClick()
        record(d, 15, ms = 50)
    }
}
