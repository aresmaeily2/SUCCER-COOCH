# P0-10 — ایجاد PR کنترل‌شده و تکمیل موانع Release

تاریخ: ۲۰۲۶-۱۰-۳۱ (UTC) · مخزن: `aresmaeily2/SUCCER-COOCH` · شاخه: `audit-fixes`
SHA مبنا مأموریت: `e03bcf3` · SHA نهایی کد پس از تکمیل P0-10: **`d53148d`** (+ کامیت این گزارش = SHA نهایی شاخه که در پیام پایانی ثبت می‌شود و به‌عنوان head جدید PR #1 شناخته می‌شود)

---

## ۱. خلاصه اجرایی

- وضعیت Git سالم است: fetch کامل انجام شد؛ `audit-fixes` محلی = remote؛ **مالک بعد از P0-9 هیچ کامیت جدیدی نفرستاده** (واگرایی 0/0؛ ۵ کامیت CI مالک `5606406..8014734` قبلاً — بین P0-8 و P0-9 — آمده و در PR هست). main و تگ `v1.0.0` هر دو روی `6d8c3b8` دست‌نخورده‌اند.
- **PR #1 ایجاد شد**: https://github.com/aresmaeily2/SUCCER-COOCH/pull/1 — از `audit-fixes` به `main`، open، **بدون Merge** (تأیید API: `merged: False`). توکن فعلی برخلاف P0-9 مجوز `pull_requests:write` دارد.
- بازبینی dual-clock در برابر ۶ سناریوی مأموریت انجام شد؛ رفتار پس از Restart **صریح، مستند و تست‌شده** شد: KDoc بازنویسی شد و ۳ تست جدید اضافه گردید (کامیت `d53148d`). هیچ فرضی درباره پایداری `elapsedRealtime` پس از Restart وجود ندارد — این قید مأموریت در کد، تست و مستندات رعایت شد.
- کل مجموعه آزمون روی درخت نهایی: **۱۲۳/۱۲۳ موفق، ۰ skipped/ignored** (۱۸ کلاس؛ +۳ تست P0-10). Lint: **۰ خطا / ۵۸ هشدار** (هم‌سطح خط پایه). Debug و Release امضاشده ساخته شدند؛ گواهی release دقیقاً با keystore انتشار (خارج از Git) منطبق است (`b32fff31…`).
- GitHub Actions و Secrets از این سندباکس همچنان **NOT VERIFIED** است (403 روی همه endpointها برای SHAهای `e03bcf3` و `d53148d`).
- تصمیم نهایی: **READY FOR REVIEW** — Merge همچنان مسدود است تا موانع بخش ۸ برطرف و تأیید صریح مالک اعلام شود.

## ۲. وضعیت Git و SHA نهایی

| بررسی | نتیجه |
| --- | --- |
| Fetch کامل (`--prune --tags`) | انجام شد؛ هیچ چیز جدید نیامد |
| HEAD محلی = `origin/audit-fixes` | ✅ `d53148d` (پس از کامیت گزارش دوباره برابر می‌شود) |
| تغییرات مالک پس از P0-9 | **هیچ** — آخرین کامیت مالک `8014734` است که قبل از کامیت‌های P0-9 آمده و در PR هست |
| درخت کاری clean | ✅ `git status --porcelain` خالی |
| مقایسه API `main...audit-fixes` | ✅ ahead_by 33، behind_by 0، merge_base `6d8c3b8`، ۱۴۹ فایل |
| main و `v1.0.0` | ✅ هر دو `6d8c3b8` — دست‌نخورده |
| Merge / Release / جابه‌جایی تگ | ❌ هیچ‌کدام انجام نشد |

- اسکن محرمانگی کل PR (۱۴۹ فایل + کل تاریخچه): **پاک** — هیچ keystore/jks/pem/p12، هیچ Base64 حساس (تنها تطبیق: آیکون PNG ۴×۴ داخل گزارش HTML lint)، هیچ token/credential/پسوردی. هیچ fragment از `keystore-base64.txt` در هیچ فایل PR نیست (`evidence/p0-10/01-secret-scan.txt`).
- زنجیره کامیت‌های این مأموریت: `d53148d` (تست/مستندسازی dual-clock) → کامیت گزارش (head جدید PR).

## ۳. بازبینی امنیتی dual-clock (بخش ۲ مأموریت)

پیاده‌سازی: `SettingsRepository.lockoutRemainingMs` (`app/src/main/java/com/footballiq/kids/data/repo/SettingsRepository.kt:159-197`) — پنجره فقط زمانی منقضی می‌شود که **هر دو شاهد** گذشته باشند: `wallRemaining = 30_000 − (now − lastFailedPinAt)` و `bootRemaining = 30_000 − (bootNow − lastFailedPinAtBoot)`؛ پاسخ `maxOf(دو شاهد).coerceAtLeast(0)`. رکوردهای بدون مُهر boot (نسخه‌های قدیمی) فقط با ساعت دیواری — مهاجرت امن و تکرارپذیر (تست `failure record without a boot witness…`).

| # | سناریوی مأموریت | رفتار کد | نتیجه | شواهد/تست |
| --- | --- | --- | --- | --- |
| 1 | تغییر ساعت به جلو | wall منقضی می‌شود ولی شاهد boot (مونوتونیک، بی‌اثر از ساعت دیواری) قفل را نگه می‌دارد؛ حتی PIN صحیح رد می‌شود | ✅ امن | تست P0-9 (`changing the device clock forward…`) + مسیر واقعی (`wall-clock tampering cannot bypass the real-path lockout…`) |
| 2 | تغییر ساعت به عقب | `now − lastFailedPinAt` منفی → پنجره دیواری از نو کامل می‌شود (قفل طولانی‌تر)؛ boot هم ادامه دارد | ✅ امن | **تست جدید P0-10** (`moving the device clock backward…`) |
| 3 | Restart دستگاه در زمان قفل | `elapsedRealtime` صفر می‌شود (هیچ‌جا پایداری آن فرض نمی‌شود)؛ شاهد قدیمی با uptime جدید مقایسه می‌شود → قفل باقی می‌ماند و می‌تواند **بیشتر از ۳۰ ثانیه** طول بکشد (تا `uptime جدید ≥ uptime لحظه خطا + ۳۰s`) — fail-closed عمدی | ✅ امن + **مستند و تست‌شده** | KDoc جدید (`SettingsRepository.kt:168-178`)؛ تست P0-9 (`rebooting the device…`) + **تست‌های جدید P0-10** (انقضای دقیق پس از ریبوت) |
| 4 | Force Stop و اجرای مجدد | force-stop ریبوت نیست: `elapsedRealtime` ادامه می‌یابد → قفل سر وقت خودش (۳۰ ثانیه) باز می‌شود | ✅ امن | تست مسیر واقعی (`force kill simulation…` در `ParentAuthFlowTest:269-282`) |
| 5 | خاموش و روشن کردن دستگاه | همان ریبوت (سناریو ۳) — fail-closed | ✅ امن | همان شواهد سناریو ۳ + چک‌لیست دستگاه سناریو ۹ |
| 6 | تغییر ساعت پس از Restart | ترکیب ۱+۳: wall منقضی ولی شاهد boot کهنه (uptime جدید < uptime خطا) قفل را نگه می‌دارد | ✅ امن | **تست جدید P0-10** (`reboot followed by moving the clock forward…`) |
| 7 | PIN صحیح/اشتباه در زمان قفل | `checkParentPin` **قبل از** verify بررسی قفل می‌کند (`SettingsRepository.kt:135-136`) → هر دو رد؛ شمارنده آسیب نمی‌بیند | ✅ امن | تست P0-9 مسیر واقعی + `three wrong attempts lock verification…` (خط ۹۲-۹۵) |

**یافته‌ها:**

| شناسه | شدت | شرح | وضعیت |
| --- | --- | --- | --- |
| F-P0-10-1 | P2 (قابلیت‌دسترسی، نه امنیت) | پس از یک ریبوت واقعی، قفل می‌تواند به‌جای ۳۰ ثانیه تا «uptime قبلی دستگاه + ۳۰ ثانیه» طول بکشد (مثلاً ساعت‌ها/روزها روی دستگاه‌های با uptime طولانی). این رفتار عمدی و fail-closed است و دقیقاً برای بستن زنجیره «ریبوت + جلو کشیدن ساعت» لازم است؛ اما قبلاً صریح مستند نشده بود | **مستند و تست شد** (`d53148d`): KDoc + تست انقضای دقیق + سناریو ۹ چک‌لیست دستگاه. تصمیم درباره یک راهکار ملایم‌تر (مثلاً BOOT_COUNT — که امنیت را کم می‌کند) به مالک موکول شد؛ توصیه: حفظ وضع موجود |
| F-P0-10-2 | P3 (شکاف تست) | سناریوهای «ساعت به عقب»، «ریبوت + جلو کشیدن ساعت» و «نقطه انقضای دقیق پس از ریبوت» تست صریح نداشتند | **رفع شد در `d53148d`** — ۳ تست جدید، هر سه سبز |
| F-P0-10-3 | P3 (مشاهده cosmetic) | شمارنده قفل در UI بر حسب «ثانیه» است؛ پس از ریبوت با پسوند طولانی عدد بزرگی نشان می‌دهد (مثلاً «۱۷۲٬۸۰۰ ثانیه»). عملکرد درست است؛ فقط نمایش | ثبت شد؛ تغییری داده نشد (پرهیز از تغییر غیرضروری) — برای نسخه بعد |

هیچ یافته امنیتی P0/P1 جدیدی در کد وجود ندارد.

## ۴. وضعیت واقعی GitHub Actions

**NOT VERIFIED برای هر دو SHA دقیق `e03bcf3` و `d53148d`.** شواهد: `evidence/p0-10/02-actions-api-probe.txt`.

| endpoint | نتیجه |
| --- | --- |
| `GET /user` | 200 — login `aresmaeily2`، بدون X-OAuth-Scopes (Fine-grained PAT) |
| `GET /repos/…/actions/runs?head_sha=e03bcf3…` | **403** `Resource not accessible by personal access token` |
| `GET /repos/…/actions/runs?head_sha=d53148d…` | **403** — همان |
| `GET /repos/…/commits/<SHA>/check-runs` (هر دو SHA) | **403** — همان |
| `GET /repos/…/commits/<SHA>/status` (هر دو SHA) | **403** — همان |
| `GET /repos/…/actions/secrets` | **403** — حتی نام Secretها خواندنی نیست (`03-secrets-and-pr-probe.txt`) |

- چون دسترسی نیست، هیچ اجرای جدیدی پس از `e03bcf3` از اینجا قابل ثبت نیست — و مطابق قاعده مأموریت، **هیچ CI موفقی فرض نشده** و «اجرای سبز روی SHA دیگر» جانشین تأیید SHA نهایی نمی‌شود.
- پوش‌های این مأموریت (`d53148d` و کامیت گزارش) روی trigger شاخه‌ای `android-build.yml` اجرای جدیدی در تب Actions می‌سازند که برای مالک مستقیماً قابل مشاهده است.
- **راهنمای مالک برای رفع دائمی (همان P0-9):** GitHub → Settings → Developer settings → Fine-grained personal access tokens → توکن این پروژه → Repository permissions → **Actions: Read-only** → Update. سپس `python3 scripts/gh_p0_10_probe.py` وضعیت واقعی SHA نهایی را ثبت می‌کند.

## ۵. وضعیت Secret امضای Release

- **خواندن وضعیت از API: NOT VERIFIED (403)** — حتی فهرست نام Secretها.
- بر اساس آخرین داده موثق (amendment خود مالک `8014734`، run #13): `RELEASE_KEYSTORE_BASE64` ثبت‌شده روی GitHub **نامعتبر** است. نگهبان workflow (`b5d803e`) در این حالت run را سبز اما APK را **امضانشده** می‌دهد و خطای بلند چاپ می‌کند — یعنی تا اصلاح، CI نمی‌تواند APK انتشار امضاشده بدهد.
- **دستورالعمل دقیق اصلاح (بدون نمایش هیچ مقدار در اینجا):**
  1. GitHub → مخزن → Settings → Secrets and variables → Actions → New repository secret.
  2. `RELEASE_KEYSTORE_BASE64` = محتوای کامل فایل محلی `download/release-signing/keystore-base64.txt` (این فایل هرگز به Git/گزارش داده نمی‌شود؛ صحت آن قبلاً تأیید شده — decode دقیقاً به keystore اصلی می‌رسد).
  3. `RELEASE_STORE_PASSWORD` = محتوای `keystore-password.txt`.
  4. `RELEASE_KEY_ALIAS` = `football-iq-release`.
  5. `RELEASE_KEY_PASSWORD` = همان `keystore-password.txt`.
  6. Re-run workflow → در لاگ باید `app-release.apk` امضاشده با گواهی `b32fff31…` ساخته شود (نگهبان workflow خودش صحت را چاپ می‌کند).
- کلید انتشار بیرون Git سالم است (`football-iq-release.keystore`، RSA-2048، اعتبار تا ۲۰۵۴) و پشتیبان Base64 آن دقیقاً همان keystore است — مانع از دست رفتن کلید وجود ندارد (صحت‌سنجی P0-9؛ بدون تغییر در این مأموریت).

## ۶. PR ایجادشده (بخش ۴ مأموریت)

| مورد | مقدار |
| --- | --- |
| شماره / لینک | **PR #1** — https://github.com/aresmaeily2/SUCCER-COOCH/pull/1 |
| جهت | `audit-fixes` → `main` |
| head/base در لحظه ایجاد | `d53148d` ← `6d8c3b8` |
| وضعیت | open، not draft، **merged: False** (تأیید API — `07-pr-state-readback.txt`) |
| حجم | ۳۳ کامیت، ۱۴۹ فایل |
| عنوان | Security & integrity hardening for the parent area (P0-6 → P0-10) — real PIN authentication, clock-tamper-proof lockout, explicit restart behaviour, signed-release pipeline |
| محتوا | خلاصه P0-6 تا P0-10، نتایج تست/بیلد/امضا، محدودیت‌های صادقانه (CI/Secret/دستگاه)، چک‌لیست بازبینی — متن کامل: `scripts/p0_10_pr_body.md` و داخل خود PR |
| Merge | **انجام نشد** — Merge فقط با تأیید صریح مالک |

پیش‌شرط مأموریت («در صورت پاک بودن تغییرات و نبودن Secret») برقرار بود: اسکن محرمانگی PR پاک است (بخش ۲) و هیچ Secret/کلیدی در PR نیست. وضعیت نامعتبر بودن مقدار Secret در CI مانع ایجاد PR نیست (خروجی CI است که امضا نمی‌گیرد) و صادقانه در متن PR آمده است.

## ۷. آزمون‌ها، Lint و بیلدها (درخت نهایی `d53148d`)

شواهد: `evidence/p0-10/08-tests-summary.txt` و `04-builds.txt` و `05-apk-signing-verification.txt`.

| آزمون | نتیجه |
| --- | --- |
| Unit + Integration + Compose UI (`testDebugUnitTest`) | **۱۲۳/۱۲۳ موفق، ۰ شکست، ۰ خطا، ۰ skipped/ignored** — ۱۸ کلاس |
| تست‌های والد/PIN | ۳۲ سبز (ParentAuthFlowTest 13، ParentGateUiTest 6، SettingsPinSecurityTest 13) — شامل ۳ تست جدید P0-10 |
| مهاجرت DB | ۲/۲ سبز (`DatabaseMigrationTest`، v1→v3) |
| Lint (`lintDebug`) | ۰ خطا / ۵۸ هشدار (هم‌سطح خط پایه) — skipped: هیچ |
| Type/Compile | ضمنی در همه taskها (`compileDebugKotlin`/KSP) — موفق |
| Debug Build | ✅ `app-debug.apk` — ۱۸٬۶۷۵٬۴۸۷ بایت — SHA-256 `d7dc20c5a4198ec5398b1443082c78ff97a9d2950639171bcc18487d84d7eff1` |
| Release Build (امضاشده) | ✅ `app-release.apk` — ۱۲٬۲۹۳٬۶۳۹ بایت — SHA-256 `e8d8cb2b56a8aaaef9b1c123040aff9b97af2f24809469870e465680e2549749` |
| صحت امضا | v2 scheme معتبر؛ گواهی `CN=Football IQ Kids, OU=Family, O=Aresmaeily, C=IR` — SHA-256 گواهی `b32fff3113ebd585703600a6de51ebc46bf493c7b955ee117c95a459fe30a7f1` = دقیقاً fingerprint keystore انتشار و مطابق ثبت P0-8/P0-9 |
| androidTest (`AppSmokeTest`) | **NOT RUN** — نیازمند دستگاه واقعی |
| versionName / versionCode / SDK | 1.0.1 / 2 / minSdk 26 (Android 8) — targetSdk 35 (Android 15) |

## ۸. آزمون دستگاه (بخش ۵ مأموریت)

بسته جدید جایگزین P0-9 شد: `download/device-test-package/` — دو APK با نام دقیق درخت نهایی (`…p0-10-d53148d-…`) + `P0-10-NOTE.md` با **چک‌لیست ۱۲ سناریو** (شامل Restart در زمان قفل، تغییر ساعت جلو/عقب حتی پس از Restart، Force Stop و مهاجرت) + SHA-256ها + نسخه اندروید مورد انتظار (Android 8 تا 15).

**همه ۱۲ سناریو: NOT TESTED** — هیچ سناریویی تا اجرای مالک روی دستگاه واقعی PASS اعلام نمی‌شود (قاعده مأموریت). شبیه‌سازی‌های Robolectric این رفتارها را پوشش می‌دهند اما جانشین اجرای واقعی نیستند و به همین عنوان ثبت شده‌اند.

## ۹. موانع باقیمانده

| شناسه | شدت | مانع | مسئول | پیش از چه؟ |
| --- | --- | --- | --- | --- |
| OPEN-1 | P0 (فرایندی) | وضعیت CI برای SHA نهایی NOT VERIFIED (403 — توکن `Actions:read` ندارد) | مالک: اعطای Actions:read یا مشاهده تب Actions | **Merge** |
| OPEN-2 | P1 (فرایندی) | Secret نامعتبر `RELEASE_KEYSTORE_BASE64` → CI فقط APK امضانشده می‌دهد | مالک: بازثبت طبق بخش ۵ | **Release امضادار** |
| OPEN-3 | P2 | ۱۲ سناریوی دستگاه NOT TESTED | مالک: اجرای بسته دستگاه | **Release** |
| OPEN-4 | P2 | سیاست PIN ضعیف (1111/1234… پذیرفته می‌شود) — تخفیف‌ها: گیت ریاضی + قفل + PBKDF2 | نسخه بعد | — |
| OPEN-5 | P2 (تصمیم مالک) | پسوند قفل پس از ریبوت (F-P0-10-1) — عمدی و fail-closed؛ گزینه ملایم‌تر (BOOT_COUNT) امنیت را کم می‌کند | مالک: تأیید حفظ وضع موجود | — |
| OPEN-6 | P3 | ۵۸ هشدار lint (deprecated API، بدون خطا)؛ نمایش «ثانیه» برای قفل‌های طولانی (F-P0-10-3) | نسخه بعد | — |
| OPEN-7 | P3 | androidTest روی دستگاه واقعی اجرا نشده | مالک (همزمان با OPEN-3) | — |

## ۱۰. تصمیم صریح

**READY FOR REVIEW** — PR #1 باز است و منتظر بازبینی مالک.

- هرچه در اختیار این محیط بود سبز است: ۱۲۳/۱۲۳ تست، Lint ۰ خطا، هر دو بیلد، امضای معتبر منطبق با keystore، اسکن محرمانگی پاک، Git سالم، main/`v1.0.0` دست‌نخورده.
- **Merge مسدود می‌ماند** تا: (۱) مالک اجرای سبز workflow را برای SHA نهایی ببیند یا Actions:read را بدهد تا ثبت شود (OPEN-1)، (۲) نتیجه آزمون‌های دستگاه ثبت شود (OPEN-3)، (۳) تأیید صریح مالک.
- هیچ Merge، Release، تغییر main یا جابه‌جایی تگ انجام نشده و بدون اجازه صریح مالک انجام نخواهد شد.
