package com.footballiq.kids.engine

import com.footballiq.kids.domain.model.AnimElement
import com.footballiq.kids.domain.model.Assessment
import com.footballiq.kids.domain.model.ContentPack
import com.footballiq.kids.domain.model.Exercise
import com.footballiq.kids.domain.model.GameScenario
import com.footballiq.kids.domain.model.Lesson
import com.footballiq.kids.domain.model.Mistake
import com.footballiq.kids.domain.model.MotionAnimation
import com.footballiq.kids.domain.model.PlannedSession
import com.footballiq.kids.domain.model.Skill
import com.footballiq.kids.domain.model.WeekPlan

/** Shared minimal fake content for engine/plan tests. */
object FakeContentFactory {

    val week4AIds = listOf("ex-w4-a1")

    fun content() = ContentPack(
        contentVersion = "test",
        skills = listOf(
            Skill("s0", 0, "آشنایی", "Intro", "goal", listOf("l0-1")),
            Skill("s1", 1, "کنترل", "Control", "goal", listOf("l1-1")),
            Skill("s4", 4, "دریبل", "Dribble", "goal", listOf("l4-1")),
        ),
        lessons = listOf(
            Lesson(
                "l0-1", "s0", "درس صفر", "خلاصه", "هدف", "anim-a", "err-a",
                listOf("گام"), listOf("نکته"), listOf(Mistake("اشتباه", "اصلاح")), listOf("ex-w1-a1"),
                listOf("فضای امن را بررسی کن"), listOf(),
            ),
        ),
        exercises = listOf(
            Exercise(
                id = "ex-w1-a1", titleFa = "تپ‌ها", skillId = "s0", level = 0, ageRange = "10-12",
                objective = "هدف", durationMin = 8, reps = "۳ ست",
                steps = listOf("گام ۱"), successCriteria = "معیار", evaluationMethod = "روش",
                environments = listOf("HOME", "FIELD"),
            ),
            Exercise(
                id = "ex-w2-a1", titleFa = "توقف", skillId = "s1", level = 1, ageRange = "10-12",
                objective = "هدف", durationMin = 10, reps = "۲ ست",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
                equipment = listOf("WALL"), environments = listOf("HOME", "FIELD"),
            ),
            Exercise(
                id = "ex-w4-a1", titleFa = "دریبل پایه", skillId = "s4", level = 4, ageRange = "10-12",
                objective = "هدف", durationMin = 10, reps = "۵ دور",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
                environments = listOf("FIELD"),
            ),
            Exercise(
                id = "ex-w4-alt", titleFa = "دریبل راهرو", skillId = "s4", level = 4, ageRange = "10-12",
                objective = "هدف", durationMin = 8, reps = "۱۰ عبور",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
                environments = listOf("HOME"),
            ),
            Exercise(
                id = "ex-warmup-dynamic", titleFa = "گرم‌کردن", skillId = "s0", level = 0, ageRange = "10-12",
                objective = "هدف", durationMin = 5, reps = "۸ حرکت",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
            ),
            Exercise(
                id = "ex-cooldown", titleFa = "سردکردن", skillId = "s0", level = 0, ageRange = "10-12",
                objective = "هدف", durationMin = 4, reps = "۴ کشش",
                steps = listOf("گام"), successCriteria = "معیار", evaluationMethod = "روش",
            ),
        ),
        assessments = listOf(
            Assessment(
                "as-1", "ارزیابی", "s0", "INITIAL", "ex-w1-a1", "راهنما",
                mapOf("0" to "a", "1" to "b", "2" to "c", "3" to "d"), listOf("کیفیت"),
            ),
        ),
        games = listOf(
            GameScenario(
                "g-w1", "بازی هفته ۱", 1, "s0", "۲ نفر", "زمین",
                listOf("قانون"), "معیار", listOf("فضای امن"), "anim-a",
            ),
        ),
        animations = listOf(
            MotionAnimation(
                "anim-a", "انیمیشن", "CORRECT", null, "TOP", 5,
                listOf(AnimElement("BALL", 0.1f, 0.5f)),
            ),
        ),
        plan = listOf(
            WeekPlan(
                1, "هفته ۱", listOf(
                    PlannedSession("A", "جلسه آموزشی", "s0", "l0-1", listOf("ex-w1-a1"), null),
                    PlannedSession("B", "تثبیت", "s0", "l0-1", listOf("ex-w1-a1"), null),
                    PlannedSession("C", "بازی", "s0", null, listOf("ex-w1-a1"), "g-w1"),
                )
            ),
            WeekPlan(
                2, "هفته ۲", listOf(
                    PlannedSession("A", "توقف", "s1", null, listOf("ex-w2-a1"), null),
                    PlannedSession("B", "تثبیت", "s1", null, listOf("ex-w2-a1"), null),
                    PlannedSession("C", "چالش", "s1", null, listOf("ex-w2-a1"), null),
                )
            ),
            WeekPlan(
                3, "هفته ۳", listOf(
                    PlannedSession("A", "رانندگی", "s2", null, listOf("ex-w2-a1"), null),
                    PlannedSession("B", "تثبیت", "s2", null, listOf("ex-w2-a1"), null),
                    PlannedSession("C", "بازی", "s2", null, listOf("ex-w2-a1"), null),
                )
            ),
            WeekPlan(
                4, "هفته ۴", listOf(
                    PlannedSession("A", "دریبل پایه", "s4", null, listOf("ex-w4-a1"), null),
                    PlannedSession("B", "موانع", "s4", null, listOf("ex-w4-a1"), null),
                    PlannedSession("C", "بازی", "s4", null, listOf("ex-w4-a1"), null),
                )
            ),
        ).plus((5..12).map { w ->
            WeekPlan(
                w, "هفته $w", listOf(
                    PlannedSession("A", "a", "s0", null, listOf("ex-w1-a1"), null),
                    PlannedSession("B", "b", "s0", null, listOf("ex-w1-a1"), null),
                    PlannedSession("C", "c", "s0", null, listOf("ex-w1-a1"), null),
                )
            )
        }),
    )
}
