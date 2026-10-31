# P0-9 — اعتبارسنجی نهایی: امنیت والد، CI و آمادگی PR

تاریخ: ۲۰۲۶-۱۰-۳۱ (UTC) · مخزن: `aresmaeily2/SUCCER-COOCH` · شاخه: `audit-fixes`
SHA مبنا مأموریت: `df7793e` · SHA نهایی کد پس از اصلاحات: **`a74f7e7`** (+کامیت‌های مستندات `b6d325f` و گزارش)

> رویداد مهم میانه مأموریت: مالک ۵ کامیت CI به شاخه پوش کرد (`df7793e..8014734`) — Actions:read داده شد، لایه‌به‌لایه CI اصلاح شد و run #15 اولین اجرای کاملاً سبز تاریخ مخزن ثبت شد. کامیت‌های محلی P0-9 روی آن rebase شدند و **همه آزمون‌ها/بیلدها روی درخت نهایی تکرار شدند** (بخش ۶).

---

## ۱. خلاصه اجرایی

- بازبینی مستقل خط‌به‌خط کد P0-8 انجام شد (۱۰ بند مأموریت، ارجاع فایل/خط در `evidence/p0-9/02-code-review.md`). **یک نقص P1** یافت و رفع شد: قفل ۳۰ ثانیه‌ای PIN فقط به ساعت دیواری وابسته بود و با جلو کشیدن ساعت دستگاه دور زده می‌شد. اکنون قفل فقط با انقضای **هر دو** شاهد (ساعت دیواری + ساعت مونوتونیک boot) باز می‌شود. یک نقص P3 (پیام ردشدن عملیات حساس رندر نمی‌شد) و یک P3 (.gitignore) نیز رفع شدند.
- کل مجموعه آزمون روی درخت نهایی: **۱۲۰/۱۲۰ موفق، ۰ skipped/ignored** (+۴ تست جدید P0-9؛ شامل ۲۹ تست والد/PIN و ۲ تست مهاجرت DB). Lint: **۰ خطا / ۵۸ هشدار** (هم‌سطح خط پایه). Debug و Release امضاشده هر دو ساخته شدند؛ گواهی release دقیقاً با keystore و با گواهی ثبت‌شده در P0-8 مطابق است.
- GitHub Actions برای SHA نهایی از این سندباکس: **NOT VERIFIED** — توکن Fine-grained فعلی `Actions:read` ندارد (403 روی ۳ endpoint). طبق amendment خودِ مالک، دسترسی قبلاً داده شده بود و run #15 (`22dcbe9`) سبز ثبت شده؛ توکن فعلی یا چرخش خورده یا گرنتش از دست رفته → راهنمای اعطای مجدد در بخش ۴.
- **یافته کلیدی برای مالک:** برخلاف تصویر ثبت‌شده در amendment P0-6 («کلید اصلی بازیابی‌ناپذیر»)، keystore انتشار **سالم موجود است** (`/home/z/my-project/download/release-signing/football-iq-release.keystore`) و پشتیبان base64 آن دقیقاً به همان keystore decode می‌شود (SHA-256 برابر: `b9efe45f…`). Secret نامعتبر CI (`RELEASE_KEYSTORE_BASE64`) می‌تواند از همین فایل بازثبت شود — مانع انتشار امضادار رفع‌شدنی است.
- آزمون دستگاه واقعی: ۱۲ سناریو آماده شد (`download/device-test-package/` + `P0-9-NOTE.md`) اما در سندباکس قابل اجرا نبود → **همه NOT TESTED**. هیچ PASS فرضی ثبت نشده است.
- تصمیم نهایی: **READY FOR PR** (شرطی — بخش ۹). Merge/Release انجام نشد.

## ۲. بازبینی امنیتی PIN (ارجاع فایل و خط)

سند کامل: [`evidence/p0-9/02-code-review.md`](p0-9/02-code-review.md) — هر ۱۰ بند با مسیر فایل، شماره خط و تست معادل. چکیده:

| # | بررسی | نتیجه | شواهد کلیدی |
| --- | --- | --- | --- |
| 1 | PIN در همه مسیرهای واقعی اجباری | ✅ | تنها ورود: `NavGraph.kt:143-150` از `ProgressScreen:170`؛ گیت: `ParentScreen.kt:71,116-119,121-142` |
| 2 | بدون مسیر جایگزین (callback/nav/back/state) | ✅ | Manifest فقط LAUNCHER (`AndroidManifest.xml:21-27`)؛ `allowBackup=false` (`:8`)؛ VM با `remember` (`ParentScreen.kt:302`)؛ ریست کامل در `load()` (`:116-119`) |
| 3 | عملیات حساس در VM مستقل از UI | ✅ | `guardedSensitiveOp` (`ParentScreen.kt:214-223`) جلوی ۵ عملیات |
| 4 | گزارش پیش از احراز بارگذاری نمی‌شود | ✅ | `loadReport()` فقط از `unlock()` (`:224-236`)؛ state اولیه `report=null` (`:272-276`) |
| 5 | قفل با kill/restart/بازسازی VM دور زده نمی‌شود | ✅ | پایدار در DataStore (`SettingsRepository.kt:88-91,181-190`) |
| 6 | مقاومت در برابر تغییر ساعت | ⚠️→✅ **اصلاح شد (P1)** | قبلاً فقط ساعت دیواری (`df7793e` خط ۱۴۰-۱۴۴)؛ اکنون dual-clock `max(wall, boot)` (`SettingsRepository.kt:168-178`) + ۴ تست جدید |
| 7 | خروج/ورود مجدد = احراز از ابتدا | ✅ | `lock()` روی بازگشت داشبورد (`ParentScreen.kt:455-459`)؛ dispose VM |
| 8 | مهاجرت PIN قدیمی امن/تکرارپذیر/بدون داده‌ازدست‌رفته | ✅ | ارتقا فقط پس از verify (`SettingsRepository.kt:124-127,166-172`)؛ fallback رکوردهای بدون مُهر boot (`:176-177`) |
| 9 | بدون افشای PIN/Salt در Logcat/گزارش/فایل موقت/تست | ✅ | بدون `Log.`/`println` در کل src؛ `PasswordVisualTransformation` همه فیلدها؛ خروجی XML تست‌ها بازبینی شد |
| 10 | بدون مسیر بازیابی/تغییر PIN بدون احراز | ✅ | `setupPin` فقط در `PIN_SETUP`؛ `clearParentPin` بدون فراخوان در main؛ بدون UI «فراموشی PIN» (`ParentScreen.kt:398-401`) |

یافته‌ها: F-P0-9-1 (P1، رفع شد — `627303a`)، F-P0-9-2 (P3، رفع شد — `e1a4c16`)، F-P0-9-4 (P3، رفع شد — `b6d325f`)، F-P0-9-3 (P2 باز: سیاست PIN ضعیف — بخش ۸).

## ۳. سناریوهای آزمون دستگاه واقعی

محیط سندباکس دستگاه اندرویدی ندارد؛ APKهای ساخته‌شده + راهنمای ۱۲ سناریو در `download/device-test-package/` (`FootballIQKids-v1.0.1-p0-9-debug.apk` و `FootballIQKids-v1.0.1-p0-9-release-signed.apk` + `P0-9-NOTE.md`). مشخصات: versionName 1.0.1 / versionCode 2.

| # | سناریو | نتیجه مورد انتظار | مدل/اندروید/زمان | وضعیت |
| --- | --- | --- | --- | --- |
| 1 | نصب تازه + راه‌اندازی PIN جدید | گیت ریاضی → ساخت PIN ۴-۶ رقم + تأیید؛ بدون پیش‌فرض | — | **NOT TESTED** |
| 2 | رد تأیید نامطابق هنگام راه‌اندازی | خطا؛ هیچ PIN ذخیره نشود؛ داشبورد باز نشود | — | **NOT TESTED** |
| 3 | ورود با PIN صحیح | داشبورد والد و گزارش | — | **NOT TESTED** |
| 4 | ورود با PIN اشتباه | خطا + شمارش تلاش | — | **NOT TESTED** |
| 5 | سه تلاش ناموفق | قفل با شمارش معکوس ۳۰ ثانیه؛ ورودی غیرفعال | — | **NOT TESTED** |
| 6 | بستن اجباری در زمان قفل + بازکردن | شروع از گیت ریاضی؛ قفل ذخیره‌شده ادامه یابد | — | **NOT TESTED** |
| 7 | تغییر صفحه و بازگشت به ParentScreen | دوباره گیت ریاضی + PIN | — | **NOT TESTED** |
| 8 | خروج از بخش والد و ورود مجدد | احراز کامل از ابتدا | — | **NOT TESTED** |
| 9 | restart دستگاه | بخش والد قفل؛ قفل زمانی باقی | — | **NOT TESTED** |
| 10 | عدم دسترسی به گزارش/عملیات حساس قبل از احراز | رد با پیام «فقط پس از احراز هویت والد» | — | **NOT TESTED** |
| 11 | مهاجرت از داده‌های نسخه قبلی | ورود با PIN قدیمی؛ ارتقای رکورد؛ داده سالم | — | **NOT TESTED** |
| 12 | **جدید P0-9:** جلو کشیدن ساعت دستگاه هنگام قفل | قفل باقی بماند؛ PIN صحیح هم رد شود | — | **NOT TESTED** |

سناریوهای ۵، ۶، ۹ و ۱۲ در سطح ViewModel/UI با Robolectric شبیه‌سازی و پاس شده‌اند (تست‌های `ParentAuthFlowTest`/`ParentGateUiTest`)، اما این جانشین اجرای واقعی روی دستگاه نیست و به همین عنوان ثبت نشده است.

## ۴. وضعیت واقعی GitHub Actions

**NOT VERIFIED برای SHA نهایی.** پروب روی SHA `a74f7e7a8df2…` اجرا شد (`evidence/p0-9/02-actions-api-probe.txt`):

| endpoint | نتیجه |
| --- | --- |
| `GET /user` | 200 (login `aresmaeily2`، بدون X-OAuth-Scopes → Fine-grained PAT) |
| `GET /repos/…/actions/runs?head_sha=<SHA نهایی>` | **403** — `Resource not accessible by personal access token` |
| `GET /repos/…/commits/<SHA>/check-runs` | **403** — همان علت |
| `GET /repos/…/commits/<SHA>/status` | **403** — همان علت |

- **علت:** توکن Fine-grained فعلی (فایل `upload/succer token.txt`، یک توکن، بررسی شد) مجوز `Actions: Read` ندارد. طبق amendment مالک (`8014734`) این مجوز قبلاً داده شده بود و تاریخچه واقعی CI ثبت شد (۱۱ run اول در راه‌اندازی SDK شکست؛ run #12-#14 عیب‌یابی؛ **run #15 = id 41121362796 روی `22dcbe9` اولین اجرای کاملاً سبز**: toolchain، پکیج‌ها، content VALID، assembleDebug، ۱۱۶/۱۱۶ تست، lint ۰ خطا). توکن فعلی به‌هرحال دیگر این مجوز را ندارد (چرخش/انقضا) و هیچ CI موفقی برای SHA نهایی فرض نشد.
- پوش `a74f7e7` یک اجرای جدید workflow `android-build.yml` روی همان SHA trigger کرده که در تب Actions برای مالک قابل مشاهده است؛ از این سندباکس قابل خواندن نیست.
- **راهنمای اعطای مجدد برای مالک:** GitHub → Settings → Developer settings → Fine-grained personal access tokens → توکن مورد استفادهٔ این پروژه → Repository access: `SUCCER-COOCH` → Permissions → Repository permissions → **Actions: Read-only** → Update token. (بدون نیاز به مجوز نوشتن.) پس از آن، پروب `scripts/gh_p0_9_probe.py` نتیجه واقعی SHA نهایی را ثبت می‌کند.

## ۵. وضعیت کلید انتشار و Secrets

شواهد: `evidence/p0-9/06-keystore-and-secrets-audit.txt` و `03-apk-signing-verification.txt`.

- **کلید انتشار بیرون Git:** `/home/z/my-project/download/release-signing/football-iq-release.keystore` (RSA-2048، PKCS12، alias `football-iq-release`، اعتبار ۲۰۲۶-۱۰-۳۰ تا ۲۰۵۴-۰۳-۱۷).
- **تاریخچه Git پاک است:** هیچ `*.keystore`/`*.jks`/`signing.properties` هرگز کامیت نشده (اسکن `git log --all --diff-filter=A` و `git grep` روی همه کامیت‌ها برای `github_pat`، `BEGIN PRIVATE KEY`، انتساب رمز: هیچ). `.gitignore` اکنون `*.keystore`/`*.jks` را هم پوشش می‌دهد (`b6d325f`).
- **پشتیبان قابل بازیابی: بله** — `keystore-base64.txt` دقیقاً به همان keystore decode می‌شود (SHA-256 decode = اصل = `b9efe45fa47670f0edbacc1e7d326987997475fc38ec599b4b05b4e884aa1f5d`). **این، یافته amendment P0-6 («کلید بازیابی‌ناپذیر») را نقض و آن را برطرف می‌کند.** توصیه: مالک یک نسخه دوم آفلاین (رمزدار، خارج از همین سندباکس) نگه دارد.
- **Secretهای CI (بدون نمایش مقدار):** workflow به `RELEASE_KEYSTORE_BASE64`، `RELEASE_STORE_PASSWORD`، `RELEASE_KEY_ALIAS`، `RELEASE_KEY_PASSWORD` نیاز دارد (`.github/workflows/android-build.yml:72-78`). طبق amendment مالک، `RELEASE_KEYSTORE_BASE64` ثبت‌شده روی GitHub **نامعتبر** است (run #13)؛ نگهبان جدید workflow (`b5d803e`) در این حالت سبز + UNSIGNED + خطای بلند می‌دهد. **اقدام مالک:** بازثبت Secret از محتوای `keystore-base64.txt` (فایل محلی؛ هرگز در Git/گزارش قرار نمی‌گیرد) + `RELEASE_STORE_PASSWORD`/`RELEASE_KEY_PASSWORD` از `keystore-password.txt` + alias `football-iq-release`.
- **APK نهایی:** `app-release.apk` — ۱۲٬۲۹۳٬۶۳۹ بایت — SHA-256 `eaaeebca6c6a028110f98f6fb2b5b0d0dd07fca71e7b014c3340d4fb6c426675` — امضای v2 معتبر — گواهی `CN=Football IQ Kids, OU=Family, O=Aresmaeily, C=IR` — SHA-256 گواهی `b32fff31…` **دقیقاً برابر گواهی ثبت‌شده در P0-8** و برابر fingerprint keystore. (توجه صادقانه: SHA-256 فایل release نسبت به P0-8 تغییر کرده چون تغییرات build.gradle.kts مالک اکنون جزء بیلد است؛ گواهی امضا همان است. گواهی debug بین سندباکس‌ها متفاوت است — طبیعی و بدون اثر انتشار.)
- مانع انتشار از سمت کلید: **وجند ندارد** (پشتیبان قابل بازیابی موجود است). مانع باقی‌مانده انتشار امضادار در CI فقط بازثبت Secret نامعتبر است.

## ۶. خروجی تست‌ها، Lint و Build (درخت نهایی پس از rebase)

شواهد خام: `evidence/p0-9/05-tests-and-builds.txt` + XMLهای JUnit در `evidence/p0-9/test-results-xml/` (۱۸ فایل). همه با exit code 0.

| آزمون | نتیجه |
| --- | --- |
| Unit + Integration + Compose UI (`testDebugUnitTest`) | **۱۲۰/۱۲۰ موفق، ۰ شکست، ۰ خطا، ۰ skipped/ignored** — ۱۸ کلاس (شامل DatabaseMigrationTest: ۲ مهاجرت؛ ParentAuthFlowTest: ۱۳؛ ParentGateUiTest: ۶؛ SettingsPinSecurityTest: ۱۰) |
| Parent access regression | ۲۹ تست والد/PIN سبز (مسیر واقعی ViewModel + Compose UI + Repository) |
| Lint (`lintDebug`) | ۰ خطا، ۵۸ هشدار، ۰ اطلاعاتی جدید (هم‌سطح خط پایه P0-7) |
| Type/Compile checks | `compileDebugKotlin`/KSP ضمنی همه taskها — موفق |
| Debug Build (`assembleDebug`) | موفق — `app-debug.apk` ۱۸٬۵۴۷٬۱۴۸ بایت — SHA-256 `c49c41da…858f140` |
| Release Build (`assembleRelease`, امضاشده) | موفق — جزئیات در بخش ۵. (اولین تلاش در سندباکس OOM شد؛ با `--no-daemon` موفق — ثبت صادقانه در شواهد) |
| Database migration tests | ۲/۲ سبز (`DatabaseMigrationTest`، Room v1→v3) |
| androidTest (`AppSmokeTest`) | **NOT RUN** — نیازمند دستگاه/امولاتور واقعی؛ در سندباکس موجود نیست |

## ۷. وضعیت Git و SHA نهایی

- شاخه: `audit-fixes` — **۲۶ کامیت جلوتر از main، ۰ عقب‌تر** (merge_base = `6d8c3b8` = v1.0.0).
- `git status --porcelain`: خالی (تمیز). Local HEAD = `origin/audit-fixes` (پوش موفق).
- `main` و تگ `v1.0.0`: هر دو `6d8c3b8` — **دست‌نخورده** (بازتأیید پس از push).
- هیچ Merge، تگ یا Release انجام نشد.
- زنجیره کامیت‌های این مأموریت: `627303a` (رفع P1 قفل/ساعت) → `e1a4c16` (رفع P3 پیام) → `04944cd` (شواهد بازبینی/تست/امضا/keystore) → rebase روی `8014734` → `a74f7e7` (ثبت نهایی rebase، SHA نهایی کد) → `b6d325f` (gitignore P3) → کامیت گزارش (SHA نهایی — در پیام پایانی اعلام می‌شود).
- یادداشت شفاف: سه کامیت اول `04944cd`/`627303a`/`e1a4c16` پس از rebase SHAهای جدیدی گرفتند؛ ارجاع‌های این گزارش به SHAهای پس از rebase است.

## ۸. یافته‌های باز (P0/P1/P2/P3)

| شناسه | شدت | شرح | اقدام لازم | مالک/زمان |
| --- | --- | --- | --- | --- |
| OPEN-1 | **P0 (فرایندی، غیرکدی)** | وضعیت CI برای SHA نهایی NOT VERIFIED (403 — توکن `Actions:read` ندارد) | اعطای Actions:read به توکن (بخش ۴) و بازبینی run پوش `a74f7e7` در تب Actions | مالک — پیش از Merge |
| OPEN-2 | **P1 (فرایندی، غیرکدی)** | Secret نامعتبر `RELEASE_KEYSTORE_BASE64` روی GitHub → CI فقط APK امضانشده می‌دهد | بازثبت Secret از `keystore-base64.txt` (بخش ۵)؛ سپس run CI باید `app-release.apk` امضاشده با گواهی `b32fff31…` بدهد | مالک — پیش از Release |
| OPEN-3 | P2 | سیاهه PIN ضعیف (1111/1234/0000…) در راه‌اندازی پذیرفته می‌شود؛ تخفیف‌ها: گیت ریاضی + قفل ۳تلاش/۳۰ثانیه + PBKDF2 نمکی | افزودن سیاهه PINهای رایج در نسخه بعد | نسخه بعد |
| OPEN-4 | P2 | ۱۲ سناریوی آزمون دستگاه واقعی NOT TESTED (بخش ۳) | اجرای بسته `device-test-package` روی دستگاه و برگرداندن جدول | مالک |
| OPEN-5 | P2 | `AppSmokeTest` (androidTest) روی دستگاه واقعی اجرا نشده | اجرا هنگام آزمون دستگاه (سناریوهای OPEN-4) | مالک |
| OPEN-6 | P3 | هشدارهای lint (۵۸) — همگی از نوع deprecated API و بدون خطا | پاک‌سازی تدریجی | نسخه بعد |
| OPEN-7 | P3 | گواهی debug بین سندباکس‌ها متفاوت است (طبیعی)؛ فقط APK release مرجع است | — | — |

هیچ یافته امنیتی P0/P1 در کد باقی نمانده است.

## ۹. تصمیم صریح: READY FOR PR یا NOT READY

**READY FOR PR (شرطی).**

- تمام پیش‌شرط‌های قابل‌کنترل در این محیط سبز است: ۱۲۰/۱۲۰ تست، Lint ۰ خطا، هر دو بیلد، امضای معتبر و منطبق با keystore، تاریخچه پاک از Secret، main/v1.0.0 دست‌نخورده، درخت تمیز، local=remote.
- عنوان/متن/چک‌لیست کامل PR آماده است: [`evidence/p0-9/07-pr-preparedness.md`](p0-9/07-pr-preparedness.md). طبق مصوبه P0-7، **PR توسط مالک باز می‌شود** (توکن فعلی مجوز ایجاد PR ندارد و بدون CI تأییدشده PR ساخته نمی‌شود).
- **Merge مسدود می‌ماند** تا: (۱) مالک اجرای سبز workflow را برای SHA نهایی در تب Actions ببیند یا Actions:read را اعطا کند تا ثبت شود (OPEN-1)، (۲) نتیجه آزمون‌های دستگاه (OPEN-4) ثبت شود، (۳) تأیید صریح مالک.
- هیچ Merge/Release/تگ‌گذاری انجام نشده و انجام نخواهد شد بدون تأیید صریح مالک.
