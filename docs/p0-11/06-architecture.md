# P0-11 — سند ۶: معماری فنی (بخش E مأموریت)

## ۱. جای‌گذاری در معماری موجود (بدون ماژول Gradle جدید — مطابق توصیه مأموریت)

```
domain/motivation/          ← موتورهای خالص (فقط منطق، بدون Android)
  ProgressTracks.kt         سه شاخص مستقل (تلاش/مهارت/پشتکار) + explainFa
  PlayerJourney.kt          ۸ ایستگاه = ۸ مهارت واقعی؛ ارتقا فقط با تسلط
  AchievementEngine.kt      ۷ خانواده نشان؛ بدون جریمه؛ data-driven
  CoachFeedback.kt          بازخورد رویدادمحور با fact، LRU ضدتکرار، فیلتر ممنوعه، CoachMood
  AdaptiveDifficulty.kt     پنجره تلاش‌ها → ±۱ پله با دلیل (مکمل AdaptiveEngine موجود)
data/local/                 ← Room v4: difficulty_state, track_snapshot,
                              achievement_unlock, motivation_event (+MIGRATION_3_4 فقط CREATE)
data/repo/
  MotivationRepository.kt   راه اندازی رویدادها، ذخیره/بازیابی، به‌روزرسانی snapshot
  SettingsRepository.kt     + coachVoice pref (DataStore — بدون مهاجرت)
core/sound/SoundManager.kt  + BADGE/LEVELUP
core/tts/CoachNarrator.kt   TTS on-device با fallback خاموش (بدون کتابخانه)
core/theme/Motion.kt        توکن‌های موشن
ui/components/CoachCharacter.kt + JourneyBadge, TrackRings, ZoneCard, AchievementMedal, FeedbackStrip, BurstFeedback
ui/…                        HomeScreen جدید، LessonDetailScreen (Skill Learning Package)،
                            ProgressScreen (Skill Map)، SessionScreen (بازخورد مربی)، Settings (+کلید صدا)
FootballIQApp.kt            AppContainer: + motivationRepository, coachNarrator
```

**نقطه اتصال کم‌ریسک**: `TrainingRepository` و `PlanGenerator` و `AdaptiveEngine` **تغییر نمی‌کنند**؛ `SessionViewModel.complete()` پس از `completeSession` رویداد را به `MotivationRepository.onSessionCompleted(...)` می‌دهد. رگرسیون منطق بازی = صفر.

## ۲. داده و خصوصیت
- همه چیز Room/DataStore محلی؛ بدون شبکه (Manifest هیچ مجوزی ندارد).
- پیشرفت از داده واقعی مشتق می‌شود (sessions/assessments) — امتیاز مجازی جدا و قابل‌گم‌شدن وجود ندارد.
- بدون دوربین/ضبط (هیچ مجوزی) — قابلیت آینده فقط با رضایت آگاهانه والد و طراحی ایمن (خارج از دامنه این فاز).
- AI: در نسخه اول فقط قواعد قابل توضیح؛ افزودن AI آینده فقط با ارزش واقعی + هزینه + حریم خصوصی + نظارت والد بررسی می‌شود (الزام مأموریت — رعایت شد).

## ۳. کارایی
- موتورها pure و یک‌باره per event (بدون حلقه پیوسته)؛ حلقه‌های انیمیشن فقط idle نیما + sweep نور، هر دو با تنظیم خاموش‌شدنی.
- TTS فقط هنگام پخش instantiate نمی‌شود (یک نمونه در AppContainer، shutdown در پایان)؛ وقتی غیرفعال است صفر هزینه.
- حافظه: هیچ فایل باینری جدید تصویری؛ صداها <۱۰۰KB.

## ۴. دسترس‌پذیری
- Reduce Motion: تنظیم انیمیشن‌ها + `LocalAccessibilityManager`؟ ساده و مطمئن: تنظیم درون‌اپ (انیمیشن‌ها: خاموش/روشن) — همه حلقه‌ها به آن احترام می‌گذارند.
- هدف لمسی ≥48dp؛ کنتراست متن (InkDark روی سطوح روشن) حفظ؛ contentDescription فارسی برای آیکون‌ها.
- اپ بدون صدا کامل کار می‌کند.

## ۵. تست
- Unit خالص: قواعد شاخص‌ها/ Journey/ نشان/ بازخورد/ دشواری (شامل تست‌های ممنوعه و صداقت و ضدتکرار).
- Robolectric: مهاجرت 3→4 حفظ داده؛ MotivationRepository roundtrip؛ رندر UI جدید؛ تنظیم انیمیشن=خاموش → فریم ثابت.
- رگرسیون: هر ۱۲۳ تست موجود باید سبز بماند + هر تست جدید.

## ۶. رفتار آفلاین
هیچ مسیر کد جدیدی شبکه نمی‌بیند؛ TTS موتور سیستم است و در نبودش ساکت می‌شود (بدون کرش، بدون دانلود اجباری).
