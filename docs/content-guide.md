# راهنمای بسته محتوا

نسخه محتوای فعلی: **۱.۰.۰** (فیلد `contentVersion`)

## فایل‌ها (`app/src/main/assets/content/`)

| فایل | محتوا |
|---|---|
| `skills.json` | ۸ مهارت سطح ۰..۷ با هدف و درس‌ها |
| `lessons.json` | ۲۰ درس (خلاصه، هدف، انیمیشن، مراحل، نکات، اشتباهات+اصلاح، ایمنی) |
| `exercises_a.json` | ۲۰ تمرین: هفته ۱..۶ + گرم‌کردن + سردکردن |
| `exercises_b.json` | ۲۲ تمرین: هفته ۷..۱۲ + ۴ تمرین جایگزین خانگی |
| `assessments.json` | ۱۰ ارزیابی (آغازین، مهارت، دوره‌ای) با معیار ۰..۳ |
| `games.json` | ۱۰ سناریوی بازی کوچک |
| `animations.json` | ۳۰ انیمیشن: ۱۵ صحیح + ۱۵ خطا با اصلاح |
| `plan.json` | برنامه ۱۲ هفته × ۳ جلسه (A/B/C) |

## اسکیمای تمرین (بند ۶ PRD)

تمام فیلدهای الزامی در نوع `Exercise` (کاتلین) و JSON موجود است:

`id, titleFa, titleEn, lessonId, skillId, level, ageRange, objective, prerequisites[], equipment[], environments[HOME|FIELD], durationMin, reps, steps[], animationId, tips[], commonMistakes[{mistake,fix}], easier, harder, successCriteria, evaluationMethod, safety[], homeVariant, outdoorVariant, contentVersion`

## اسکیمای انیمیشن

```json
{
  "id": "anim-pass-inside", "title": "...", "type": "CORRECT|ERROR",
  "correctsErrorOf": "anim-pass-inside",   // فقط برای ERROR
  "durationSec": 6,
  "elements": [
    {"kind": "PLAYER|BALL|CONE|GOAL|ZONE|ARROW|LABEL",
     "x": 0.5, "y": 0.6,                    // نرمال 0..1
     "path": [[0.2,0.5],[0.8,0.5]],         // نقاط مسیر (اختیاری)
     "side": "RIGHT",                        // برای GOAL
     "label": "متن برچسب"}
  ]
}
```

مختصات: x از چپ، y از بالا، هر دو بین ۰ و ۱؛ در `MotionDiagram` روی زمین کوچک رسم می‌شود.

## قواعد نگارش

- زبان: فارسی ساده و کودک‌پسند؛ دستورها کوتاه مثبت.
- اعداد در متن فارسی؛ سرعت هرگز معیار موفقیت مبتدی نیست (بند ۸ PRD).
- هر تمرین: معیار موفقیت قابل مشاهده + روش ارزیابی + هشدار ایمنی.
- نسخه خانه/فضای باز فقط وقتی تفاوت اثر دارد.

## اعتبارسنجی

`ContentRepository` هنگام بارگذاری همه ارجاع‌ها را چک می‌کند (درس↔تمرین، هفته↔بازی/درس، انیمیشن‌ها، امتیازهای ارزیابی، ۱۲ هفته). خطا → استثنا با فهرست مشکل‌ها؛ محتوای خراب هرگز وارد اپ نمی‌شود.

برای افزودن محتوا: JSON جدید اضافه کنید و `contentVersion` را بالا ببرید؛ کد لازم نیست.
