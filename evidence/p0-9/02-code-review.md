# P0-9 — بازبینی مستقل خط‌به‌خط کد P0-8 (احراز هویت والد)

بازبینی انجام‌شده روی SHA مبنا `df7793e`؛ اصلاحات در کامیت‌های `aa1a59e` (P1) و `3ddc63d` (P3) ثبت شد.
فایل‌های بازبینی‌شده: `ParentScreen.kt` (کل)، `SettingsRepository.kt` (کل)، `NavGraph.kt`، `AndroidManifest.xml`، `backup_rules.xml`، `data_extraction_rules.xml`، سه فایل تست والد/PIN، `FootballIQApp.kt` (AppContainer).

---

## بند ۱ — آیا PIN در تمام مسیرهای واقعی ورود به ParentScreen اجباری است؟ **بله**

- تنها مسیر ناوبری به بخش والد: `ProgressScreen.onOpenParent` → `navController.navigate(Routes.PARENT)` (`NavGraph.kt:143-144`، تعریف مسیر `NavGraph.kt:37,146-150`). هیچ composable یا دکمه دیگری `ParentScreen` را نمی‌سازد (جست‌وجوی کل `src/main`).
- `ParentScreen` همیشه از `LOADING` شروع و با `load()` به `MATH` می‌رود (`ParentScreen.kt:300-302`, `116-119`); حالت‌های گیت: `ParentGate { LOADING, MATH, PIN_SETUP, PIN_ENTRY, UNLOCKED }` (`:73`).
- عبور از `MATH` فقط از طریق پاسخ صحیح → `PIN_SETUP` (بدون credential) یا `PIN_ENTRY` (با credential) (`:121-142`).
- نتیجه: داشبورد والد (`UNLOCKED` → `ParentDashboardContent`، `:311`) بدون عبور از هر دو لایه غیرقابل‌دسترس است. تست UI: `ParentGateUiTest` ("direct access to the parent route opens the math gate…").

## بند ۲ — مسیر جایگزین/callback/navigation/back stack/state برای دسترسی بدون احراز؟ **یافت نشد**

- Deep link: `AndroidManifest.xml` فقط `MAIN/LAUNCHER` دارد (خطوط ۲۱-۲۷)؛ هیچ `navDeepLink` در NavGraph نیست.
- Back stack: هیچ `BackHandler` سفارشی؛ Back سیستمی `popBackStack` می‌کند و composable را dispose می‌کند؛ ViewModel با `remember { ParentViewModel(container) }` (`:302`) است (نه rememberSaveable/VM factory) → خروج از ترکیب = حذف کامل state. ورود مجدد همیشه VM تازه و قفل تازه است.
- State باقی‌مانده: `LaunchedEffect(Unit) { viewModel.load() }` (`:303`) در هر ترکیب تازه کل state را به `freshLockedState()` ریست می‌کند (`:116-119`, `272-276`).
- پشتیبان‌گیری/انتقال داده: `allowBackup=false` + قوانین full-backup/data-extraction همه‌چیز را exclude می‌کنند (`AndroidManifest.xml:8-10`، `backup_rules.xml`، `data_extraction_rules.xml`) — رکورد PIN از adb backup قابل استخراج نیست.
- تست‌های معادل: «force kill simulation» (`ParentAuthFlowTest`) و «leaving the parent area re-locks it» (`ParentGateUiTest`).

## بند ۳ — محافظت مستقل از UI برای عملیات حساس در ViewModel؟ **بله**

- هر پنج عملیات حساس (`confirmAssessment` `:185`، `adjustScore` `:190`، `deleteAllData` `:195`، `requestDelete` `:203`، `cancelDelete` `:208`) از `guardedSensitiveOp` (`:214-223`) می‌گذرند که خارج از `UNLOCKED` اجرا را رد می‌کند و فقط پیام ثبت می‌کند.
- تست: «sensitive operations are rejected before authentication and allowed after» (`ParentAuthFlowTest`) — حتی `deleteAllData` در قفل هیچ داده‌ای را پاک نمی‌کند.
- یافته P3 (اصلاح شد): پیام ردشدن (`message`) توسط UI رندر نمی‌شد — `ParentScreen.kt:464-466` اکنون آن را در داشبورد نمایش می‌دهد (کامیت `3ddc63d`).

## بند ۴ — گزارش‌ها پیش از احراز واقعاً بارگذاری نمی‌شوند؟ **بله**

- `loadReport()` فقط از `unlock()` (`:224-234`، فراخوانی در `:233`) و پس از عملیات حساسِ مجاز فراخوانی می‌شود.
- `load()`/`lock()` به state با `report=null` برمی‌گردانند (`:272-276`)؛ `submitMathAnswer`/`submitPin` به هیچ Repository محتوایی دست نمی‌زنند (فقط `settings.first()` و `checkParentPin`).
- تست‌ها: «direct access … with no data» و assertNull(report) در سناریوهای قفل (`ParentAuthFlowTest:100-104` و دیگران).

## بند ۵ — قفل ۳۰ ثانیه‌ای با بستن برنامه/restart/تغییر صفحه/بازسازی VM دور زده نمی‌شود؟ **بله**

- شمارنده تلاش‌ها و مُهر زمانی آخرین خطا در DataStore پایدار است (`SettingsRepository.kt:88-91`, `181-190`) — از فرایند و ریبوت جان سالم به‌در می‌برد.
- VM تازه پس از kill همیشه از `MATH` شروع می‌کند و پس از عبور ریاضی، قفل باقی‌مانده از مخزن خوانده می‌شود (`ParentScreen.kt:131-133`).
- تست: «three failed attempts lock the real path even for the correct pin» و «force kill simulation» (`ParentAuthFlowTest`).

## بند ۶ — تغییر ساعت دستگاه/تاریخ می‌تواند قفل زمانی را دور بزند؟ **قبلاً بله — نقص P1 (اصلاح شد)**

- **یافته F-P0-9-1 (P1):** پیاده‌سازی P0-8 قفل را فقط با ساعت دیواری می‌سنجید (`SettingsRepository.kt:140-144` نسخه df7793e: `now - lastFailedPinAt` با `System.currentTimeMillis()`). با جلو کشیدن ساعت دستگاه (+۱ ساعت در تنظیمات اندروید) `elapsed > 30s` می‌شد و قفل بدون انجام هیچ احرازی باز می‌گشت — نقض مستقیم الزام مقاومت در برابر تغییر ساعت.
- **اصلاح (کامیت `aa1a59e`):** قفل دورمدو شد — پنجره فقط وقتی منقضی می‌شود که **هر دو** شاهد منقضی شده باشند:
  - ساعت دیواری (persist، جان سالم در برابر ریبوت) — `SettingsRepository.kt:174`
  - ساعت مونوتونیک boot (`SystemClock.elapsedRealtime()`, persist در کلید جدید `parent_pin_last_failure_boot` `:90`) — `:175-177`
  - `remaining = max(wallRemaining, bootRemaining)` (`:178`); تزریق `bootClockMs` برای تست (`:78-82`).
- **مقاومت اثبات‌شده با تست:** جلو کشیدن ساعت (+۱h) → همچنان Locked (تست Repository «changing the device clock forward…» + تست مسیر واقعی VM «wall-clock tampering cannot bypass the real-path lockout»)، ریبوت → ساعت دیواری نگه می‌دارد («rebooting the device…»).
- سازگاری با کاربران موجود: رکوردهای بدون مُهر boot (نسخه‌های قبلی) دقیقاً رفتار قبلی ساعت‌دیواری را دارند (`:176-177` + تست «failure record without a boot witness…») — مهاجرت امن و بدون داده‌ازدست‌رفته.

## بند ۷ — خروج و ورود مجدد همیشه احراز از ابتدا؟ **بله**

- دکمه بازگشت داشبورد اول `viewModel.lock()` بعد `onBack()` (`ParentScreen.kt:455-459`); Back سیستمی/ناوبری → dispose کامپوزیشن → VM حذف (`:302`).
- `lock()`/`load()` شامل ریست `report`، `deleteArmed` و شمارنده قفل UI است (`:179-183`, `272-276`).
- تست: «leaving the parent area re-locks everything» (`ParentAuthFlowTest`)، «leaving the parent area re-locks it and demands the pin again» (`ParentGateUiTest`).

## بند ۸ — مهاجرت PIN قدیمی امن، قابل‌تکرار و بدون از دست رفتن داده؟ **بله**

- فرمت قدیمی (SHA-256 بدون نمک، ۶۴ hex) هنوز verify می‌شود (`SettingsRepository.kt:166-172`) و فقط **پس از** verify موفق به `v2:<salt>:<hash>` (PBKDF2-HMAC-SHA256، ۱۲۰٬۰۰۰ تکرار، salt تصادفی ۱۶ بایتی) ارتقا می‌یابد (`:124-127`, `:186-193`).
- خرابی میانی نوشتن: رکورد legacy دست‌نخورده می‌ماند و بار بعد دوباره verify/ارتقا می‌شود → والد هرگز قفل نمی‌شود؛ تکرار مهاجرت idempotent است (`isLegacyFormat` پس از ارتقا false).
- تست: «legacy unsalted record still verifies and upgrades transparently»، «legacy record with wrong pin never upgrades»، و نسخه مسیر واقعی «legacy unsalted pin record migrates transparently in the real path without data loss» (`ParentAuthFlowTest` — نشان می‌دهد داده کاربر (soundOn) دست‌نخورده می‌ماند و تلاش ناموفق شمرده نمی‌شود).
- مهاجرت قفل P0-9 (بند ۶) هم همین تضمین‌ها را دارد.

## بند ۹ — افشای PIN/Salt/داده حساس در Logcat/گزارش خطا/فایل موقت/خروجی تست؟ **یافت نشد**

- جست‌وجوی `Log.`/`println`/`printStackTrace` در کل `src/main` و `src/test`: هیچ نتیجه‌ای. هیچ crash-reporter/telemetry در برنامه نیست (اپ کاملاً آفلاین؛ `AndroidManifest` هیچ permission ندارد).
- PIN هرگز plain ذخیره نمی‌شود (فقط رکورد `v2:` نمکی) و ورودی‌های UI همه `PasswordVisualTransformation` + `NumberPassword` دارند (`ParentScreen.kt:369-383`, `419-427`).
- تست‌ها فقط PIN ترکیبی به‌کار می‌برند و خروجی XML تست‌ها حاوی PIN نیست (بازبینی شد). DataStore فقط هش را نگه می‌دارد.

## بند ۱۰ — مسیر بازیابی/تغییر PIN بدون احراز قبلی؟ **وجود ندارد**

- تنها راه به‌وجود آمدن PIN: `setupPin` که فقط در گیت `PIN_SETUP` (بعد از عبور ریاضی و فقط وقتی هیچ PIN وجود ندارد) اجرا می‌شود (`ParentScreen.kt:145-159`).
- `clearParentPin()` هیچ فراخوانی در `src/main` ندارد (فقط یک تست) → از UI غیرقابل‌دسترس. `wipeAll()` فقط از `deleteAllData` (پشت گارد UNLOCKED) فراخوانی می‌شود.
- هیچ UI «فراموشی PIN» وجود ندارد؛ متن راهنما صریح می‌گوید بازیابی فقط با پاک‌کردن داده برنامه از تنظیمات اندروید (`ParentScreen.kt:398-401`).

---

## یافته‌های این بازبینی

| شناسه | شدت | شرح | وضعیت |
| --- | --- | --- | --- |
| F-P0-9-1 | **P1** | دور زدن قفل ۳۰ ثانیه‌ای با تغییر ساعت دستگاه (فقط ساعت دیواری) | **اصلاح شد** — کامیت `aa1a59e` + ۴ تست جدید |
| F-P0-9-2 | P3 | پیام ردشدن عملیات حساس در داشبورد رندر نمی‌شد (کاربر بازخورد نمی‌گرفت) | **اصلاح شد** — کامیت `3ddc63d` |
| F-P0-9-3 | P2 (باز) | PIN ضعیف (مثل 1111/1234) در راه‌اندازی رد نمی‌شود. تخفیف: گیت ریاضی + قفل ۳ تلاش/۳۰ ثانیه حمله آنلاین را محدود می‌کند؛ حمله آفلاین با PBKDF2 نمکی پرهزینه است. پیشنهاد: سیاهه‌ی PINهای رایج در نسخه بعد | باز — برای نسخه بعد |
| F-P0-9-4 | P3 (باز) | `.gitignore` شامل `*.keystore`/`*.jks` نیست (کلید بیرون مخزن است، پس ریسک عملی ناچیز) | باز — یک‌خطی برای نسخه بعد |

## شواهد تست مرتبط

- ۲۹ تست والد/PIN سبز (۱۳ ViewModel-path + ۶ Compose UI + ۱۰ Repository) — ۴ تست جدید P0-9.
- کل مجموعه: ۱۲۰/۱۲۰، ۰ skipped — جزئیات در `05-tests-and-builds.txt`.
