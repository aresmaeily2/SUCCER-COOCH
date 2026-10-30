# گزارش بازبینی مستقل نهایی — شاخه `audit-fixes` (Football IQ Kids v1.0.1)

**تاریخ:** ۲۰۲۶-۱۰-۳۰ · **بازبین:** مأموریت تکمیلی P0 (بازبینی مستقل، بدون اعمال تغییر روی کد محصول)
**دامنه:** diff کامل `main...audit-fixes` — **۸۵ فایل، ۱۰٬۶۱۸ سطر افزوده، ۱٬۶۳۵ سطر حذف‌شده، ۱۳ کامیت**

> **حکم خلاصه: NOT READY FOR MERGE (هنوز)** — با شرط؛ همه اصلاحات بحرانی در سطح کد مستقلاً تأیید شدند و هیچ اشکال مسدودکننده‌ای در کد پیدا نشد، اما **دو مورد بحرانی فاقد شواهد مستقل است**: (۱) سبز بودن اجرای واقعی GitHub Actions روی `e6c5dda` (مانع دسترسی — بند ۳)، (۲) آزمایش روی دستگاه واقعی (بند ۸). طبق معیار موفقیت مأموریت، موارد آزمایش‌نشده باقی‌مانده تلقی می‌شوند.

---

## ۱) وضعیت دقیق Git و Remote

| مورد | مقدار | منبع |
|---|---|---|
| HEAD محلی (`audit-fixes`) | `e6c5dda45266ca2c547aaad2df5f4599a8fedcd8` | `git rev-parse` |
| Remote `origin/audit-fixes` | `e6c5dda45266ca2c547aaad2df5f4599a8fedcd8` | `git ls-remote` |
| **مقایسه با کامیت اعلام‌شده `e6c5dda`** | **دقیقاً یکسان — بدون اختلاف Local/Remote** | `git diff audit-fixes origin/audit-fixes` = خالی |
| Remote `main` | `6d8c3b8727b661c4adf31ea2185513066d26917a` (دست‌نخورده) | `git ls-remote` |
| تگ‌ها | فقط `v1.0.0` → `6d8c3b8` (دست‌نخورده، جابه‌جا/بازنویسی نشده) | `git ls-remote --tags` |
| Working Tree | تمیز (فقط پوشه شواهد همین بازبینی، untracked) | `git status` |
| جلوتر/عقب‌تر از main | **۱۳ جلوتر، ۰ عقب‌تر** (هم محلی هم Remote) | `git rev-list --count` |
| فوروارد/ریست اجباری | هیچ؛ تاریخچه خطی روی main ساخته شده | `git log main..audit-fixes` |

شواهد خام: `evidence/final-independent-review/01-git-initial-state.txt`

## ۲) فهرست کامیت‌های بررسی‌شده (۱۳ کامیت، همه خوانده و تطبیق داده شد)

| # | کامیت | موضوع | نتیجه بازبینی |
|---|---|---|---|
| ۱ | `1b579d6` | baseline اسکیمای Room v1 | ✅ سالم |
| ۲ | `d5bc1d2` | امتیاز صفر ≠ ارزیابی‌نشده (P0) | ✅ سالم — بند ۷ |
| ۳ | `0a1ba23` | HOME+FIELD هم‌زمان (P0) | ✅ سالم — بند ۷ (یافته F-1 در محور بازی‌ها) |
| ۴ | `1fd4914` | ایمنی محتوا + soloVariant (P0) | ✅ سالم |
| ۵ | `fe1db78` | انیمیشن ZONE با w/h (P1) | ✅ سالم |
| ۶ | `17c1b88` | تست مهاجرت ۱→۳ (P0) | ✅ سالم — بند ۷ |
| ۷ | `4f3af44` | صدای واقعی + حذف گزینه نمایشی (P1) | ✅ سالم |
| ۸ | `3e061ed` | امضای امن Release + v1.0.1 (P0) | ✅ سالم — بند ۶ |
| ۹ | `7e0ed15` | تست سناریوهای واقعی (P1) | ✅ سالم — کشف باگ هفته و رفع آن |
| ۱۰ | `83cf0f3` | رفع UnrememberedMutableState | ✅ سالم |
| ۱۱ | `441ee9d` | گزارش وضعیت اولیه | ✅ مستند |
| ۱۲ | `88092e5` | گزارش ۱۸ بند + بازبینی آموزشی | ✅ مستند |
| ۱۳ | `e6c5dda` | لاگ بازتأیید نهایی | ✅ مستند |

## ۳) نتایج GitHub Actions — **مانع دسترسی (BLOCKER)**

وضعیت اجرای واقعی Actions برای `e6c5dda` **قابل مشاهده نیست**. سه endpoint با پاسخ ۴۰۳ رد شدند (شواهد خام: `02-github-api-probes.txt`):

```
GET /actions/runs?branch=audit-fixes   → 403 "Resource not accessible by personal access token"
GET /actions/workflows                 → 403
GET /commits/e6c5dda/check-runs        → 403
```

هدر پاسخ نشان می‌دهد توکن فعلی فقط `metadata=read` دارد. **طبق مأموریت، شبیه‌سازی محلی جایگزین تأیید Actions تلقی نشد** و به‌عنوان شاهد محلی در گزارش قبلی فقط ضمیمه است.

**روش دقیق فراهم‌کردن دسترسی حداقلی (یکی از سه راه):**

1. **Fine-grained PAT (پیشنهادی):** GitHub → Settings → Developer settings → Fine-grained tokens → توکن موجود را ویرایش کنید → Repository permissions → **Actions: Read-only** → ذخیره. توکن فعلی این مخزن را می‌شناسد؛ همین یک مجوز کافی است.
2. **بازبینی دستی بدون توکن:** تب **Actions** مخزن را در مرورگر باز کنید؛ اجرای workflow «Android Build, Tests & Lint» روی کامیت `e6c5dda` باید سبز باشد (مراحل: Validate content → assembleDebug → testDebugUnitTest → lintDebug → assembleRelease). اسکرین‌شات آن را در `evidence/final-independent-review/` قرار دهید.
3. **CLI:** با توکن دارای مجوز فوق: `gh run list --branch audit-fixes --limit 5` و `gh run view <id> --log-failed`.

نکته: Workflow روی هر push به `audit-fixes` اجرا می‌شود؛ چون `e6c5dda` push شده است، به‌احتمال زیاد اجرا وجود دارد — اما «به‌احتمال زیاد» شاهد نیست و تا مشاهده سبز، این بند **تأییدنشده** می‌ماند.

## ۴) نتایج تست‌ها (اجرای واقعی محلی — ضمیمه، نه جایگزین بند ۳)

- `./gradlew testDebugUnitTest`: **۷۲ تست، ۰ شکست، ۰ خطا، ۰ رد** (۱۲ کلاس؛ XML خام: `evidence/tests/testDebugUnitTest/`)
- `tools/validate_content.py`: **VALID** (۸ مهارت، ۲۰ درس، ۴۲ تمرین، ۱۰ ارزیابی، ۱۰ بازی، ۳۰ انیمیشن، ۱۲ هفته)
- Lint: **۰ خطا، ۶۴ هشدار** راهنما (`lint-results-debug.txt/html`)
- تست‌های androidTest ابزارمحور اجرا نشدند (دستگاه ندارد — بند ۸)

## ۵) نتایج Build

| بسته | نتیجه |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL (۴۳ task) |
| `assembleRelease -PunsignedRelease` | BUILD SUCCESSFUL → `app-release-unsigned.apk` طبق طراحی (بند ۶ و ۴ فایل 04) |

## ۶) نتایج بررسی APK و امضا

(شواهد کامل: `03-apk-signing-verification.txt`)

| APK | versionCode/Name | امضا (apksigner verify: exit 0) |
|---|---|---|
| `FootballIQKids-v1.0.1-debug.apk` | 2 / 1.0.1 | `CN=Android Debug` — درست برای دیباگ |
| `FootballIQKids-v1.0.1-release-signed.apk` | 2 / 1.0.1 | `CN=Football IQ Kids, OU=Family, O=Aresmaeily, C=IR` — کلید اختصاصی، **نه debug** |

- هر دو APK: `minSdk=26`، `targetSdk=35`، compileSdk=35، بدون هیچ مجوز اندروید.
- **مخزن کلید:** خارج از Git در `download/release-signing/` (keystore RSA-2048، alias `football-iq-release`، اعتبار ۱۰۰۰۰ روز + base64 آماده Secrets + رمز).
- **Git کاملاً تمیز:** هیچ `.jks/.keystore/signing.properties/keystore-*` ردیابی نمی‌شود؛ بررسی تاریخچه (`--diff-filter=A` روی همه کامیت‌ها) نشان می‌دهد هرگز commit نشده‌اند.
- **پشتیبان‌گیری:** ⚠️ فعلاً کلید فقط در همین محیط وجود دارد (تک‌نسخه). مالک باید پیش از اتکا، پوشه `release-signing/` را در مخزن رمزنگاری‌شده/مدیر رمز کپی کند؛ گم‌شدن کلید = امکان هیچ به‌روزرسانی با همان هویت. (اقدام لازم — بند ۱۰)
- **محافظ Workflow:** اگر Secrets ثبت نشده باشند خروجی `app-release-unsigned.apk` نام می‌گیرد و مسیر آپلود آرتیفکت (`app-release.apk`) با آن مطابقت نمی‌کند → **APK بدون امضا آپلود/منتشر نمی‌شود**؛ هیچ گام انتشار Release در Workflow وجود ندارد. (شواهد: `04-signing-and-ci-review.txt`)
- **دستورالعمل ثبت GitHub Secrets:** `docs/release-signing.md` §۲ + خلاصه عملیاتی در `04-signing-and-ci-review.txt` §۷.

## ۷) نتایج بررسی امنیت (۱۲ محور مأموریت — همگی مستقلاً بازخوانی شد)

| محور | نتیجه | شواهد کلیدی |
|---|---|---|
| مهاجرت DB و حفظ داده | ✅ سالم | `Migrations.kt`: 1→2 ستون `assessed` با بازیابی از ردپای جدول `assessments`؛ 2→3 بازسازی profile با انتقال همه مقادیر. بدون `fallbackToDestructiveMigration` (فقط در کامنت سند ذکر شده). تست انتها-به-انتها با DDL دقیق v1 و بازکردن با builder واقعی: ۱→۳ همه داده‌ها سالم |
| جلوگیری از تخریب داده | ✅ سالم | builder فقط `addMigrations(*ALL)`؛ اسکیمای خروجی هر مهاجرت توسط Room validate می‌شود؛ `schemas/{1,2,3}.json` همگی export و commit شده‌اند |
| منطق امتیاز صفر | ✅ سالم | `SkillScore.NOT_YET(0)` + فلگ صریح `assessed`؛ `recordAssessment` با source SELF/PARENT همیشه `assessed=true` (TrainingRepository.kt:265-267)؛ موتور: قاعده 1a با فلگ، 1b با score=0 (AdaptiveEngine.kt:64,74)؛ گزارش والد: «آموخته‌شده» فقط با `assessed && score>=2` |
| موتور تطبیق | ✅ سالم | ترتیب قواعد ایمنی‌محور (درد/خستگی مقدم بر همه)؛ ارتقا فقط با PromotionPolicy (score≥2، دو روز مجزا ≥۷۰٪، تنوع شواهد) — ارتقای تک‌اجرایی ناممکن؛ **باگ هفته** (بازنویسی app_state با snapshot کهنه) رفع شده: خواندن state یک‌بار و bump در همان نوشتن (TrainingRepository.kt:133-147) |
| محتوا و اعتبارسنجی | ✅ سالم | ۹ مورد پرچم‌دار هشدار واقعی دارند (۱۳۰–۲۳۰ نویسه، شامل ممنوعیت خیابان/پارکینگ، نظارت بزرگ‌تر، مسیر پاس خالی)؛ هر ۱۰ بازی soloVariant دارند؛ `ContentValidator` نبود ایمنی/soloVariant را خطا می‌گیرد؛ هر ۴۲ تمرین `environments` دارند؛ گرم‌کردن/سردکردن هر دو محیط |
| فارسی/RTL | ✅ سالم | RTL اجباری در ریشه Activity (`CompositionLocalProvider`)؛ `supportsRtl`؛ اعداد فارسی (`faDigits`)؛ تست Robolectric چیدمان RTL |
| آفلاین | ✅ سالم | **هیچ** کد شبکه‌ای در کل اپ نیست (grep: بدون OkHttp/Retrofit/HttpURLConnection)؛ بدون مجوز INTERNET؛ محتوا از assets |
| مدیریت وضعیت UI | ✅ با ۲ یافته | یافته‌های F-3 و F-4 (بند ۹) — هیچ تخریب داده‌ای؛ autosave بعد از هر گام |
| مجوزها و حریم خصوصی | ✅ سالم | مانیفست **صفر مجوز**؛ `allowBackup=false` + dataExtractionRules؛ حذف کامل داده (training+profile+settings) از ناحیه والد؛ PIN والد هش می‌شود (یافته F-5) |
| مدیریت کلید امضا | ✅ سالم | بند ۶ — ورودی‌های امن، بدون fallback دیباگ، خروجی unsigned بدون انتشار |
| وابستگی‌ها | ✅ با ۱ یافته | AGP 8.7.2 / Kotlin 2.0.21 / Room 2.6.1 / Compose BOM 2024.12.01 — بدون آسیب‌پذیری شناخته‌شده مرتبط؛ یافته F-2 (media3 بلااستفاده) |
| CI workflow | ✅ منطق سالم | SDK صریح مطابق پروژه (بدون بسته منسوخ `tools`)؛ زنجیره validate→build→test→lint→release؛ trigger روی main/audit-fixes/PR — اجرای واقعی: بند ۳ |

## ۸) وضعیت آزمایش دستگاه — **NOT TESTED (آزمایش‌نشده)**

- دستگاه اندروید واقعی در این محیط موجود نیست؛ طبق مأموریت **هیچ سناریویی Pass اعلام نشد** و شبیه‌ساز/Robolectric به‌جای دستگاه معرفی نمی‌شود. هر ۱۵ سناریوی چک‌لیست = **Not Tested**.
- بسته آماده برای مالک: `download/device-test-package/` (هر دو APK + `INSTALL-GUIDE.md` شامل دستور adb، نکته `INSTALL_FAILED_UPDATE_INCOMPATIBLE` برای ارتقا از v1.0.0، جدول ۱۵ سناریو و نام فایل‌های شاهد).
- پس از اجرا: اسکرین‌شات‌ها را در `evidence/device-test/` با نام‌های تعیین‌شده commit کنید تا این بند از NOT TESTED به PASSED تغییر کند.

## ۹) یافته‌های جدید ممیزی (بازبینی مستقل این مأموریت)

هیچ اشکال مسدودکننده‌ای (P0) در کد یافت نشد. یافته‌های جدید:

| ID | شدت | فایل/محل | شرح | شواهد | اصلاح پیشنهادی |
|---|---|---|---|---|---|
| **F-1** | **متوسط** | `domain/model/Content.kt:108-121`؛ `PlanGenerator.kt:84-91,118-142`؛ `games.json` | مدل `GameScenario` فیلد `environments` ندارد؛ فیلتر محیط فقط روی تمرین‌ها اعمال می‌شود و جایگزینی بازی در قاعده SIMPLIFY_APPLIED هم زمینه را چک نمی‌کند. بازی‌های مخصوص زمین (مثل g-w11 با سه ناحیه) به کاربر فقط-خانه نمایش داده می‌شوند. تخفیف‌ها: متن‌های ایمنی همه بازی‌ها خانه-آگاه بازنویسی شده و هر ۱۰ بازی soloVariant دارند؛ اما حرفِ الزام P0-3 («تمرین مخصوص زمین هرگز به‌عنوان خانگی نمایش داده نشود») برای **بازی‌ها** به‌طور ساختاری برقرار نیست | پرس‌وجوی JSON: هر ۱۰ بازی `environments: null` | افزودن `environments` به مدل/JSON/`ContentValidator`/`tools/validate_content.py` و فیلتر مشابه تمرین‌ها (جایگزین homeVariant یا انتخاب بازی دو-محیطه) |
| **F-2** | کم | `gradle/libs.versions.toml` (media3 1.5.1)؛ `app/build.gradle.kts` (dependencies) | `media3-exoplayer` و `media3-ui` وابسته‌اند ولی در کل کد استفاده نشده‌اند (صدا با SoundPool است) — حجم اضافه و سطح حمله بی‌مورد | `rg media3 app/src/main/java/` = خالی | حذف دو وابستگی (یا سند دلیل استفاده آینده) |
| **F-3** | **متوسط (UX، نه داده)** | `ui/session/SessionScreen.kt:226,230` | ازسرگیری جلسه داده‌ها/نتایج را از DB برمی‌گرداند ولی `stepIndex` با `remember` نگه‌داری می‌شود و پایدار نیست → پس از قطع برنامه، کودک از گام ۰ (گرم‌کردن) شروع می‌شود و باید گام‌های انجام‌شده را دوباره ثبت کند. ثبت مجدد همان تمرین نتیجه قبلی را امن بازنویسی می‌کند (`results.removeAll { it.exerciseId == … }`) — تخریب داده نیست، اما ادعای «ادامه از همان مرحله» در چک‌لیست دستگاه (سناریو ۷) فقط تا حد داده درست است، نه موقعیت گام. همچنین `durationMin` در VM ریست می‌شود (حداقل ۱ دقیقه ثبت می‌شود) | کد خط ۲۳۰: `var stepIndex by remember` | ذخیره `stepIndex` در `SessionEntity` (یا محاسبه از نتایج موجود) و شروع از اولین گام ناتمام؛ ذخیره مدت واقعی |
| **F-4** | کم | `navigation/NavGraph.kt:51`؛ `ProfileRepository.kt:34` | `hasProfileBlocking()` با `runBlocking` حین کامپوزیشن؛ I/O واقعی روی executor خود Room انجام می‌شود و کوئری تک‌سطری است (~۱ms) ولی رشته اصلی در انتظار می‌ماند (الگوی StrictMode) | کد | تصمیم مقصد را با اسپلش‌اسکرین async بگیرید یا `runBlocking(Dispatchers.IO)` + پیش‌رندر |
| **F-5** | کم | `data/repo/SettingsRepository.kt:64-67` | PIN والد به‌صورت SHA-256 **بدون salt** ذخیره می‌شود؛ با استخراج فایل DataStore (دستگاه روت) قابل جستجوی فراگیر است. `allowBackup=false` ریسک را کم می‌کند | کد | salt تصادفی + PBKDF2/Argon2، یا اعتبارسنجی با credentially device |
| **F-6** | اطلاعاتی | `app/build.gradle.kts:93,110-115` | Release با `isMinifyEnabled=false` (بدون R8 — APK بزرگ‌تر) و `checkReleaseBuilds=false` (غیرفعال‌سازی lintVital با دلیل مستند حافظه؛ `lintDebug` در CI صریح اجرا می‌شود) | کد | در نسخه‌های بعد R8 + baseline profiles |
| **F-7** | اطلاعاتی | `settings.gradle.kts` | میرورهای Aliyun به‌عنوان fallback (برای محدودیت منطقه‌ای) — نکته زنجیره تأمین فقط؛ فقط وقتی google()/mavenCentral() شکست بخورند استفاده می‌شوند | کد | سند؛ در صورت امکان پین‌کردن checksum وابستگی‌ها |
| **F-8** | اطلاعاتی | `SessionScreen.kt:226`، `ParentScreen.kt` | ViewModelها با `remember {}` ساخته می‌شوند نه `viewModel()` — scope تا مرگ فرایند زنده می‌ماند (نشتی نرم در مقیاس این اپ بی‌ضرر) | کد | مهاجرت به `viewModel(viewModelStoreOwner)` |

## ۱۰) موارد باقی‌مانده (مانع یا شرط پیش از ادغام/انتشار)

1. **تأیید سبز بودن اجرای واقعی GitHub Actions روی `e6c5dda`** — بند ۳ (مانع دسترسی؛ یکی از سه راه داده‌شده).
2. **آزمایش دستگاه واقعی + اسکرین‌شات‌های ۱۵ سناریو** — بند ۸ (بسته آماده است).
3. **ثبت GitHub Secrets امضا** (دستی، طبق `docs/release-signing.md` §۲) و تأیید ظهور آرتیفکت `football-iq-kids-release-signed` با `SIGNED_RELEASE=true`.
4. **پشتیبان‌گیری خارجی کلید Release** (بند ۶ — اقدام مالک؛ فعلاً تک‌نسخه).
5. F-1 (فیلتر محیط بازی‌ها) و F-3 (ادامه از همان گام) — پیشنهاد می‌شود **قبل یا بلافاصله بعد از ادغام** در یک کامیت کوچک دیگر روی `audit-fixes` اصلاح شوند؛ مسدودکننده نیستند چون تخفیف امنیتی فعلی (ایمنی خانه-آگاه + soloVariant) و بازیابی امن داده موجود است.
6. F-2، F-4، F-5، F-6..8 — می‌توانند در نسخه 1.0.2 برطرف شوند.
7. بازبینی مربی فوتبال (الزام PRD) و تنظیم آستانه‌های ارتقا با داده واقعی — قبلاً ثبت شده و همچنان باز است.

## ۱۱) ریسک‌های انتشار

| ریسک | اثر | تخفیف |
|---|---|---|
| تغییر کلید امضا نسبت به v1.0.0 (کلید debug) | نصب به‌روزرسانی روی v1.0.0 با `INSTALL_FAILED_UPDATE_INCOMPATIBLE` رد می‌شود؛ حذف/نصب لازم و داده محلی v1.0.0 حذف می‌شود | در `docs/release-signing.md` §۴ و راهنمای دستگاه ثبت شد؛ سناریو ۱۵ چک‌لیست دقیقاً همین مسیر را می‌آزماید |
| گم‌شدن کلید Release (تک‌نسخه) | هیچ به‌روزرسانی با همان هویت ممکن نیست | پشتیبان‌گیری فوری خارجی (بند ۱۰-۴) |
| انتظار سبز بودن Actions بدون مشاهده | ادغام قبل از تأیید = شکست CI نامکشوف | بند ۳ — تا مشاهده سبز، ادغام نکنید |
| بازی‌های زمین برای کاربر خانه (F-1) | نمایش بازی نیازمند فضا در خانه | ایمنی خانه-آگاه + soloVariant تا اصلاح ساختاری |
| بدون R8 (F-6) | APK بزرگ‌تر (۲۱.۸MB) | برنامه 1.0.2 |

## ۱۲) تصمیم پیشنهادی درباره آمادگی Merge

**پیشنهاد: NOT READY FOR MERGE — آماده مشروط.**

- ✅ شواهد مستقل و کافی برای اصلاحات کد: همه ۹ ایراد P0/P1 ممیزی قبلی در سطح کد بازتأیید شدند (بند ۷)؛ ۷۲/۷۲ تست، Lint ۰ خطا، بیلد موفق، امضای صحیح، Git تمیز از کلید، حریم خصوصی و آفلاین تأییدشده.
- ❌ دو مورد بحرانی بدون شواهد مستقل مانده: **Actions واقعی سبز** (بند ۳) و **آزمایش دستگاه** (بند ۸). طبق معیار موفقیت مأموریت این دو «باقی‌مانده» تلقی می‌شوند و اجازه اعلام Ready را نمی‌دهند.

**مسیر پیشنهادی تا Ready (به ترتیب):**

1. مالک: تب Actions را برای `e6c5dda` ببیند (یا Actions:read بدهد) → شواهد را در `evidence/final-independent-review/` بگذارد.
2. مالک/کاربر گوشی: اجرای بسته `device-test-package` و بارگذاری ۱۵ شاهد در `evidence/device-test/`.
3. مالک: ثبت Secrets + پشتیبان‌گیری کلید.
4. (اختیاری ولی توصیه‌شده) اصلاح F-1 و F-3 در یک کامیت دیگر روی `audit-fixes`.
5. سپس: Merge `audit-fixes` → `main` با merge-commit (بدون force-push) و در نهایت تصمیم انتشار v1.0.1 — **هرگز قبل از مراحل ۱ تا ۳**.

طبق محدودیت‌های مأموریت، تا این لحظه **هیچ Merge، Release یا تغییر تگی انجام نشده است**.
