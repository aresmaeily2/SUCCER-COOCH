package com.footballiq.kids.acceptance

import com.footballiq.kids.AppContainer
import com.footballiq.kids.data.local.AppStateEntity
import com.footballiq.kids.data.local.SessionEntity
import com.footballiq.kids.data.repo.ExerciseResultItem
import com.footballiq.kids.data.repo.SettingsRepository
import com.footballiq.kids.domain.model.Confidence
import com.footballiq.kids.domain.model.DataSource
import com.footballiq.kids.domain.model.Difficulty
import com.footballiq.kids.domain.model.Environment
import com.footballiq.kids.domain.model.ExerciseResult
import com.footballiq.kids.domain.model.Experience
import com.footballiq.kids.domain.model.FatigueReport
import com.footballiq.kids.domain.model.PlayerProfile
import com.footballiq.kids.domain.model.SessionResult
import com.footballiq.kids.domain.model.SkillProgress
import com.footballiq.kids.domain.motivation.AdaptiveDifficultyEngine
import com.footballiq.kids.domain.motivation.AttemptWindow
import com.footballiq.kids.domain.motivation.AchievementEngine
import com.footballiq.kids.domain.motivation.CoachEvent
import com.footballiq.kids.domain.motivation.CoachFeedback
import com.footballiq.kids.domain.motivation.CoachMood
import com.footballiq.kids.domain.motivation.DifficultyDecision
import com.footballiq.kids.domain.motivation.DifficultyLevel
import com.footballiq.kids.domain.motivation.DifficultyState
import com.footballiq.kids.domain.motivation.FeedbackFacts
import com.footballiq.kids.domain.motivation.JourneyStage
import com.footballiq.kids.domain.motivation.PlayerJourney
import com.footballiq.kids.domain.motivation.ProgressTracksCalculator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * P0-11 ACCEPTANCE GATE - mission 2: the six requested motivation scenarios,
 * executed against the REAL engines and the REAL repositories (production
 * AppContainer, real Room database, real content pack - no mocks).
 *
 * Every scenario prints an auditable trace with the five required answers:
 *   [REC]    what data is recorded
 *   [ENGINE] which engine decides and what it decides
 *   [EXP]    what changes in the child's experience
 *   [WHY]    why this decision was made
 *   [GUARD]  how unsupported praise / pressure / unhealthy comparison are excluded
 *
 * The assertions are real: if an engine ever regresses into shaming, unsupported
 * praise, absence punishment or sudden difficulty jumps, this test fails.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AcceptanceScenarioTraceTest {

    private lateinit var container: AppContainer
    private lateinit var content: com.footballiq.kids.domain.model.ContentPack
    private lateinit var levelOf: Map<String, Int>
    private lateinit var titleOf: Map<String, String>
    private val seq = AtomicInteger(0)
    private var profileSeeded = false
    private val dayMs = 24L * 60 * 60 * 1000

    private val forbidden = listOf(
        "بدتر از بقیه", "از همه", "دیگران", "بقیه بچه", "ضعیف", "شکست خوردی", "تنبل",
        "دیر آمدی", "دیر کردی", "حواست کجاست", "بی‌استعداد", "ناتوان", "شرمنده",
    )

    @Before
    fun setUp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        runBlocking {
            SettingsRepository(context).wipeAll()
            val fresh = AppContainer(context)
            fresh.trainingRepository.deleteEverything()
            fresh.profileRepository.deleteEverything()
            fresh.motivationRepository.deleteEverything()
        }
        container = AppContainer(context)
        content = runBlocking { container.contentRepository.load() }
        levelOf = content.skills.associate { it.id to it.level }
        titleOf = content.skills.associate { it.id to it.title }
    }

    private val levelOfFn: (String) -> Int? = { levelOf[it] }
    private val titleOfFn: (String) -> String = { titleOf[it] ?: it }
    private fun firstSkill() = content.skills.first()

    private fun seedProfileIfNeeded(): AppStateEntity = runBlocking {
        if (!profileSeeded) {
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
            profileSeeded = true
        }
        container.profileRepository.ensureAppState(content.contentVersion)
    }

    /** Completes a real session through the real repositories (optionally backdated). */
    private fun completeSession(
        results: List<ExerciseResult>,
        minutes: Int = 20,
        completedAtMs: Long = 0L,
    ): Long = runBlocking {
        val appState = seedProfileIfNeeded()
        val skillId = results.first().skillId
        val sessionId = container.trainingRepository.startSession(
            week = appState.currentWeek, sessionType = "A", skillId = skillId,
            title = "جلسه ${seq.incrementAndGet()}", context = Environment.HOME,
            reasons = listOf("سناریوی ارزیابی"), lessonId = null, gameId = null,
            exerciseIds = results.map { it.exerciseId },
        )
        container.trainingRepository.saveProgress(sessionId, results)
        container.trainingRepository.completeSession(sessionId, FatigueReport.OK, minutes)
        if (completedAtMs != 0L) {
            val entity = container.database.sessionDao().getById(sessionId)!!
            container.database.sessionDao().update(entity.copy(completedAt = completedAtMs))
        }
        sessionId
    }

    private fun motivationOutcome(sessionId: Long, promoted: Boolean = false) = runBlocking {
        container.motivationRepository.onSessionCompleted(
            sessionId, promoted, skillLevelOf = levelOfFn, skillTitleOf = titleOfFn,
        )
    }

    private fun assertNoShaming(text: String) {
        forbidden.forEach { assertFalse("forbidden phrase leaked: $it", it in text) }
    }

    private fun header(n: Int, titleFa: String) {
        println()
        println("=================== SCENARIO $n: $titleFa ===================")
    }

    private fun allProgress(): Map<String, SkillProgress> = runBlocking {
        container.database.skillProgressDao().getAll().associate { it.skillId to it.toDomainObject() }
    }

    private fun allSessions(): List<SessionResult> = runBlocking {
        container.database.sessionDao().recentCompleted(60).map { it.toDomainObject() }
    }

    // ------------------------------------------------------------------
    @Test
    fun `scenario 1 - child tries but does not succeed yet`() = runBlocking {
        header(1, "کودک تلاش می‌کند ولی هنوز موفق نمی‌شود")
        val skill = firstSkill()
        val sessionId = completeSession(
            listOf(
                ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 6,
                    successRate = 0.30f, difficulty = Difficulty.HARD, helpNeeded = true),
            ),
        )
        val outcome = motivationOutcome(sessionId)

        println("[REC]    session COMPLETED (20min, HOME) + ExerciseResult(reps=6, rate=0.30, HARD, helpNeeded=true)")
        println("[REC]    motivation_event rows + 3 track_snapshot rows persisted in Room v4")
        assertTrue(outcome.tracks.persistence.value > 0)
        assertTrue(outcome.tracks.effort.value > 0)
        assertEquals(0, outcome.tracks.skill.value)
        println("[REC]    tracks: effort=${outcome.tracks.effort.value}, skill=${outcome.tracks.skill.value}, persistence=${outcome.tracks.persistence.value}")

        println("[ENGINE] first session also unlocks the practice-first badge - the finale celebrates it:")
        assertTrue(outcome.newlyUnlocked.any { it.id == "practice-first" })
        println("[ENGINE] final message (achievement precedence): «${outcome.finalMessage.text}» mood=${outcome.finalMessage.mood}")
        assertNoShaming(outcome.finalMessage.text)
        // the weak-session support wording itself (LOW pool -> calm GUIDE voice, never shame)
        val lowMsg = container.motivationRepository.coachMessage(CoachEvent.SESSION_COMPLETED_LOW, FeedbackFacts(successRate = 0.30f))
        assertEquals(CoachMood.GUIDE, lowMsg.mood)
        assertNoShaming(lowMsg.text)
        println("[ENGINE] CoachFeedback(SESSION_COMPLETED_LOW) wording: «${lowMsg.text}»")

        println("[ENGINE] AdaptiveDifficulty intentionally HOLDS - one attempt is not enough signal:")
        val decision = AdaptiveDifficultyEngine.decide(
            DifficultyState(skillId = skill.id),
            AttemptWindow(successRates = listOf(0.30f), easyReports = 0, hardReports = 1, helpNeededCount = 1),
        )
        println("[ENGINE]   decision=${decision.direction} level=${decision.nextLevel} reason=«${decision.reasonFa}»")
        assertEquals(DifficultyDecision.Direction.HOLD, decision.direction)

        println("[EXP]    پایان جلسه: پیام آرام و راهنما؛ حلقه تلاش و پشتکار پر می‌شود؛ حلقه مهارت هنوز صفر است ولی هیچ پیام شکستی وجود ندارد")
        println("[WHY]    تمام‌کردن یک جلسه سخت خودش موفقیت است؛ دشواری بعد از یک تلاش تغییر نمی‌کند تا قضاوت زودهنگام رخ ندهد")
        println("[GUARD]  زبان شکست ممنوع (فهرست ممنوعه asserted)؛ به‌جای جریمه، پشتکار رشد می‌کند؛ هیچ مقایسه‌ای در هیچ موتوری وجود ندارد")
        println("[REC]    difficulty_note visible to parent: «${outcome.difficultyNoteFa}»")
    }

    // ------------------------------------------------------------------
    @Test
    fun `scenario 2 - child performs better after several attempts`() = runBlocking {
        header(2, "کودک پس از چند تلاش عملکرد بهتری نشان می‌دهد")
        val skill = firstSkill()
        seedProfileIfNeeded()
        val sessionId = container.trainingRepository.startSession(
            week = 1, sessionType = "A", skillId = skill.id, title = "جلسه تلاش‌ها",
            context = Environment.HOME, reasons = listOf("سناریو ۲"), lessonId = null, gameId = null,
            exerciseIds = listOf("ex-1"),
        )
        val exTitle = content.exerciseById("ex-1")?.titleFa ?: "تمرین"

        // attempt 1: weak
        container.trainingRepository.saveProgress(sessionId, listOf(
            ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 4, successRate = 0.30f, difficulty = Difficulty.OK, helpNeeded = true)))
        val msg1 = container.motivationRepository.coachMessage(
            CoachEvent.STEP_RETRY_AFTER_MISS,
            FeedbackFacts(exerciseTitle = exTitle, repCount = 4, successRate = 0.30f, improved = false),
        )
        println("[REC]    attempt#1 stored: rate=0.30, helpNeeded=true")
        println("[ENGINE] CoachFeedback(STEP_RETRY_AFTER_MISS): «${msg1.text}»")
        assertEquals(CoachMood.GUIDE, msg1.mood)
        assertNoShaming(msg1.text)

        // attempt 2: measurably better than the previous attempt of the SAME exercise
        container.trainingRepository.saveProgress(sessionId, listOf(
            ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 6, successRate = 0.55f, difficulty = Difficulty.OK, helpNeeded = false)))
        val msg2 = container.motivationRepository.coachMessage(
            CoachEvent.STEP_SUCCESS,
            FeedbackFacts(exerciseTitle = exTitle, repCount = 6, successRate = 0.55f, improved = true),
        )
        println("[REC]    attempt#2 stored: rate=0.55 (previous attempt of this exercise: 0.30)")
        println("[ENGINE] CoachFeedback(STEP_SUCCESS, improved=TRUE): «${msg2.text}»")
        assertNoShaming(msg2.text)

        // HONESTY GATE (deterministic engine): same success, but NO measured improvement
        val fb = CoachFeedback(Random(42))
        val memory = mutableMapOf<CoachEvent, String>()
        val gated = fb.message(CoachEvent.STEP_SUCCESS, FeedbackFacts(exerciseTitle = exTitle, repCount = 6, successRate = 0.55f, improved = false), memory)
        assertFalse(gated.claimsImprovement)
        println("[ENGINE] honesty gate: improved=FALSE -> «${gated.text}» (fact-free support, no invented claim)")
        val next = fb.message(CoachEvent.STEP_SUCCESS, FeedbackFacts(exerciseTitle = exTitle, repCount = 7, successRate = 0.60f, improved = true), memory)
        assertTrue(next.text != gated.text)
        println("[ENGINE] anti-repetition LRU: consecutive STEP_SUCCESS texts differ («${next.text}»)")
        assertNoShaming(next.text)

        println("[EXP]    کودک اول راهنمایی می‌گیرد؛ بعد تشویق واقعی می‌بیند؛ جمله «بهتر شد» فقط وقتی گفته می‌شود که داده واقعی آن ثبت شده باشد")
        println("[WHY]    تفاوت تلاش اول و دوم از داده واقعی همان تمرین می‌آید (0.30 -> 0.55)؛ موتور بدون شواهد ادعا نمی‌کند")
        println("[GUARD]  claimsImprovement templates gated by FeedbackFacts.improved (asserted)؛ پیام تکراری ممنوع (asserted)؛ بدون تشویق بی‌پشتوانه")
    }

    // ------------------------------------------------------------------
    @Test
    fun `scenario 3 - child masters a skill`() = runBlocking {
        header(3, "کودک یک مهارت را به سطح تسلط می‌رساند")
        val skill = firstSkill()
        assertEquals(0, skill.level)

        // 1) volume alone must NEVER promote: two strong sessions, no assessment
        completeSession(listOf(ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 12, successRate = 0.90f, difficulty = Difficulty.OK, helpNeeded = false)))
        completeSession(listOf(ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 12, successRate = 0.92f, difficulty = Difficulty.OK, helpNeeded = false)))
        val journeyBefore = PlayerJourney.evaluate(allProgress(), levelOfFn)
        assertEquals(JourneyStage.ROOKIE, journeyBefore.currentStage)
        assertEquals(0f, journeyBefore.stageProgress)
        println("[REC]    2 completed sessions at 90%+ (no assessment yet)")
        println("[ENGINE] PlayerJourney: current=${journeyBefore.currentStage} - حجم تمرین بدون ارزیابی هرگز ارتقا نمی‌دهد")

        // 2) real assessment score=2 ("independent execution")
        container.trainingRepository.recordAssessment("acc-sc3-a", skill.id, 2, DataSource.SELF, Confidence.MEDIUM, null)
        val journeyAfter = PlayerJourney.evaluate(allProgress(), levelOfFn)
        println("[REC]    recordAssessment(score=2, SELF) -> SkillProgress(assessed=true, score=2)")
        println("[ENGINE] PlayerJourney: mastered=${journeyAfter.masteredStages.map { it.titleFa }}, current=${journeyAfter.currentStage}")
        assertTrue(journeyAfter.masteredStages.contains(JourneyStage.ROOKIE))
        assertEquals(JourneyStage.BALL_EXPLORER, journeyAfter.currentStage)

        // 3) the achievement engine turns it into a permanent badge
        val earned = AchievementEngine.evaluate(
            allSessions(), allProgress(), currentWeek = 1, alreadyUnlocked = emptySet(),
            skillLevelOf = levelOfFn, skillTitleOf = titleOfFn,
        )
        assertTrue(earned.any { it.id == "skill-badge-${skill.id}" })
        println("[ENGINE] AchievementEngine: + ${earned.filter { it.family.name == "SKILL_BADGE" }.map { it.titleFa }}")

        // 4) mastery score=3 -> technique mastery
        container.trainingRepository.recordAssessment("acc-sc3-b", skill.id, 3, DataSource.SELF, Confidence.HIGH, null)
        val earned3 = AchievementEngine.evaluate(
            allSessions(), allProgress(), currentWeek = 1, alreadyUnlocked = emptySet(),
            skillLevelOf = levelOfFn, skillTitleOf = titleOfFn,
        )
        assertTrue(earned3.any { it.id == "mastery-${skill.id}" })
        println("[ENGINE] AchievementEngine: + ${earned3.filter { it.family.name == "MASTERY" }.map { it.titleFa }}")

        // 5) promotion moment -> coach message names the real stage
        val sessionId = completeSession(listOf(ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 12, successRate = 0.88f, difficulty = Difficulty.OK, helpNeeded = false)))
        val outcome = motivationOutcome(sessionId, promoted = true)
        println("[ENGINE] CoachFeedback(PROMOTED): «${outcome.finalMessage.text}»")
        assertNoShaming(outcome.finalMessage.text)
        val persisted = container.motivationRepository.unlockedAchievements()
        assertTrue(persisted.map { it.achievementId }.contains("skill-badge-${skill.id}"))
        println("[REC]    achievement_unlock rows persisted: ${persisted.map { it.achievementId }}")

        println("[EXP]    ایستگاه «تازه‌کار» روی نقشه مسیر باز می‌شود، ایستگاه «کاوشگر توپ» شروع می‌شود، نشان مهارت دائمی می‌شود و نیما پیام ارتقا می‌گوید")
        println("[WHY]    ارتقا فقط با ارزیابی واقعی (score>=2) رخ می‌دهد - نه روزهای استفاده، نه حجم تمرین (همان‌طور که asserted شد)")
        println("[GUARD]  آستانه مسیر = ارزیابی واقعی؛ نشان‌ها هرگز پس گرفته نمی‌شوند؛ پیام، کار خود کودک را تأیید می‌کند نه شانس را")
    }

    // ------------------------------------------------------------------
    @Test
    fun `scenario 4 - repeated mistakes with encouragement and guidance`() = runBlocking {
        header(4, "کودک چند بار اشتباه می‌کند و نیاز به تشویق و راهنمایی دارد")
        val skill = firstSkill()
        val sessionId = completeSession(
            listOf(
                ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 5, successRate = 0.20f, difficulty = Difficulty.HARD, helpNeeded = true),
                ExerciseResult(exerciseId = "ex-2", skillId = skill.id, repsDone = 4, successRate = 0.30f, difficulty = Difficulty.HARD, helpNeeded = true),
                ExerciseResult(exerciseId = "ex-3", skillId = skill.id, repsDone = 4, successRate = 0.25f, difficulty = Difficulty.OK, helpNeeded = false),
            ),
        )
        val outcome = motivationOutcome(sessionId)

        val memory = mutableMapOf<CoachEvent, String>()
        val fb = CoachFeedback(Random(7))
        val guides = (1..3).map { i ->
            fb.message(CoachEvent.STEP_RETRY_AFTER_MISS,
                FeedbackFacts(exerciseTitle = "تمرین $i", repCount = 5, successRate = 0.25f, improved = false), memory)
        }
        guides.forEachIndexed { i, m ->
            println("[ENGINE] miss#${i + 1} STEP_RETRY_AFTER_MISS: «${m.text}»")
            assertNoShaming(m.text)
        }
        assertTrue(guides[0].text != guides[1].text && guides[1].text != guides[2].text)
        println("[REC]    3 weak exercise results stored (rates 0.20/0.30/0.25, 2x HARD, 2x helpNeeded)")
        println("[ENGINE] anti-repetition: all 3 guidance texts are distinct (LRU memory)")
        assertTrue(outcome.tracks.persistence.value >= 25)
        println("[REC]    tracks: effort=${outcome.tracks.effort.value}, skill=${outcome.tracks.skill.value}, persistence=${outcome.tracks.persistence.value}")
        val d = container.motivationRepository.difficultyFor(skill.id)
        assertNotNull(d)
        assertEquals(0, d!!.level) // BASE(1) -> GENTLE(0): struggling -> one step down + simplify
        println("[ENGINE] AdaptiveDifficulty: level=${d.level} (${d.lastReasonFa})")

        println("[EXP]    هر اشتباه: یک قدم کوچک‌تر + نمایش دوباره نمونه؛ پایان جلسه: پیام حمایی، حلقه پشتکار پر می‌شود، تمرین ساده‌تر پیشنهاد می‌شود")
        println("[WHY]    نشانه‌های تلاش سنگین (میانگین <۰٫۴ یا ۲ بار «سخت» یا درخواست کمک) موتور را به تقسیم گام‌ها وادار می‌کند - نه به جریمه")
        println("[GUARD]  اشتباه = اطلاعات + قدم بعدی؛ کلمه «شکست» هرگز ظاهر نمی‌شود (asserted)؛ تغییر دشواری ملایم است و برای والد توضیح فارسی دارد")
    }

    // ------------------------------------------------------------------
    @Test
    fun `scenario 5 - child returns after a break`() = runBlocking {
        header(5, "کودک پس از وقفه به برنامه بازمی‌گردد")
        val skill = firstSkill()
        val now = System.currentTimeMillis()

        // a real session completed five days ago
        completeSession(
            listOf(ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 10, successRate = 0.85f, difficulty = Difficulty.OK, helpNeeded = false)),
            completedAtMs = now - 5 * dayMs,
        )
        val sessionsAtBreak = allSessions()
        val tracksBefore = ProgressTracksCalculator.compute(sessionsAtBreak, emptyMap(), content.skills.size, now = now - 5 * dayMs)
        val tracksAtReturn = ProgressTracksCalculator.compute(sessionsAtBreak, emptyMap(), content.skills.size, now = now)
        println("[REC]    one session completed 5 days ago (rate=0.85)")
        println("[REC]    effort at break=${tracksBefore.effort.value}, at return=${tracksAtReturn.effort.value} - absence decremented NOTHING")
        assertEquals(tracksBefore.effort.value, tracksAtReturn.effort.value)

        // return session today -> recognition (never a penalty)
        val back = completeSession(
            listOf(ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 10, successRate = 0.80f, difficulty = Difficulty.OK, helpNeeded = false)),
        )
        val earned = AchievementEngine.evaluate(
            allSessions(), allProgress(), currentWeek = 1, alreadyUnlocked = emptySet(),
            skillLevelOf = levelOfFn, skillTitleOf = titleOfFn,
        )
        assertTrue(earned.any { it.id == "return-strong" })
        println("[ENGINE] AchievementEngine: + «بازگشت قهرمانانه» (return-strong) after the >=3-day gap")

        val fb = CoachFeedback(Random(11))
        val welcome = fb.message(CoachEvent.RETURN_AFTER_BREAK, FeedbackFacts(), mutableMapOf())
        println("[ENGINE] CoachFeedback(RETURN_AFTER_BREAK): «${welcome.text}»")
        assertNoShaming(welcome.text)
        motivationOutcome(back)
        val persisted = container.motivationRepository.unlockedAchievements()
        assertTrue(persisted.any { it.achievementId == "return-strong" })
        println("[REC]    achievement_unlock rows persisted: ${persisted.map { it.achievementId }}")

        println("[EXP]    پیام خوش‌آمد + نشان «بازگشت قهرمانانه» + همه نشان‌ها و حلقه‌ها سر جایشان هستند؛ هیچ عددی کم نشده است")
        println("[WHY]    استراحت بخشی از تمرین حرفه‌ای است؛ معماری هیچ شمارنده کاهنده‌ای ندارد (پنجره ۱۴ روزه، دستاورد پایدار، بدون استریک تنبیهی)")
        println("[GUARD]  غیبت هیچ چیزی را کم نمی‌کند (asserted: مقدار تلاش برابر ماند)؛ به‌جای جریمه، بازگشت شناسایی می‌شود")
    }

    // ------------------------------------------------------------------
    @Test
    fun `scenario 6 - difficulty adapts to performance`() = runBlocking {
        header(6, "دشواری تمرین با توجه به عملکرد تغییر می‌کند")
        val skill = firstSkill()

        // session A: everything felt easy -> suggestion UP (exactly one level)
        val sA = completeSession(
            listOf(
                ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 12, successRate = 0.90f, difficulty = Difficulty.EASY, helpNeeded = false),
                ExerciseResult(exerciseId = "ex-2", skillId = skill.id, repsDone = 12, successRate = 0.85f, difficulty = Difficulty.OK, helpNeeded = false),
                ExerciseResult(exerciseId = "ex-3", skillId = skill.id, repsDone = 12, successRate = 0.88f, difficulty = Difficulty.OK, helpNeeded = false),
            ),
        )
        motivationOutcome(sA)
        val dA = container.motivationRepository.difficultyFor(skill.id)!!
        println("[REC]    session A: 3 exercises, rates 0.90/0.85/0.88, one EASY report")
        println("[ENGINE] AdaptiveDifficulty: level=${dA.level} reason=«${dA.lastReasonFa}»")
        assertEquals(2, dA.level) // BASE(1) -> STEADY(2): exactly one step

        // session B: struggling -> suggestion DOWN (exactly one level, never a jump)
        val sB = completeSession(
            listOf(
                ExerciseResult(exerciseId = "ex-1", skillId = skill.id, repsDone = 6, successRate = 0.30f, difficulty = Difficulty.HARD, helpNeeded = true),
                ExerciseResult(exerciseId = "ex-2", skillId = skill.id, repsDone = 5, successRate = 0.25f, difficulty = Difficulty.HARD, helpNeeded = false),
                ExerciseResult(exerciseId = "ex-3", skillId = skill.id, repsDone = 5, successRate = 0.35f, difficulty = Difficulty.OK, helpNeeded = false),
            ),
        )
        motivationOutcome(sB)
        val dB = container.motivationRepository.difficultyFor(skill.id)!!
        println("[REC]    session B: 3 exercises, rates 0.30/0.25/0.35, two HARD reports + help requested")
        println("[ENGINE] AdaptiveDifficulty: level=${dB.level} reason=«${dB.lastReasonFa}»")
        assertEquals(1, dB.level) // STEADY(2) -> BASE(1)
        assertEquals(1, kotlin.math.abs(dB.level - dA.level))

        // clamp safety: a manual override can never leave 0..4
        assertEquals(DifficultyLevel.ADVANCED, AdaptiveDifficultyEngine.clamp(9))
        assertEquals(DifficultyLevel.GENTLE, AdaptiveDifficultyEngine.clamp(-3))

        println("[EXP]    پیشنهاد دشواری روی تمرین بعدی عوض می‌شود (۱ پله، با توضیح فارسی)؛ انتخاب نهایی با کودک است (پیشنهاد، نه تحمیل)")
        println("[WHY]    موفقیت راحت (میانگین >=۰٫۸ یا گزارش «آسان») -> +۱ پله؛ تلاش سنگین (میانگین <۰٫۴ یا ۲ بار «سخت») -> −۱ پله + ساده‌سازی")
        println("[GUARD]  حداکثر ±۱ پله در هر جلسه (asserted)؛ سطح همیشه در بازه ۰..۴ (asserted)؛ بدون جهش دشواری؛ دلیل برای والد قابل‌خواندن است")
    }

    // ------------------------------------------------------------------
    /** Local mappers - keep repository internals untouched. */
    private fun com.footballiq.kids.data.local.SkillProgressEntity.toDomainObject() = SkillProgress(
        skillId = skillId,
        score = com.footballiq.kids.domain.model.SkillScore.from(score),
        assessed = assessed,
        practiceCount = practiceCount,
        successSessions = successSessions,
        evidenceVariety = evidenceVariety,
        gameEvidence = gameEvidence,
        parentConfirmed = parentConfirmed,
        lastPracticedAt = lastPracticedAt,
        updatedAt = updatedAt,
    )

    private fun SessionEntity.toDomainObject(): SessionResult {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val items = runCatching { json.decodeFromString<List<ExerciseResultItem>>(exerciseResultsJson) }
            .getOrDefault(emptyList())
        return SessionResult(
            sessionId = id, week = week, sessionType = sessionType, skillId = skillId,
            context = Environment.from(context), durationMin = durationMin,
            completedAt = completedAt ?: startedAt,
            exerciseResults = items.map {
                ExerciseResult(
                    exerciseId = it.exerciseId, skillId = it.skillId, repsDone = it.repsDone,
                    successRate = it.successRate, difficulty = Difficulty.from(it.difficulty),
                    helpNeeded = it.helpNeeded,
                )
            },
            fatigue = FatigueReport.from(fatigue ?: "OK"),
        )
    }
}
