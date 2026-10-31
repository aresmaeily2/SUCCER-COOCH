package com.footballiq.kids.ui.prototype

import android.graphics.Bitmap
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.FootballIQTheme
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.data.repo.SettingsRepository
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.domain.motivation.CoachMessage
import com.footballiq.kids.domain.motivation.CoachMood
import com.footballiq.kids.domain.motivation.TrackKind
import com.footballiq.kids.domain.motivation.TrackValue
import com.footballiq.kids.ui.components.CoachCharacter
import com.footballiq.kids.ui.components.CoachStrip
import com.footballiq.kids.ui.components.SectionCard
import com.footballiq.kids.ui.components.SuccessBurst
import com.footballiq.kids.ui.components.TrackRing
import com.footballiq.kids.ui.home.HomeScreen
import com.footballiq.kids.ui.lesson.LessonDetailScreen
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * P0-11 ACCEPTANCE GATE - mission 1: frame-accurate animation record.
 *
 * Every frame is rendered by the PRODUCTION UI code (real screens and real
 * components, Robolectric NATIVE graphics) while the Compose animation clock
 * is stepped 100 ms at a time (10 fps). scripts/p0_11_make_video.sh assembles
 * the frames into a video showing the app's actual animations: Nima's idle
 * bob & blink, his six documented moods, the lesson technique demo (play /
 * slow-motion / common-mistake variant) and the end-of-session celebration.
 *
 * This is NOT a hardware-device recording (this environment has no emulator);
 * it is the closest reproducible frame-level evidence, regenerable with:
 * `gradle testDebugUnitTest --tests "*.PrototypeAnimationVideoTest"`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrototypeAnimationVideoTest {

    @get:Rule
    val compose: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> =
        createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: AppContainer
    private var frame = 0
    private lateinit var framesDir: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        runBlocking {
            SettingsRepository(context).wipeAll()
            val fresh = AppContainer(context)
            fresh.trainingRepository.deleteEverything()
            fresh.profileRepository.deleteEverything()
            fresh.motivationRepository.deleteEverything()
        }
        container = AppContainer(context)
        framesDir = File(System.getProperty("user.dir"), "build/video-frames").canonicalFile
        framesDir.mkdirs()

        // seed the same realistic learner as PrototypeRenderTest (two completed sessions)
        runBlocking {
            val content = container.contentRepository.load()
            container.profileRepository.save(
                PlayerProfile(
                    ageGroup = "10-12",
                    experience = Experience.ZERO,
                    environments = setOf(Environment.HOME, Environment.FIELD),
                    equipment = setOf(com.footballiq.kids.domain.model.Equipment.BALL),
                ),
                content.contentVersion,
                content.skills.map { it.id },
            )
            val appState = container.profileRepository.ensureAppState(content.contentVersion)
            val skill = content.skills.first()
            listOf(0.85f, 0.45f).forEachIndexed { i, rate ->
                val id = container.trainingRepository.startSession(
                    week = appState.currentWeek, sessionType = "A", skillId = skill.id,
                    title = "جلسه ${faDigits(i + 1)}", context = Environment.HOME,
                    reasons = listOf("تکمیل مسیر"), lessonId = null, gameId = null,
                    exerciseIds = listOf("ex-1"),
                )
                container.trainingRepository.saveProgress(
                    id,
                    listOf(
                        com.footballiq.kids.domain.model.ExerciseResult(
                            exerciseId = "ex-1", skillId = skill.id, repsDone = 12,
                            successRate = rate,
                            difficulty = if (i == 1) com.footballiq.kids.domain.model.Difficulty.HARD
                            else com.footballiq.kids.domain.model.Difficulty.OK,
                        )
                    ),
                )
                container.trainingRepository.completeSession(id, FatigueReport.OK, 22)
                container.motivationRepository.onSessionCompleted(
                    id, promoted = false,
                    skillLevelOf = { s -> content.skills.firstOrNull { it.id == s }?.level },
                    skillTitleOf = { s -> content.skills.firstOrNull { it.id == s }?.title ?: s },
                )
            }
        }
    }

    /** Renders the live window into a real PNG frame (production UI code). */
    private fun capture() {
        val view = compose.activity.window.decorView
        val w = 540
        val h = 1110
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        val out = File(framesDir, "frame_%04d.png".format(frame++))
        FileOutputStream(out).use { stream -> bmp.compress(Bitmap.CompressFormat.PNG, 90, stream) }
    }

    /** Steps the frozen animation clock [steps]×100 ms, capturing one frame per step. */
    private fun record(steps: Int) {
        repeat(steps) {
            compose.mainClock.advanceTimeBy(100)
            compose.waitForIdle()
            capture()
        }
    }

    @Test
    fun `render the animation timeline`() {
        compose.mainClock.autoAdvance = false

        // ONE composition, switched through a hoisted stage state (the compose
        // test rule allows setContent exactly once per test).
        val stage = androidx.compose.runtime.mutableStateOf(Stage.HOME)
        val mood = androidx.compose.runtime.mutableStateOf(CoachMood.WELCOME)
        val lessonId = runBlocking {
            container.contentRepository.load().lessons.first { it.animationId != null }.id
        }

        compose.setContent {
            FootballIQTheme {
                when (stage.value) {
                    Stage.HOME -> HomeScreen(
                        container = container,
                        onStartSession = {}, onOpenAcademy = {}, onOpenExercise = {},
                        onOpenLesson = {}, onOpenProgress = {}, onOpenSettings = {},
                    )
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
                            "حالت‌های شخصیت با همان کد تولیدی رسم می‌شوند؛ دکمه «انیمیشن‌ها» در تنظیمات، همه را ثابت می‌کند (Reduce Motion).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Stage.LESSON -> LessonDetailScreen(
                        container = container, lessonId = lessonId,
                        onBack = {}, onOpenExercise = {},
                    )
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
                }
            }
        }

        // ---- PART A (45f = 4.5s): Home entrance stagger + Nima idle bob & blink
        record(45)

        // ---- PART B (60f = 6s): the six documented moods of the coach character
        listOf(CoachMood.WELCOME, CoachMood.FOCUS, CoachMood.CHEER, CoachMood.GUIDE, CoachMood.REST, CoachMood.THINK)
            .forEach { m ->
                compose.runOnIdle { stage.value = Stage.MOODS; mood.value = m }
                record(10)
            }

        // ---- PART C (30f = 3s): lesson technique demo - play, slow-motion, common-mistake variant
        compose.runOnIdle { stage.value = Stage.LESSON }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        record(10) // normal speed playback
        compose.onNodeWithText("آهسته ببین").performClick()
        record(10) // slow motion (0.5x)
        compose.onNodeWithText("اشتباه رایج را ببین").performClick()
        record(10) // common-mistake variant (information, not shame)

        // ---- PART D (15f = 1.5s): end-of-session celebration (exact FinishedStep pieces)
        compose.runOnIdle { stage.value = Stage.CELEBRATE }
        record(15) // one-shot golden burst + static tick
    }

    private fun moodLabel(mood: CoachMood) = when (mood) {
        CoachMood.WELCOME -> "خوش‌آمدگویی"
        CoachMood.FOCUS -> "توضیح تمرین"
        CoachMood.CHEER -> "شادی برای موفقیت تو"
        CoachMood.GUIDE -> "راهنمایی بعد از اشتباه"
        CoachMood.REST -> "پیشنهاد استراحت"
        CoachMood.THINK -> "فکر به تمرین بعدی"
    }
}

private enum class Stage { HOME, MOODS, LESSON, CELEBRATE }

