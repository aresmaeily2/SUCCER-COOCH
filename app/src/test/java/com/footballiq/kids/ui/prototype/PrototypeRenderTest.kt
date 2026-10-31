package com.footballiq.kids.ui.prototype

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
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
import com.footballiq.kids.ui.home.HomeScreen
import com.footballiq.kids.ui.lesson.LessonDetailScreen
import com.footballiq.kids.ui.progress.ProgressScreen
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
 * P0-11 Phase-2 evidence: REAL renders of the three prototype screens
 * (home, a full lesson, the skill map). The composables under test are the
 * production screens; the PNGs written to evidence/p0-11/screens/ are actual
 * bitmaps captured from the running UI (Robolectric native graphics) - not
 * mockups. Mission rule: "the prototype must run inside the app".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrototypeRenderTest {

    @get:Rule
    val compose: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> =
        createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: AppContainer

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

        // seed a realistic learner: profile + two completed sessions (one strong, one hard)
        runBlocking {
            val content = container.contentRepository.load()
            container.profileRepository.save(
                PlayerProfile(
                    ageGroup = "10-12",
                    experience = Experience.ZERO,
                    environments = setOf(Environment.HOME, Environment.FIELD),
                    equipment = setOf(
                        com.footballiq.kids.domain.model.Equipment.BALL,
                        com.footballiq.kids.domain.model.Equipment.CONES,
                    ),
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

    private fun capture(name: String) {
        val dir = File(System.getProperty("user.dir"), "../evidence/p0-11/screens").canonicalFile
        dir.mkdirs()
        val out = File(dir, name)
        // Robolectric NATIVE graphics: draw the live window into a real bitmap
        val activity = compose.activity
        val view = activity.window.decorView
        val w = 1080
        val h = 2220
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        FileOutputStream(out).use { stream ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        println("P0-11 RENDER: " + out.absolutePath + " (" + out.length() + " bytes)")
    }

    @Test
    fun `home screen renders the premium experience`() {
        compose.setContent {
            FootballIQTheme {
                HomeScreen(
                    container = container,
                    onStartSession = {}, onOpenAcademy = {}, onOpenExercise = {},
                    onOpenLesson = {}, onOpenProgress = {}, onOpenSettings = {},
                )
            }
        }
        compose.waitForIdle()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("مناطق آکادمی").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        Thread.sleep(400) // let entrance animations settle
        capture("home.png")
    }

    @Test
    fun `lesson screen renders the full learning package`() {
        val lessonId = runBlocking { container.contentRepository.load().lessons.first().id }
        compose.setContent {
            FootballIQTheme {
                LessonDetailScreen(
                    container = container, lessonId = lessonId,
                    onBack = {}, onOpenExercise = {},
                )
            }
        }
        compose.waitForIdle()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("اشتباهات رایج و روش اصلاح").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        Thread.sleep(400)
        capture("lesson.png")
    }

    @Test
    fun `progress screen renders the skill map`() {
        compose.setContent {
            FootballIQTheme {
                ProgressScreen(container = container, onBack = {}, onOpenParent = {})
            }
        }
        compose.waitForIdle()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("مسیر رشد من", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        Thread.sleep(400)
        capture("progress.png")
    }
}
