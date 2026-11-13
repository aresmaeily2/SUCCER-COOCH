# Football IQ Kids — مربی پایه فوتبال برای کودکان ۱۰ تا ۱۲ سال

[🇬🇧 English](README.md) | **فارسی**

نسخه ۱.۰.۱ — MVP طبق PRD + اصلاحات ممیزی مستقل (شاخه `audit-fixes`)

> **وضعیت ۱.۰.۱:** ایرادهای P0/P1 ممیزی مستقل در سطح کد اصلاح شدند: تفکیک «ارزیابی‌نشده» از «امتیاز صفر»، پشتیبانی هم‌زمان خانه+زمین، ایمنی کامل محتوا و جایگزین تک‌نفره بازی‌ها، مهاجرت‌های امن دیتابیس بدون حذف داده، امضای اختصاصی Release (بدون کلید دیباگ؛ بدون secrets، خروجی unsigned است و توزیع نمی‌شود)، صدای واقعی و حذف گزینه‌های نمایشی، و گسترش آزمون‌ها. فهرست دقیق آزمون‌ها و نگاشت سناریوهای قطعی موتور تطبیق: [docs/TESTING.md](docs/TESTING.md). جزئیات اصلاحات: [docs/audit-fixes-report.md](docs/audit-fixes-report.md).

Football IQ Kids یک اپلیکیشن اندروید آموزشی برای کودک ۱۰ تا ۱۲ ساله با تجربه صفر است که فوتبال را از پایه، مرحله‌به‌مرحله و با برنامه‌ای تطبیق‌پذیر یاد می‌دهد. مسیر یادگیری تعاملی است: مشاهده و درک مهارت، تمرین مرحله‌به‌مرحله، ثبت نتیجه، بازخورد، مرور و کاربرد در بازی کوچک.

> اصل راهبردی: یادگیری فوتبال از طریق حرکت، تکرار، بازی، تجربه و تصمیم‌گیری؛ نه حفظ‌کردن دستورالعمل‌ها.

---

## ویژگی‌های کلیدی نسخه اول

- **پروفایل بازیکن** بدون نام و تاریخ تولد — فقط گروه سنی، تجربه، هدف، محیط تمرین و تجهیزات (حریم خصوصی از طراحی؛ سیاست کامل: [docs/CHILD_SAFETY.md](docs/CHILD_SAFETY.md)).
- **صفحه اصلی** با تمرین پیشنهادی امروز، ادامه مسیر، مهارت فعلی، پیشرفت، دستاوردها و پیام مربی دیجیتال.
- **آکادمی آموزشی**: نردبان ۸ سطحی مهارت (۰ آشنایی تا ۷ بازی ترکیبی) با وضعیت یادگیری.
- **صفحه آموزش هر مهارت/درس**: هدف، انیمیشن حرکت، مراحل، نکات کلیدی، اشتباهات رایج و اصلاح، ایمنی.
- **سیستم تمرین**: گرم‌کردن → تمرین‌ها (زمان‌سنج، تکرار، درصد موفقیت، میزان کمک) → بازی → سردکردن → ثبت خستگی؛ همه تعامل‌ها به‌صورت خودکار ذخیره می‌شوند (جلسه با بسته‌شدن ناگهانی از دست نمی‌رود).
- **موتور تطبیق قاعده‌محور** با ۶ قانون تصمیم + اصل توضیح‌پذیری («قانون ۷») و «دکمه چرا این تمرین؟» — مستندات: [docs/adaptive-engine.md](docs/adaptive-engine.md) و [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- **ارزیابی ۰ تا ۳** طبق مقیاس PRD با ثبت سطح اطمینان داده و جلوگیری از ارتقای تصادفی.
- **گزارش والد**: جلسات، دقیقه‌ها، مهارت‌های آموخته‌شده/نیازمند تمرین، پیشنهاد هفته بعد، تأیید/اصلاح ارزیابی‌ها، حذف کامل داده.
- **کاملاً آفلاین**؛ بدون اینترنت، بدون هیچ مجوز اندروید، بدون ارسال داده.

## تکنولوژی

| لایه | فناوری |
|---|---|
| زبان | Kotlin 2.0.21 |
| UI | Jetpack Compose + Material 3 + RTL کامل + فونت وزیرمتن |
| معماری | MVVM لایه‌ای سبک (Presentation / Domain / Data / Content / Assets) |
| ذخیره‌سازی | Room (نسخه ۴، مهاجرت‌های صریح ۱→۴) + DataStore Preferences |
| انیمیشن آموزشی | Compose Animation — دیاگرام حرکتی داده‌محور روی زمین فوتبال |
| بک‌گراند | تعامل‌های جلسه به‌صورت افزایشی در Room (بدون WorkManager در MVP) |
| ویدئو | Media3 آماده اضافه‌شدن؛ MVP از انیمیشن داده‌محور استفاده می‌کند |

## ساختار پروژه

```
app/src/main/java/com/footballiq/kids/
├── FootballIQApp.kt          # DI دستی (AppContainer)
├── MainActivity.kt           # RTL + تم + ناوبری
├── core/theme/               # پالت سبز چمنی، تایپوگرافی وزیرمتن، اعداد فارسی
├── navigation/               # گراف ناوبری ۱۱ صفحه
├── domain/
│   ├── model/                # Content / Profile / Progress
│   ├── engine/               # AdaptiveEngine، PromotionPolicy، PlanGenerator، CoachMessages
│   └── motivation/           # دستاوردها، دشواری تطبیقی، پیام مربی، مسیر، رده‌های پیشرفت
├── data/
│   ├── local/                # Room: Entities / Daos / Database / Migrations
│   └── repo/                 # Content، Profile، Training، Progress، Settings، Motivation
└── ui/                       # onboarding، home، academy، skill، lesson، exercise،
                              # session، assessment، progress، parent، settings + components
app/src/main/assets/content/  # بسته محتوای نسخه‌بندی‌شده (فارسی)
app/src/test/                 # آزمون‌های واحد موتور تطبیق + رابط (Robolectric)
docs/                         # مستندات انگلیسی ممیزی + مستندات فارسی فنی
```

## بسته محتوای نسخه اول (نسخه ۱.۰.۰)

طبق بند ۱۳ PRD تولید شده و در اجرای اول برنامه اعتبارسنجی می‌شود:

- ۸ مهارت (سطح ۰ تا ۷) • ۲۰ درس • **۴۲ تمرین پایه** • ۱۰ ارزیابی • ۱۰ سناریوی بازی کوچک • **۳۰ انیمیشن** (۱۵ صحیح + ۱۵ خطا با اصلاح) • برنامه ۱۲ هفته × ۳ جلسه

هر تمرین تمام فیلدهای الزامی بند ۶ را دارد: شناسه، عنوان فارسی/انگلیسی، ماژول، سطح، بازه سنی، هدف، پیش‌نیاز، تجهیزات، محیط، مدت، تکرار، مراحل، انیمیشن، نکات، اشتباهات رایج، اصلاح، نسخه آسان‌تر/دشوارتر، معیار موفقیت، روش ارزیابی، هشدار ایمنی و نسخه خانه/فضای باز.

## ساخت و نصب

```bash
# نیاز: JDK 17 و Android SDK (platforms;android-35, build-tools;35.0.0)
git clone https://github.com/aresmaeily2/SUCCER-COOCH.git
cd SUCCER-COOCH
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew assembleDebug          # خروجی: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleInternal       # نسخه آزمایشی داخلی (امضای debug، شناسه .internal)
./gradlew testDebugUnitTest      # آزمون‌های واحد
./gradlew assembleRelease        # نسخه Release — فقط با keystore اختصاصی مالک امضا می‌شود؛
                                 # بدون secrets، خروجی unsigned است و هرگز توزیع نمی‌شود
```

پروژه در Android Studio (Koala یا جدیدتر) هم مستقیماً باز می‌شود.

## آزمایش

- آزمون‌های واحد (موتور تطبیق، ذخیره‌سازی، مهاجرت دیتابیس، UI با Robolectric): `./gradlew testDebugUnitTest` — نقشه کامل سناریوها در [docs/TESTING.md](docs/TESTING.md)
- مجموعه ضبط ویدئویی بازبینی مالک (اختیاری و سنگین): `./gradlew testDebugUnitTest -PownerVideos=true` + `scripts/make_owner_videos.sh`
- آزمون دستگاه: `./gradlew connectedDebugAndroidTest` (نیازمند دستگاه یا شبیه‌ساز)

## سند PRD

متن کامل سند مبنای توسعه در [`PRD.md`](PRD.md) نگهداری می‌شود. ماتریس رعایت PRD در [`docs/FEATURE_MATRIX.md`](docs/FEATURE_MATRIX.md)، معماری در [`docs/architecture.md`](docs/architecture.md) و [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)، موتور تطبیق در [`docs/adaptive-engine.md`](docs/adaptive-engine.md)، راهنمای محتوا در [`docs/content-guide.md`](docs/content-guide.md) و آمادگی انتشار در [`docs/RELEASE_READINESS.md`](docs/RELEASE_READINESS.md) آمده است.

## حریم خصوصی (بند ۱۲ PRD)

- حداقل اطلاعات شخصی؛ بدون نام واقعی یا تاریخ تولد کامل.
- بدون حساب آنلاین؛ داده‌ها فقط روی دستگاه؛ پشتیبان‌گیری ابری غیرفعال.
- بخش والد با گیت ریاضی + PIN محافظت می‌شود؛ امکان حذف کامل پروفایل و داده‌ها.
- تحلیل ویدئویی و هر ارتباط سروری در MVP وجود ندارد؛ سیاست کامل ایمنی کودک: [docs/CHILD_SAFETY.md](docs/CHILD_SAFETY.md).

## مجوز

کد و محتوا تا اطلاع ثانوی متعلق به مالک مخزن است و مخزن خصوصی می‌ماند. تصمیم مجوز متن‌باز (پیشنهاد: MIT) با تأیید مالک و بررسی مجوز فونت وزیرمتن (SIL OFL 1.1) و منبع افکت‌های صوتی انجام می‌شود: [docs/OPEN_SOURCE_AUDIT.md](docs/OPEN_SOURCE_AUDIT.md).
