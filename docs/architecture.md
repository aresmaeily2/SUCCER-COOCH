# معماری Football IQ Kids

## نمای کلی

معماری MVVM لایه‌ای سبک طبق بند ۱۰ PRD، با DI دستی (بدون فریم‌ورک) برای سادگی و سرعت build نسخه اول.

```
┌──────────────────────────────────────────────────────┐
│ Presentation (Jetpack Compose)                       │
│  ۱۰ صفحه + ViewModel ها + کامپوننت‌های مشترک          │
├──────────────────────────────────────────────────────┤
│ Domain (کاملاً بدون وابستگی اندروید)                  │
│  AdaptiveEngine • PromotionPolicy • PlanGenerator    │
│  CoachMessages • مدل‌های Content/Profile/Progress     │
├──────────────────────────────────────────────────────┤
│ Data                                                 │
│  Room (پروفایل، پیشرفت، جلسات، ارزیابی‌ها، state)      │
│  DataStore (تنظیمات + هش پین والد)                    │
│  Repositories: Content • Profile • Training •        │
│                Progress • Settings                   │
├──────────────────────────────────────────────────────┤
│ Content (نسخه‌بندی‌شده، آفلاین)                        │
│  assets/content/*.json ← ContentRepository           │
│  اعتبارسنجی ارجاع‌ها هنگام بارگذاری اول              │
└──────────────────────────────────────────────────────┘
```

## ماژول‌های PRD → محل پیاده‌سازی

| ماژول PRD | پیاده‌سازی |
|---|---|
| onboarding | `ui/onboarding` |
| player-profile | `data/repo/ProfileRepository` + `domain/model/Profile` |
| academy | `ui/academy` + `ui/skill` |
| skill-library | `domain/model/Content` + `assets/content/skills.json` |
| lesson-player | `ui/lesson` + `ui/exercise` + `ui/components/MotionDiagram` |
| training-session | `ui/session` + `data/repo/TrainingRepository` |
| assessment | `ui/assessment` + ارزیابی خودکار در `TrainingRepository` |
| adaptive-engine | `domain/engine/*` (خالص و تست‌پذیر) |
| progress | `ui/progress` + `data/repo/ProgressRepository` |
| parent-dashboard | `ui/parent` |
| settings | `ui/settings` + `data/repo/SettingsRepository` |
| local-content | `data/repo/ContentRepository` + `assets/content/` |

## جریان داده جلسه تمرین

1. صفحه اصلی → `PlanGenerator.generate(profile, content, learningState)` → `TodayPlan` (با دلایل موتور).
2. شروع جلسه → رکورد `SessionEntity(status=IN_PROGRESS)` در Room.
3. هر تعامل (ثبت تکرار، درصد موفقیت، دشواری) → `saveProgress()` — ذخیره افزایشی؛ بسته‌شدن ناگهانی هیچ چیز را از دست نمی‌دهد (بند ۱۰ PRD).
4. پایان جلسه + ثبت خستگی → `completeSession()`:
   - تجمع شواهد (`SkillProgressEntity`: practiceCount، successSessions، evidenceVariety، gameEvidence)
   - فراخوانی `PromotionPolicy` → در صورت شرایط، ارتقای امتیاز مهارت + ثبت ارزیابی خودکار با منبع ENGINE
   - پیشروی هفته در صورت تکمیل ۳ جلسه (مسیر تسلط‌محور، نه تقویمی)
5. صفحه اصلی جلسه نیمه‌کاره را با همان برنامه ذخیره‌شده (`exerciseIdsJson`) از سر می‌گیرد.

## انیمیشن آموزشی

انیمیشن‌ها داده‌محورند: `assets/content/animations.json` المان‌ها (بازیکن، توپ، مخروط، دروازه، ناحیه، برچسب) را با مسیرهای نرمال‌شده تعریف می‌کند و کامپوننت `MotionDiagram` آن‌ها را روی زمین فوتبال کوچک با `InfiniteTransition` اجرا می‌کند. مزیت: افزودن انیمیشن جدید بدون کد، فقط با JSON — و خاموش‌کردن انیمیشن از تنظیمات.

## چرا Room + DataStore (بدون سرور)؟

بند ۱۰ و ۱۲ PRD: داده‌ها محلی می‌مانند؛ MVP هیچ ارتباط شبکه‌ای ندارد. `backup_rules.xml` و `data_extraction_rules.xml` پشتیبان‌گیری ابری و انتقال دستگاه را نیز مسدود می‌کنند.

## تصمیم‌های معماری مهم

- **Domain خالص:** موتور تطبیق هیچ import اندرویدی ندارد؛ آزمون‌های واحد مستقیم و سریع اجرا می‌شوند.
- **محتوای JSON + اعتبارسنجی سخت‌گیرانه:** هر ارجاع خراب (درس→تمرین، هفته→بازی و ...) در اولین اجرا با پیام دقیق fail می‌شود تا محتوای ناسازگار هرگز وارد اپ نشود.
- **ارقام فارسی:** همه اعداد UI با `faDigits()` فارسی می‌شوند.
- **RTL کامل:** `MainActivity` کل درخت را با `LayoutDirection.Rtl` می‌پیچد.
