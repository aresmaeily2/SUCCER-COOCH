package com.footballiq.kids.domain.motivation

import com.footballiq.kids.core.theme.faDigits
import kotlin.random.Random

/**
 * P0-11: the virtual coach's feedback brain (mission section A2.1 / A2.7).
 *
 * Coach persona: «نیما» — a calm young coach. Hard rules (all tested):
 *  1. HONESTY: templates that claim improvement (`claimsImprovement = true`)
 *     are only served when the caller supplies a REAL measured improvement
 *     fact (`FeedbackFacts.improved`). No empty praise, no invented claims.
 *  2. NO REPETITION: the same message never repeats back-to-back for the same
 *     event type (LRU memory held by the caller, persisted across runs).
 *  3. NO SHAME/COMPARISON: outputs never contain shaming or comparative
 *     phrases (test-enforced blacklist). A mistake is framed as information
 *     plus a next step, never as failure.
 *  4. ACTIONABLE: guidance messages always contain a concrete next step.
 *
 * Pure class; [Random] injectable for deterministic tests.
 */
enum class CoachEvent {
    SESSION_STARTED,
    STEP_SUCCESS,
    STEP_RETRY_AFTER_MISS,
    SESSION_COMPLETED_HIGH,
    SESSION_COMPLETED_MID,
    SESSION_COMPLETED_LOW,
    SKILL_IMPROVED,
    PROMOTED,
    CHALLENGE_READY,
    FATIGUE,
    ACHIEVEMENT_UNLOCKED,
    RETURN_AFTER_BREAK,
    REFLECTION_DONE,
    IDLE_HOME,
}

/** Emotional state of the coach character (drives CoachCharacter visuals). */
enum class CoachMood { WELCOME, FOCUS, CHEER, GUIDE, REST, THINK }

/** Real, observed facts a message may reference. Any field may be null. */
data class FeedbackFacts(
    val playerName: String? = null,
    val skillTitle: String? = null,
    val exerciseTitle: String? = null,
    /** true ONLY when a real measured improvement exists (e.g. rate > previous best). */
    val improved: Boolean = false,
    val successRate: Float? = null,
    val repCount: Int? = null,
    val stageTitleFa: String? = null,
    val achievementTitleFa: String? = null,
)

data class CoachMessage(
    val text: String,
    val mood: CoachMood,
    /** True when the text claims measured improvement - gated by FeedbackFacts.improved. */
    val claimsImprovement: Boolean = false,
)

class CoachFeedback(private val random: Random = Random.Default) {

    private fun name(f: FeedbackFacts) = f.playerName?.takeIf { it.isNotBlank() }?.let { "$it، " } ?: ""

    // ---- message pools ----

    private val idleHome = listOf(
        CoachMessage("سلام قهرمان! امروز یک قدم جلوتر از دیروز می‌ایم.", CoachMood.WELCOME),
        CoachMessage("توپ و پاهایت امروز منتظر تمرین‌اند. بیا شروع کنیم!", CoachMood.WELCOME),
        CoachMessage("هر تمرین کوچک، تو را یک قدم به بازیکن‌شدن نزدیک‌تر می‌کند.", CoachMood.WELCOME),
    )

    private val sessionStarted = listOf(
        CoachMessage("قرار امروز: {skill}. اول ببین، بعد تمرین کن!", CoachMood.FOCUS),
        CoachMessage("برای {skill} یک برنامه کوچک و روشن داریم. قدم‌به‌قدم جلو می‌رویم.", CoachMood.FOCUS),
    )

    private val stepSuccess = listOf(
        CoachMessage("این بار {exercise} دقیق‌تر اجرا شد؛ روی همین بمانیم.", CoachMood.CHEER, claimsImprovement = true),
        CoachMessage("{reps} تکرار خوب از {exercise} ثبت شد. همین کیفیت ادامه بده!", CoachMood.CHEER),
        CoachMessage("تماس پایت با توپ در {exercise} بهتر شد.", CoachMood.CHEER, claimsImprovement = true),
    )

    private val retryAfterMiss = listOf(
        CoachMessage("آفرین که بعد از اشتباه دوباره امتحان کردی؛ این دقیقاً کاری است که بازیکنان خوب می‌کنند.", CoachMood.GUIDE),
        CoachMessage("اشتباه یعنی داریم یاد می‌گیریم. حالا همان تمرین را آهسته‌تر امتحان کن.", CoachMood.GUIDE),
        CoachMessage("برویم سراغ همان حرکت با قدم‌های کوچک‌تر؛ با هم جلو می‌رویم.", CoachMood.GUIDE),
        CoachMessage("اشتباهت به من گفت روی کدام قسمت باید با هم کار کنیم. بیا یک روش دیگر را تمرین کنیم.", CoachMood.GUIDE),
    )

    private val completedHigh = listOf(
        CoachMessage("جلسه امروز قوی بود ({percent} موفقیت). جلسه بعد یک چالش کمی سخت‌تر داریم!", CoachMood.CHEER),
        CoachMessage("پایان جلسه: {percent} موفقیت. توپ امروز خوب فرمان برد!", CoachMood.CHEER),
    )

    private val completedMid = listOf(
        CoachMessage("جلسه تمام شد ({percent} موفقیت). تمرین بعدی روی استوار شدن همین حرکت است.", CoachMood.FOCUS),
        CoachMessage("خوب جلو رفتیم؛ {percent} اجرای درست. با تکرار، پایدار می‌شود.", CoachMood.FOCUS),
    )

    private val completedLow = listOf(
        CoachMessage("تمرین سخت بود و تو تمامش کردی؛ این خودش موفقیت است. جلسه بعد آهسته‌تر و ساده‌تر تمرین می‌کنیم.", CoachMood.GUIDE),
        CoachMessage("امروز روز ساده‌ای بود؛ هیچ عجله‌ای نیست. ما از همین‌جا ادامه می‌دهیم.", CoachMood.GUIDE),
    )

    private val skillImproved = listOf(
        CoachMessage("در {skill} دقیق‌تر از قبل شدی — این را با تمرین‌هایت دیدیم.", CoachMood.CHEER, claimsImprovement = true),
        CoachMessage("{skill} حالا استوارتر اجرا می‌شود. ادامه بده!", CoachMood.CHEER, claimsImprovement = true),
    )

    private val promoted = listOf(
        CoachMessage("ارتقا! حالا تو «{stage}» هستی. این را خودت ساختی.", CoachMood.CHEER),
        CoachMessage("ایستگاه جدید باز شد: {stage}. مسیر جلوی توست!", CoachMood.CHEER),
    )

    private val challengeReady = listOf(
        CoachMessage("حالا وقتشه یک مرحله سخت‌تر رو امتحان کنیم — آماده‌ای؟", CoachMood.FOCUS),
        CoachMessage("چون راحت موفق شدی، یک متغیر تمرین را سخت‌تر می‌کنیم: فاصله بیشتر!", CoachMood.FOCUS),
    )

    private val fatigue = listOf(
        CoachMessage("گفتی خسته‌ای؛ بدنت مهم‌تر از هر تمرینی است. امروز سبک تمرین می‌کنیم.", CoachMood.REST),
        CoachMessage("استراحت هم بخشی از تمرین حرفه‌ای است. قهرمان‌ها خوب استراحت می‌کنند.", CoachMood.REST),
        CoachMessage("درد یعنی فوراً توقف؛ به بزرگ‌ترها بگو. ما بعداً دوباره شروع می‌کنیم.", CoachMood.REST),
    )

    private val achievement = listOf(
        CoachMessage("نشان جدید باز شد: «{achievement}»!", CoachMood.CHEER),
        CoachMessage("«{achievement}» حالا مال توست. به مجموعه‌ات اضافه شد!", CoachMood.CHEER),
    )

    private val returnAfterBreak = listOf(
        CoachMessage("سلام برگشتی! استراحت کردی و حالا آماده‌ای؛ از همان‌جا که بودیم ادامه می‌دهیم.", CoachMood.WELCOME),
        CoachMessage("خوش برگشتی! هیچ چیزی از دست نرفته؛ تمرین‌هایت این‌جا منتظرت‌اند.", CoachMood.WELCOME),
    )

    private val reflection = listOf(
        CoachMessage("ممنون که فکر کردی و گفتی؛ جلسه بعد دقیقاً روی همان کار می‌کنیم.", CoachMood.THINK),
        CoachMessage("خودت بهترین داور تمرینت هستی. انتخابت را یادداشت کردم!", CoachMood.THINK),
    )

    /** Fallback lines used when an improvement-claiming template is gated out. */
    private val factFreeSupport = listOf(
        CoachMessage("اجرای امروز ثبت شد؛ هر تکرار تو را دقیق‌تر می‌کند.", CoachMood.CHEER),
        CoachMessage("همین‌طور ادامه بده؛ تمرین، تفاوت می‌سازد.", CoachMood.CHEER),
    )

    // ---- forbidden phrases (test-enforced) ----
    internal val forbiddenPhrases = listOf(
        "بدتر از بقیه", "از همه", "دیگران", "بقیه بچه", "ضعیف", "شکست خوردی", "تنبل",
        "دیر آمدی", "دیر کردی", "حواست کجاست", "بی‌استعداد", "ناتوان", "شرمنده",
    )

    private fun pick(pool: List<CoachMessage>, lastUsed: MutableMap<CoachEvent, String>, event: CoachEvent): CoachMessage {
        val candidates = pool.filter { it.text != lastUsed[event] }
        val chosen = if (candidates.isEmpty()) pool[0] else candidates[random.nextInt(candidates.size)]
        lastUsed[event] = chosen.text
        return chosen
    }

    private fun render(template: String, facts: FeedbackFacts): String =
        template
            .replace("{name}", name(facts))
            .replace("{skill}", facts.skillTitle ?: "این مهارت")
            .replace("{exercise}", facts.exerciseTitle ?: "تمرین")
            .replace("{reps}", facts.repCount?.let { faDigits(it) } ?: "چند")
            .replace("{percent}", facts.successRate?.let { faDigits((it * 100).toInt()) + "٪" } ?: "")
            .replace("{stage}", facts.stageTitleFa ?: "مرحله جدید")
            .replace("{achievement}", facts.achievementTitleFa ?: "نشان جدید")

    /**
     * Produces the coach message for [event]. [lastUsed] is the caller-held
     * anti-repetition memory (persisted by the repository across runs).
     */
    fun message(event: CoachEvent, facts: FeedbackFacts, lastUsed: MutableMap<CoachEvent, String>): CoachMessage {
        val pool: List<CoachMessage> = when (event) {
            CoachEvent.IDLE_HOME -> idleHome
            CoachEvent.SESSION_STARTED -> sessionStarted
            CoachEvent.STEP_SUCCESS -> stepSuccess
            CoachEvent.STEP_RETRY_AFTER_MISS -> retryAfterMiss
            CoachEvent.SESSION_COMPLETED_HIGH -> completedHigh
            CoachEvent.SESSION_COMPLETED_MID -> completedMid
            CoachEvent.SESSION_COMPLETED_LOW -> completedLow
            CoachEvent.SKILL_IMPROVED -> skillImproved
            CoachEvent.PROMOTED -> promoted
            CoachEvent.CHALLENGE_READY -> challengeReady
            CoachEvent.FATIGUE -> fatigue
            CoachEvent.ACHIEVEMENT_UNLOCKED -> achievement
            CoachEvent.RETURN_AFTER_BREAK -> returnAfterBreak
            CoachEvent.REFLECTION_DONE -> reflection
        }
        val chosen = pick(pool, lastUsed, event)

        // Honesty gate: improvement claims require the real fact.
        val gated = if (chosen.claimsImprovement && !facts.improved) {
            pick(factFreeSupport, lastUsed, event)
        } else chosen

        return CoachMessage(render(gated.text, facts), gated.mood)
    }
}
