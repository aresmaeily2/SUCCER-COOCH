# وضعیت اولیه مخزن — قبل از اعمال اصلاحات ممیزی

- تاریخ ثبت: 2026-10-30 (UTC+8)
- شاخه پایه: `main`
- آخرین commit `main`: `6d8c3b8727b661c4adf31ea2185513066d26917a`
  (`feat(theme+test): green-pitch Material3 theme with Vazirmatn typography + androidTest smoke test`)
- همگام با `origin/main`: بله (`git rev-parse main origin/main` یکسان)
- تعداد فایل‌های tracked: 128
- Tag موجود: `v1.0.0` (Release منتشرشده؛ طبق دستور مأموریت دست‌نخورده ماند)
- شاخه اصلاحات: `audit-fixes` از روی همین commit ساخته شد.

## وضعیت CI در لحظه شروع
- آخرین اجرای workflow روی main در GitHub: ناموفق (نصب SDK — `Failed to find package 'tools'`)
- Build و Test در آن اجرا نشده بودند؛ این بررسی از طریق تاریخچه Actions انجام شد و
  اصلاح workflow در commit «fix(ci)» در همین شاخه اعمال گردید.

## فایل‌های کلیدی بازبینی‌شده قبل از تغییر (الزام مرحله اول)
- `.github/workflows/android-build.yml`
- `app/build.gradle.kts`، `gradle/libs.versions.toml`، `gradle/wrapper/gradle-wrapper.properties`
- `data/local/`: Entities.kt، Daos.kt، FootballIQDatabase.kt (نسخه ۱، exportSchema=false، fallbackToDestructiveMigration)
- `domain/`: Progress.kt، Profile.kt، Content.kt، AdaptiveEngine.kt، PromotionPolicy.kt، PlanGenerator.kt، CoachMessages.kt
- `data/repo/`: هر ۵ ریپازیتوری
- `ui/`: تمام ۱۰ صفحه + Components.kt
- `assets/content/`: هر ۸ فایل JSON
- تست‌ها: ۳ کلاس موجود (engine) + AppSmokeTest (androidTest)

## قواعد رعایت‌شده
- هیچ تغییری مستقیم روی main اعمال نشد؛ همه تغییرات در `audit-fixes`.
- هیچ Release جدیدی منتشر نشد و v1.0.0 حذف/بازنویسی نشد.
- هیچ کلید/توکن/رمزی در کد یا گزارش‌ها قرار نگرفت؛ keystore Release خارج از مخزن است.
