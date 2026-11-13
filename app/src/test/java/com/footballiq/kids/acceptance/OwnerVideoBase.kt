package com.footballiq.kids.acceptance

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.footballiq.kids.AppContainer
import com.footballiq.kids.core.theme.FootballIQTheme
import com.footballiq.kids.core.theme.faDigits
import com.footballiq.kids.data.repo.SettingsRepository
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.Equipment
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.navigation.FootballIQNavGraph
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import java.io.File
import java.io.FileOutputStream

/**
 * OWNER-REVIEW DELIVERY - shared base for the video-recording suite.
 *
 * Every frame of every video is produced by the REAL production UI running
 * against the REAL engines: the real FootballIQNavGraph (the same composable
 * MainActivity renders), real screens, real ViewModels, real Room DB and the
 * real motivation engines. The Compose animation clock is stepped in fixed
 * slices so frame N is exactly t = N * slice ms of real app time - the
 * assembled videos play at true natural speed (no synthetic frames, no
 * speed-up). scripts/make_owner_videos.sh assembles the PNGs with ffmpeg.
 *
 * Render path: Robolectric native graphics (Skia) at the same proven viewport
 * as the P0-11 evidence renders (540x1110). This is NOT a device/emulator
 * recording (this sandbox has no emulator; the emulator binary hard-requires
 * ~7.2 GiB free disk which the sandbox cannot provide) - the honest
 * limitation is documented in evidence/owner-review/ and README-owner.md.
 */
abstract class OwnerVideoBase {

    lateinit var container: AppContainer

    /** Proven P0-11 pattern: empty activity host; the test installs the REAL app root. */
    @get:Rule
    val compose: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> =
        createAndroidComposeRule(ComponentActivity::class.java)

    @Before
    fun baseSetUp() {
        // Owner-review video suites render thousands of PNG frames through
        // Robolectric native graphics and take tens of minutes, so they are
        // OPT-IN and skipped by a JUnit assumption in every normal run (CI
        // included). Enable with: ./gradlew testDebugUnitTest -PownerVideos=true
        org.junit.Assume.assumeTrue(
            System.getProperty("owner.videos.enabled") == "true",
        )
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        runBlocking {
            SettingsRepository(context).wipeAll()
            val fresh = AppContainer(context)
            fresh.trainingRepository.deleteEverything()
            fresh.profileRepository.deleteEverything()
            fresh.motivationRepository.deleteEverything()
        }
        container = AppContainer(context)
    }

    /** Seeds a realistic learner: profile + [n] completed sessions on the first skill. */
    fun seedLearner(n: Int = 2) {
        runBlocking {
            val content = container.contentRepository.load()
            container.profileRepository.save(
                PlayerProfile(
                    ageGroup = "10-12",
                    ageYears = 10,
                    experience = Experience.ZERO,
                    environments = setOf(Environment.HOME, Environment.FIELD),
                    equipment = setOf(Equipment.BALL, Equipment.CONES),
                ),
                content.contentVersion,
                content.skills.map { it.id },
            )
            val appState = container.profileRepository.ensureAppState(content.contentVersion)
            val skill = content.skills.first()
            repeat(n) { i ->
                val rate = if (i == 0) 0.85f else 0.55f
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

    /**
     * Installs the REAL production app root (the same NavGraph MainActivity
     * renders, including the RTL wrapper) into the live window. The start
     * destination is chosen by the real navigation logic from the real DB:
     * seed sessions first to start at HOME, or none to start at ONBOARDING.
     */
    fun launchApp() {
        compose.setContent {
            FootballIQTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        FootballIQNavGraph()
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    private val counters = HashMap<String, Int>()

    /** Renders the live window into a real PNG frame (production UI code). */
    fun capture(dir: String) {
        val outDir = File(framesRoot, dir)
        if (!outDir.exists()) outDir.mkdirs()
        val view = compose.activity.window.decorView
        val w = 540    // same proven viewport as the P0-11 evidence renders
        val h = 1110   // (Persian text renders correctly at this size)
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        val n = counters.getOrPut(dir) { 0 }
        counters[dir] = n + 1
        val out = File(File(framesRoot, dir), "frame_%04d.png".format(n))
        FileOutputStream(out).use { stream -> bmp.compress(Bitmap.CompressFormat.PNG, 92, stream) }
    }

    /** Steps the frozen animation clock [steps] x [ms], capturing one frame per step. */
    fun record(dir: String, steps: Int, ms: Long = 100) {
        repeat(steps) {
            compose.mainClock.advanceTimeBy(ms)
            compose.waitForIdle()
            capture(dir)
        }
    }

    fun recordStill(dir: String, frames: Int = 1) {
        repeat(frames) { capture(dir) }
    }

    fun click(text: String, substring: Boolean = false) {
        try {
            compose.onNodeWithText(text, substring = substring).performClick()
        } catch (e: AssertionError) {
            throw AssertionError("click failed: '$text' — screen texts: " +
                dumpTexts().joinToString(" | "), e)
        }
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
    }

    /** The MAIN window root (dialogs open additional roots). */
    fun mainRoot() = compose.onAllNodes(androidx.compose.ui.test.isRoot())[0]

    /** All visible text nodes - used for honest failure diagnostics. */
    fun dumpTexts(): List<String> {
        val out = mutableListOf<String>()
        fun walk(n: androidx.compose.ui.semantics.SemanticsNode) {
            n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.let {
                out.addAll(it.map { t -> t.text })
            }
            n.children.forEach { walk(it) }
        }
        walk(mainRoot().fetchSemanticsNode())
        return out
    }

    fun tapIfPresent(text: String): Boolean {
        val nodes = compose.onAllNodesWithText(text)
        return try {
            if (nodes.fetchSemanticsNodes().isNotEmpty()) {
                nodes[0].performClick()
                compose.mainClock.advanceTimeBy(300)
                compose.waitForIdle()
                true
            } else false
        } catch (e: Throwable) {
            false
        }
    }

    fun exists(text: String): Boolean =
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    fun scrollDown() {
        mainRoot().performTouchInput { swipeUp() }
        compose.mainClock.advanceTimeBy(700)
        compose.waitForIdle()
    }

    fun scrollUp() {
        mainRoot().performTouchInput { swipeDown() }
        compose.mainClock.advanceTimeBy(700)
        compose.waitForIdle()
    }

    /** Sets the first M3 slider on screen to [value] via the real SetProgress action. */
    fun setFirstSlider(value: Float) {
        val matcher = SemanticsMatcher("hasSetProgressAction") { node ->
            node.config.getOrNull(SemanticsActions.SetProgress) != null
        }
        compose.onNode(matcher).performSemanticsAction(SemanticsActions.SetProgress) { action ->
            action(value)
        }
        compose.waitForIdle()
    }

    fun back(times: Int = 1) {
        repeat(times) {
            compose.activityRule.scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            compose.waitForIdle()
        }
    }

    fun content() = runBlocking { container.contentRepository.load() }

    companion object {
        val framesRoot: File =
            File(System.getProperty("user.dir"), "build/video-frames").canonicalFile
    }
}
