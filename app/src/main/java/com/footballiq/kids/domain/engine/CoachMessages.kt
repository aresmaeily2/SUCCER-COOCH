package com.footballiq.kids.domain.engine

import com.footballiq.kids.domain.model.LearningState
import com.footballiq.kids.domain.model.SkillScore

/**
 * Deterministic Persian coach messages for the digital coach persona.
 * Positive, never humiliating, never comparing the child with others (PRD section 9).
 */
object CoachMessages {

    private val starts = listOf(
        "سلام قهرمان! آماده‌ای امروز با توپ بازی کنیم؟",
        "خوش آمدی! هر تمرین قدم کوچکی به سمت بازیکن‌شدن است.",
        "امروز هم یک قدم جلوتر از دیروز می‌ایم!",
    )

    private val progress = listOf(
        "پیشرفتت را دارم می‌بینم؛ همین‌طور ادامه بده!",
        "توپ امروز بیشتر از دیروز فرمان می‌برد. عالی بود!",
        "تمرین منظم، جادوی واقعی فوتبال است. تو در مسیر درستی هستی.",
    )

    private val struggle = listOf(
        "سخت بود؟ خیلی طبیعی است! بهترین بازیکنان هم اول ساده تمرین می‌کنند.",
        "اشتباه یعنی داری یاد می‌گیری. با نسخه آسان‌تر ادامه بده.",
        "آهسته و پیوسته، سریع‌تر از عجله است. ما با هم تمرین می‌کنیم.",
    )

    private val promotion = listOf(
        "تبریک! این مهارت حالا در سطح بالاتر است. تو این را ساختی!",
        "چه مسیر خوبی! مرحله بعد منتظر توست.",
    )

    private val fatigue = listOf(
        "گفتی خسته‌ای؛ بدن تو مهم‌تر از هر تمرینی است. امروز سبک تمرین می‌کنیم.",
        "استراحت هم بخشی از تمرین حرفه‌ای است. قهرمان‌ها خوب استراحت می‌کنند.",
    )

    fun homeMessage(state: LearningState): String {
        val anyPain = state.recentSessions.firstOrNull()?.let { it.fatigue.name == "PAIN" } == true
        val anyTired = state.recentSessions.firstOrNull()?.let { it.fatigue.name == "TIRED" } == true
        return when {
            anyPain -> fatigue[1]
            anyTired -> fatigue[0]
            state.sessionsCompletedTotal == 0 -> starts[0]
            state.progressBySkill.values.any { it.score.value >= SkillScore.RELIABLE.value } -> promotion[1]
            state.sessionsCompletedTotal % 3 == 0 -> progress[0]
            state.recentSessions.firstOrNull()?.successRate?.let { it < 0.4f } == true -> struggle[1]
            else -> starts[(state.sessionsCompletedTotal) % starts.size]
        }
    }

    fun afterSession(successRate: Float, promoted: Boolean): String = when {
        promoted -> promotion[0]
        successRate >= 0.7f -> progress[1]
        successRate < 0.4f -> struggle[0]
        else -> progress[2]
    }

    fun assessmentFeedback(score: Int): String = when (score) {
        3 -> "اجرای قابل اتکا! این مهارت حالا ابزار بازی توست."
        2 -> "خوب پیش رفته‌ای؛ با تثبیت، پایدارش می‌کنیم."
        1 -> "شروع خوبی است؛ با راهنمایی ادامه می‌دهیم تا مستقل شوی."
        // Audit fix: score 0 is a real result ("cannot perform yet"), never "not assessed".
        else -> "امتیاز صفر ثبت شد؛ یعنی هنوز نمی‌توانی حرکت را انجام دهی. اشکالی ندارد! با نسخه ساده‌تر و کمک بزرگ‌ترها شروع می‌کنیم."
    }
}
