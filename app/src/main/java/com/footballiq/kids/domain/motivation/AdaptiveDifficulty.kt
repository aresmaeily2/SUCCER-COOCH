package com.footballiq.kids.domain.motivation

/**
 * P0-11: in-session adaptive difficulty (mission section A2.5).
 *
 * Complements the existing skill-level AdaptiveEngine: this engine tunes the
 * difficulty INSIDE an exercise (one variable at a time: distance, speed,
 * accuracy or complexity) from the child's recent attempt window.
 *
 * Hard rules (tested):
 *  - Success felt easy (rate >= 0.8 or an explicit EASY report) -> +1 level.
 *  - Struggling (rate < 0.4 or >= 2 HARD reports) -> -1 level + simplify.
 *  - Anything else -> hold.
 *  - NEVER more than one step per session (no sudden jumps).
 *  - Level is always clamped to 0..4 and every decision carries a reason the
 *    parent can read. The child always keeps the final choice (SDT autonomy):
 *    the engine produces a SUGGESTION, never a forced change.
 */
enum class DifficultyLevel(val level: Int, val labelFa: String) {
    GENTLE(0, "همان شروع آرام"),
    BASE(1, "سطح عادی"),
    STEADY(2, "یک قدم جلوتر"),
    CHALLENGE(3, "چالش‌آمیز"),
    ADVANCED(4, "پیشرفته"),
}

data class AttemptWindow(
    val successRates: List<Float>,
    val easyReports: Int,
    val hardReports: Int,
    val helpNeededCount: Int,
)

data class DifficultyDecision(
    val nextLevel: DifficultyLevel,
    val direction: Direction,
    val reasonFa: String,
) {
    enum class Direction { UP, DOWN, HOLD }
}

data class DifficultyState(
    val skillId: String,
    val level: Int = DifficultyLevel.BASE.level,
    val lastReasonFa: String = "",
    val updatedAt: Long = 0L,
)

object AdaptiveDifficultyEngine {

    private const val EASE_THRESHOLD = 0.8f
    private const val STRUGGLE_THRESHOLD = 0.4f
    private const val MIN_WINDOW = 3

    fun decide(current: DifficultyState, window: AttemptWindow): DifficultyDecision {
        val currentLevel = DifficultyLevel.entries.firstOrNull { it.level == current.level } ?: DifficultyLevel.BASE
        val avg = if (window.successRates.isEmpty()) 0.5f
        else window.successRates.average().toFloat().coerceIn(0f, 1f)

        val feelsEasy = window.successRates.isNotEmpty() && window.successRates.size >= MIN_WINDOW &&
            (avg >= EASE_THRESHOLD || window.easyReports >= 1)
        val struggling = window.successRates.isNotEmpty() && (
            (window.successRates.size >= MIN_WINDOW && avg < STRUGGLE_THRESHOLD) ||
                window.hardReports >= 2 || window.helpNeededCount >= 3
            )

        return when {
            struggling && currentLevel.level > DifficultyLevel.GENTLE.level -> DifficultyDecision(
                nextLevel = DifficultyLevel.entries[currentLevel.level - 1],
                direction = DifficultyDecision.Direction.DOWN,
                reasonFa = "میانگین موفقیت اخیر ${"%.0f".format(avg * 100)}٪ بود؛ تمرین به مراحل کوچک‌تر تقسیم و نمونه نمایشی اضافه می‌شود.",
            )
            struggling -> DifficultyDecision(
                nextLevel = DifficultyLevel.GENTLE,
                direction = DifficultyDecision.Direction.HOLD,
                reasonFa = "روی ساده‌ترین نسخه می‌مانیم؛ معیار موفقیت موقتاً مهربان‌تر است.",
            )
            feelsEasy && currentLevel.level < DifficultyLevel.ADVANCED.level -> DifficultyDecision(
                nextLevel = DifficultyLevel.entries[currentLevel.level + 1],
                direction = DifficultyDecision.Direction.UP,
                reasonFa = "موفقیت راحت بود؛ یک متغیر دشواری (فاصله/سرعت/دقت) کمی بیشتر می‌شود.",
            )
            else -> DifficultyDecision(
                nextLevel = currentLevel,
                direction = DifficultyDecision.Direction.HOLD,
                reasonFa = "سطح فعلی در ناحیه چالشِ درست است؛ بدون تغییر ادامه می‌دهیم.",
            )
        }
    }

    /** Safe setter used when the child (or parent view) overrides manually. */
    fun clamp(level: Int): DifficultyLevel =
        DifficultyLevel.entries.firstOrNull { it.level == level.coerceIn(0, 4) } ?: DifficultyLevel.BASE
}
