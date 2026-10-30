# گزارش اصلاحات ممیزی مستقل — Football IQ Kids v1.0.1

**شاخه:** `audit-fixes` (هیچ تغییری روی `main` اعمال نشده است)
**تاریخ:** ۲۰۲۶-۱۰-۳۰ · **نسخه جدید:** `1.0.1` (versionCode 2)

این گزارش ۱۸ بند تحویل‌نهایی مأموریت را پوشش می‌دهد. همه اصلاحات در سطح کد اعمال شده، تست‌های جدید نوشته و اجرا شده و هیچ ادعایی بدون شواهد ثبت نشده است.

---

## ۱) فهرست ایرادهای ممیزی و وضعیت هرکدام

| # | ایراد ممیزی | اولویت | وضعیت | محل اصلاح |
|---|---|---|---|---|
| ۱ | شکست CI در نصب SDK (`Failed to find package 'tools'`)؛ Build/Test اجرا نشده بود | P0 | ✅ اصلاح شد | `.github/workflows/android-build.yml` |
| ۲ | امتیاز صفر ارزیابی با «ارزیابی‌نشده» یکی می‌شد | P0 | ✅ اصلاح شد + مهاجرت دیتابیس | مدل/داده/موتور/UI + تست |
| ۳ | فقط یکی از HOME/FIELD قابل انتخاب بود | P0 | ✅ هر دو + انتخاب محیط هر جلسه | Profile/PlanGenerator/Onboarding/Settings |
| ۴ | نبود هشدار ایمنی در ۵ تمرین، ۲ درس، ۲ بازی (+۱ ارزیابی کشف‌شده) | P0 | ✅ همه نوشته شد + اعمال اجباری | محتوای JSON + ContentValidator |
| ۵ | بازی‌های چندنفره بدون جایگزین تک‌نفره | P0 | ✅ هر ۱۰ بازی | `soloVariant` + نمایش در UI |
| ۶ | انیمیشن ZONE به‌دلیل نبود w/h تقریباً نامرئی | P1 | ✅ اصلاح شد | `AnimElement` + `AnimLayout` |
| ۷ | `fallbackToDestructiveMigration()` (خطر حذف داده) | P0 | ✅ حذف شد + ۲ Migration + تست | `Migrations.kt` |
| ۸ | تنظیمات نمایشی (موسیقی/اعلان) | P1 | ✅ صوت واقعی شد؛ دو گزینه نمایشی حذف شد | `SoundManager`/Settings |
| ۹ | پوشش تست ناکافی برای سناریوهای واقعی | P1 | ✅ ۷۲ تست (از ۲۱) | ۹ کلاس تست جدید |
| ۱۰ | امضای Release با کلید debug | P0 | ✅ جداسازی کامل + keystore اختصاصی | `build.gradle.kts` + docs |
| ۱۱ | تست دستگاه واقعی انجام نشده بود | P0 | ⚠️ **انجام نشد** — اعلام صریح | `evidence/device-test/README.md` |
| ۱۲ | بازبینی آموزشی برنامه ۱۲ هفته | — | ✅ انجام شد (بدون ادعای تأیید مربی) | `docs/content-review.md` |

**کشف مهم حین تست:** باگ پنهانی که برنامه هرگز از هفته ۱ عبور نمی‌کرد (بازنویسی `app_state` با snapshot کهنه در `completeSession`) — توسط تست سناریو کشف و با تست پوشش داده شد.

## ۲) فهرست فایل‌های تغییرکرده

```
.github/workflows/android-build.yml        بازنویسی CI
app/build.gradle.kts                       امضا/نسخه/lint/اسکیما/وابستگی تست
gradle/libs.versions.toml                  robolectric، room-testing، test-core، sqlite-framework
app/schemas/.../{1,2,3}.json               تاریخچه اسکیمای Room
src/main/java/.../data/local/
  Entities.kt                              assessed + environments
  Migrations.kt                            جدید: MIGRATION_1_2، MIGRATION_2_3
  FootballIQDatabase.kt                    v3، حذف fallback، addMigrations
src/main/java/.../data/repo/
  TrainingRepository.kt                    معناشناسی ارزیابی + باگ هفته
  ProgressRepository.kt                    گزارش خالص دامنه
  ProfileRepository.kt                     مجموعه محیط‌ها + updateEnvironments
  ContentRepository.kt                     تفویض به ContentValidator
  SettingsRepository.kt                    فقط تنظیمات واقعی
src/main/java/.../domain/
  model/Progress.kt                        NOT_YET + assessed + scoreLabelFa
  model/Profile.kt                         environments (Set)
  model/Content.kt                         AnimElement.w/h + GameScenario.soloVariant
  engine/AdaptiveEngine.kt                 قاعده ۱a/۱b
  engine/PlanGenerator.kt                  context + ساده‌سازی + جایگزین‌های محیط
  engine/CoachMessages.kt                  بازخورد امتیاز صفر
  progress/ParentReportBuilder.kt          جدید: گزارش والد بدون وابستگی دیتابیس
  content/ContentValidator.kt              جدید: قواعد اعتبارسنجی
src/main/java/.../core/sound/SoundManager.kt  جدید: صدای واقعی
src/main/res/raw/{sfx_success,sfx_click,sfx_error}.wav  جدید
src/main/java/.../ui/                      ۱۰ صفحه به‌روزشده + components/AnimLayout.kt
src/main/assets/content/*.json             ایمنی/جایگزین تک‌نفره/غنای هشدارها
src/test/java/.../                         ۹ کلاس تست جدید + ۲ کلاس به‌روزشده
tools/validate_content.py                  جدید: اعتبارسنج CI
docs/{release-signing,audit-fixes-report,content-review}.md  جدید/به‌روز
evidence/                                  شواهد اجرا
```

## ۳) توضیح فنی هر اصلاح

**CI (P0-۱):** workflow قبلی به SDK ضمنی runner تکیه داشت و در تاریخچه با `Failed to find package 'tools'` شکست خورده بود (پکیج `tools` منسوخ است و نباید نصب شود). جدید: `android-actions/setup-android@v3` + نصب صریح و دقیقِ `platform-tools`، `platforms;android-35`، `build-tools;35.0.0` مطابق مقادیر واقعی پروژه (compileSdk=35، buildToolsVersion=35.0.0 که اکنون صریح شده)، پذیرش لایسنس‌ها، و اجرای `validate_content.py` → `assembleDebug` → `testDebugUnitTest` → `lintDebug` → `assembleRelease` (امضاشده با Secrets، در نبود آن‌ها unsigned با هشدار). Trigger روی `main`، `audit-fixes` و PR.

**ارزیابی (P0-۲):** `SkillScore.UNASSESSED(0)` حذف و به `NOT_YET(0، «هنوز نمی‌تواند انجام دهد»)` تبدیل شد؛ تمایز با فلگ صریح `SkillProgress.assessed` انجام می‌شود (هرگز از عدد امتیاز استنتاج نمی‌شود). ذخیره‌سازی: ستون `assessed` (v2) با مهاجرتی که امتیازهای ۱..۳ و **رکوردهای جدول assessments** (ردپای حسابرسی) را بازیابی می‌کند. موتور: قاعده ۱a (ارزیابی‌نشده → مقدماتی) جدا از ۱b (ارزیابی‌شده با صفر → ساده‌سازی + کمک). گزارش والد: «آموخته‌شده» فقط با assessed=true. UI: چهار صفحه برچسب‌های متفاوت را نشان می‌دهند.

**محیط‌ها (P0-۳):** `PlayerProfile.environments: Set` (حداقل یکی)؛ اگر هر دو موجود باشند، قبل از شروع هر جلسه «امروز کجا تمرین می‌کنی؟» پرسیده و `PlanGenerator` دقیقاً بر اساس همان context فیلتر می‌کند — تمرین مخصوص زمین هرگز به‌عنوان تمرین خانگی نمایش داده نمی‌شود؛ اولویت با تمرین جایگزین واقعی هم‌مهارت (`-alt`، بدون تکرار در یک جلسه)، بعد متنِ `homeVariant` امن، و در نهایت هشدار صریح. `MIGRATION_2_3` جدول profile را بازسازی و محیط قدیمی را به مجموعه نگاشت می‌کند. تغییر محیط پس از شروع برنامه از تنظیمات ممکن است و برنامه جلسه بعد را تطبیق می‌دهد.

**ایمنی محتوا (P0):** برای ۹ مورد پرچم‌دار هشدار فعالیت‌محور واقعی نوشته شد (فضا، تجهیزات، مسیر خالی پاس/شوت، نظارت بزرگ‌تر متناسب با خطر، ممنوعیت خیابان/پارکینگ). ۳۷ تمرین و ۱۸ درسِ دارای هشدار تک‌کلمه‌ای با قواعد مبتنی بر محتوای خودشان غنی شدند. هر ۱۰ بازی `soloVariant` واقعی گرفت (بطری=مدافع، دیوار=هم‌بازی، چالش ثبت رکورد) و در مرحله بازی UI نمایش داده می‌شود. `ContentValidator` (دامنه) + `tools/validate_content.py` (CI) نبود ایمنی/soloVariant را خطا می‌گیرند.

**انیمیشن (P1):** `AnimElement` اکنون `w/h` دارد؛ `AnimLayout` (منطق خالص) مستطیل ZONE را با اولویت w/h → اولین نقطه path → مقدار پیش‌فرض امن، حداقل اندازه قابل‌دیدن (۸٪ ضلع کوچک‌تر)، مهار داخل بوم و حفظ نسبت در ابعاد مختلف محاسبه می‌کند.

**دیتابیس (P0):** `fallbackToDestructiveMigration` حذف؛ نسخه ۱→۲→۳ با دو Migration صریح؛ اسکیمای هر سه نسخه export و commit شد. تست مهاجرت به‌صورت انتها-به-انتها: دیتابیس واقعی فایل‌محور با DDL دقیق نسخه ۱ (منبع: `schemas/1.json`) + داده واقعی ساخته، با همان builder برنامه باز می‌شود (Room خودش اسکیمای خروجی مهاجرت را اعتبارسنجی می‌کند) و داده‌ها با DAOهای واقعی بررسی می‌شوند. (MigrationTestHelper در AGP 8.7 بدون merge-assets تست واحد قابل استفاده نبود؛ روش انتخاب‌شده حتی سخت‌گیرانه‌تر است.)

**تنظیمات (P1):** سه افکت صوتی واقعی (WAV تولیدشده) با SoundPool پیاده و به پایان جلسه/ثبت ارزیابی/گام‌ها وصل شد؛ کلید صوت واقعاً پخش را قطع می‌کند (تست شده). گزینه‌های نمایشی «موسیقی» و «یادآور تمرین» از UI و مدل حذف و در UI صریحاً نوشته شد که یادآور پیاده‌سازی نشده است. وضعیت مجوزها شفاف شد (بدون مجوز حساس).

**امضا (P0):** release فقط با ورودی‌های امن (`RELEASE_KEYSTORE_*` از Secrets، فلگ‌های Gradle یا `signing.properties` گیت‌ایگنورد) امضا می‌شود؛ در نبود ورودی‌ها خروجی **unsigned** با هشدار است (هرگز debug نه). keystore اختصاصی (RSA-2048، alias `football-iq-release`، اعتبار ۱۰۰۰۰ روز) **خارج از مخزن** در `download/release-signing/` تولید شد. تأثیر تغییر کلید: v1.0.0 با کلید debug امضا شده بود؛ ارتقای مستقیم به 1.0.1 با `INSTALL_FAILED_UPDATE_INCOMPATIBLE` رد می‌شود و کاربر باید حذف/نصب کند (ریسک ثبت‌شده).

## ۴) commitهای شاخه `audit-fixes`

| commit | موضوع |
|---|---|
| `1b579d6` | chore(db): schema export v1 baseline |
| `d5bc1d2` | fix(assessment)!: score 0 ≠ unassessed (P0) |
| `0a1ba23` | feat(environments)!: HOME+FIELD هم‌زمان (P0) |
| `1fd4914` | fix(content): ایمنی محتوا + soloVariant (P0) |
| `fe1db78` | fix(animations): ZONE w/h (P1) |
| `17c1b88` | test(db): مهاجرت انتها-به-انتها (P0) |
| `4f3af44` | feat(settings): صوت واقعی + حذف گزینه‌های نمایشی (P1) |
| `3e061ed` | fix(build)!: امضای Release امن + v1.0.1 (P0) |
| `7e0ed15` | test(scenarios): پوشش سناریوها + کشف/رفع باگ هفته (P1) |
| بعدی | docs(evidence)/fix(lint)/chore(evidence) — گزارش‌ها و شبیه‌سازی CI |

(فهرست نهایی دقیق: `git log --oneline main..audit-fixes`)

## ۵) گزارش CI

- Workflow جدید روی push به `audit-fixes` فعال است؛ **مراحل دقیق CI به‌صورت کامل در محلی شبیه‌سازی و ثبت شد**: `evidence/ci-local/ci-simulation.log` — همه سبز:
  - `validate_content.py` → VALID (خروج ۰)
  - `assembleDebug` → SUCCESSFUL
  - `testDebugUnitTest` → ۷۲/۷۲ موفق
  - `lintDebug` → ۰ خطا (۶۴ هشدار صرفاً راهنما؛ عمدتاً پیشنهاد نسخه وابستگی‌ها)
  - `assembleRelease` (مسیر بدون Secrets) → SUCCESSFUL با خروجی `app-release-unsigned.apk` طبق طراحی
- **محدودیت شفاف:** توکن GitHub فعلی مجوز خواندن Actions ندارد (`Resource not accessible by personal access token`)؛ بنابراین وضعیت لحظه‌ای اجرای Actions قابل مشاهده از اینجا نیست. لطفاً تب **Actions** مخزن را ببینید؛ طبق شبیه‌سازی محلی و ساخت واقعی بسته‌ها، انتظار اجرای سبز کامل وجود دارد.

## ۶،۷) خروجی تست‌های Unit / Android-Compose

- **۷۲ تست، ۰ شکست، ۰ رد** — `evidence/tests/testDebugUnitTest/` (XML خام) + خلاصه در `ci-simulation.log`.
- تست‌های Compose واقعی (`PersianRtlUiTest`) با Robolectric روی JVM اجرا شدند (رندر و چیدمان RTL).
- تست‌های androidTest (AppSmokeTest) نیازمند دستگاه/شبیه‌ساز هستند — اجرا نشدند (بند ۱۱).

## ۸) گزارش Lint و بررسی کد

- `lintDebug`: **۰ خطا**، ۶۴ هشدار. توزیع: ۵۴ `GradleDependency` (پیشنهاد نسخه جدید)، ۳ `AndroidGradlePluginVersion`، ۴ `AutoboxingStateCreation`، ۱ `LockedOrientationActivity` (قفل portrait — تصمیم عمدی اپ کودک)، ۱ `DiscouragedApi`، ۱ `ObsoleteSdkInt`، ۱ `UnusedResources`، ۳ `ObsoleteLintCustomCheck`. گزارش کامل: `evidence/ci-local/lint-results-debug.html`.
- یک خطای واقعی Compose (`UnrememberedMutableState`) توسط Lint کشف و رفع شد.

## ۹) نتیجه تست مهاجرت دیتابیس

- `DatabaseMigrationTest`: ساخت v1 دقیق + داده (پروفایل، پیشرفت ۳ وضعیت مختلف، جلسه کامل، رکورد ارزیابی صفر، app_state) → بازکردن با builder واقعی → مهاجرت ۱→۲→۳ موفق، اعتبارسنجی اسکیمای Room عبور، همه داده‌ها سالم، امتیاز صفرِ دارای رکورد به «ارزیابی‌شده» بازیابی شد و بی‌سابقه «ارزیابی‌نشده» ماند.
- مسیر builder بدون destructive fallback تأیید شد.

## ۱۰) اعتبارسنجی فایل‌های محتوایی

- `tools/validate_content.py` → **VALID**: ۸ مهارت، ۲۰ درس، ۴۲ تمرین، ۱۰ ارزیابی، ۱۰ بازی، ۳۰ انیمیشن، ۱۲ هفته×۳ جلسه؛ ارجاع‌ها، ایمنی، soloVariant، دسترس‌پذیری HOME/FIELD، مختصات و ZONE انیمیشن‌ها.
- همین قواعد در اجرا (`ContentValidator`) و در تست (`ContentValidatorTest`) پوشش داده شده است.

## ۱۱) گزارش تست انیمیشن‌ها

- `AnimationLayoutTest` (۹ تست): w/h صریح، حفظ نسبت بین ۳۶۰×۲۱۰ و ۱۰۸۰×۶۳۰، fallback امن، استخراج از path، بزرگ‌سازی ZONE بسیار کوچک، مهار لبه‌ها، و تست‌های بسته واقعی (پارس سالم w/h، همه ZONEها قابل‌دید و داخل بوم در دو اندازه، انواع عناصر مجاز، مختصات در بازه).

## ۱۲) تست دستگاه واقعی

**انجام نشده — صریحاً اعلام می‌شود.** در این محیط (سندباکس بدون دستگاه اندروید واقعی) امکان نصب و آزمایش روی گوشی وجود ندارد و تست شبیه‌ساز/Robolectric به‌جای تست دستگاه واقعی معرفی نمی‌شود. چک‌لیست آماده اجرا: `evidence/device-test/README.md`.

## ۱۳،۱۴) APKها

- `FootballIQKids-v1.0.1-debug.apk` (تقریباً ۲۱.۸MB) — تولید و بازبینی‌شده با aapt (versionCode=2، versionName=1.0.1، minSdk 26، targetSdk 35).
- `FootballIQKids-v1.0.1-release-signed.apk` — با کلید اختصاصی جدید امضا شده (`apksigner verify`: CN=Football IQ Kids — نه Android Debug). طبق دستور مأموریت **هیچ Release جدیدی در GitHub منتشر نشده است**؛ نسخه v1.0.0 دست‌نخورده ماند.
- CI بدون Secrets خروجی unsigned می‌دهد؛ پس از ثبت Secrets (دستورالعمل: `docs/release-signing.md`) آرتیفکت signed تولید می‌شود.

## ۱۵) اسکرین‌شات‌های تست

**در دسترس نیست** (وابسته به دستگاه واقعی — بند ۱۲). جایگزین شواهد UI: تست‌های Compose واقعی RTL/مقیاس امتیاز (بند ۶و۷). پس از اجرای چک‌لیست دستگاه، خروجی‌ها را در `evidence/device-test/` قرار دهید.

## ۱۶) موارد باقی‌مانده و ریسک‌های شناخته‌شده

1. **تست دستگاه واقعی + اسکرین‌شات** انجام نشده (چک‌لیست آماده است).
2. **تغییر کلید امضا:** نصب به‌روزرسانی روی v1.0.0 ممکن نیست (حذف/نصب لازم؛ داده‌های محلی حذف می‌شود).
3. **Secrets تنظیم نشده** — توکن فعلی مجوز Actions/Secrets ندارد؛ تا ثبت دستی، CI خروجی Release را unsigned می‌دهد.
4. هشدارهای Lint راهنما (۶۴) — عمدتاً پیشنهاد نسخه وابستگی‌ها؛ مانع انتشار نیستند.
5. محتوا همچنان «پیش‌نویس در انتظار تأیید مربی فوتبال» است (الزام PRD) — ادعای تأیید مربی وجود ندارد.
6. آستانه‌های ارتقا (۷۰٪/۲ جلسه) آزمایشی است و باید با داده واقعی تنظیم شود.
7. یادآور تمرین پیاده‌سازی نشده (UI صادقانه این را می‌گوید).
8. androidTest ابزارمحور اجرا نشده (نیازمند دستگاه).

## ۱۷) دستورالعمل اجرای پروژه از ابتدا

```bash
git clone https://github.com/aresmaeily2/SUCCER-COOCH && cd SUCCER-COOCH && git checkout audit-fixes
# پیش‌نیاز: JDK 17، Android SDK (platforms;android-35، build-tools;35.0.0)
python3 tools/validate_content.py        # اعتبارسنجی محتوا
./gradlew testDebugUnitTest              # ۷۲ تست
./gradlew lintDebug                      # Lint
./gradlew assembleDebug                  # APK دیباگ
./gradlew assembleRelease                # بدون ورودی امضا → unsigned
# ساخت امضاشده:
./gradlew assembleRelease \
  -PreleaseKeystore=/path/football-iq-release.keystore \
  -PreleaseStorePassword=... -PreleaseKeyAlias=football-iq-release -PreleaseKeyPassword=...
```

## ۱۸) پیشنهاد دقیق برای ممیزی مستقل بعدی

1. **Actions/Secrets:** مجوز Actions:read به یک توکن بازبینی داده شود یا اجرای Actions مخزن بررسی شود؛ Secrets طبق §۲ `docs/release-signing.md` ثبت و آرتیفکت signed تأیید شود.
2. **دستگاه واقعی:** اجرای `evidence/device-test/README.md` روی حداقل یک گوشی (اندروید ۸+) و بارگذاری اسکرین‌شات‌ها؛ سناریوی حذف v1.0.0→نصب 1.0.1 حتماً آزمایش شود.
3. **بازتولید تست‌ها:** اجرای `./gradlew testDebugUnitTest` و تطابق ۷۲/۷۲؛ سپس بررسی تست مهاجرت (`DatabaseMigrationTest`) به‌عنوان سند رفع P0 دیتابیس.
4. **نمونه‌گیری محتوا:** هشدارهای ایمنی ۹ مورد پرچم‌دار و ۱۰ `soloVariant` از نظر واقعی‌بودن با نظر مربی بررسی شود.
5. **کد-ریویو متمرکز:** `Migrations.kt`، `TrainingRepository.completeSession` (باگ هفته)، `PlanGenerator` (فیلتر context) و `app/build.gradle.kts` (امضا).
6. **ادغام:** در صورت تأیید، merge `audit-fixes` → `main` با merge-commit (نه force-push)؛ سپس تصمیم انتشار v1.0.1 با مسئولیت امضا.
