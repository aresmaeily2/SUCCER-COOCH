# امضای نسخه Release — Football IQ Kids

**وضعیت در ۱.۰.۱ (اصلاح ممیزی P0):** نسخه Release دیگر با کلید debug امضا نمی‌شود. امضا فقط از طریق منابع امن زیر خوانده می‌شود و بدون آن‌ها خروجی Release «امضانشده» است و نباید توزیع شود.

## ۱) منابع خواندن کلید (به ترتیب اولویت)

| منبع | متغیر / کلید |
| --- | --- |
| متغیر محیط (CI: GitHub Secrets) | `RELEASE_KEYSTORE_BASE64` یا `RELEASE_KEYSTORE_PATH` |
| | `RELEASE_STORE_PASSWORD` |
| | `RELEASE_KEY_ALIAS` |
| | `RELEASE_KEY_PASSWORD` |
| فلگ‌های Gradle | `-PreleaseKeystore=... -PreleaseStorePassword=... -PreleaseKeyAlias=... -PreleaseKeyPassword=...` |
| فایل محلی (gitignore شده) | `signing.properties` در ریشه مخزن: `storePassword=... keyAlias=... keyPassword=...` (مسیر keystore با `releaseKeystore=`) |

قاعده در `app/build.gradle.kts`:

- اگر هر ۴ مقدار موجود باشند → `signingConfigs.create("release")` و امضا.
- در غیر این صورت → **بدون** `signingConfig` (خروجی `app-release-unsigned.apk`) و هشدار در لاگ CI.
- کلید debug هرگز به buildType release متصل نمی‌شود (رفع ایراد ممیزی).

## ۲) تنظیم GitHub Secrets (دستی — توکن فعلی مجوز Secrets ندارد)

1. در `download/release-signing/` فایل‌های `keystore-base64.txt` و `keystore-password.txt` موجودند.
2. در GitHub → Settings → Secrets and variables → Actions → New repository secret:
   - `RELEASE_KEYSTORE_BASE64` = محتوای کامل `keystore-base64.txt`
   - `RELEASE_STORE_PASSWORD` = محتوای `keystore-password.txt`
   - `RELEASE_KEY_ALIAS` = `football-iq-release`
   - `RELEASE_KEY_PASSWORD` = همان `keystore-password.txt`
3. push بعدی روی هر شاخه، Release امضاشده در آرتیفکت `football-iq-kids-release-signed` تولید می‌کند.

## ۳) ساخت محلی Release امضاشده

```bash
./gradlew assembleRelease \
  -PreleaseKeystore=/path/to/football-iq-release.keystore \
  -PreleaseStorePassword=... -PreleaseKeyAlias=football-iq-release -PreleaseKeyPassword=...
# تأیید امضا:
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

## ۴) اثر تغییر کلید امضا (مهم — ریسک شناخته‌شده)

- نسخه منتشرشده `v1.0.0` (Release قدیمی در GitHub) با **کلید debug** امضا شده بود.
- نسخه `1.0.1` با **کلید اختصاصی جدید** امضا می‌شود؛ اندروید نصب «به‌روزرسانی روی نسخه قبلی» را با خطای `INSTALL_FAILED_UPDATE_INCOMPATIBLE` رد می‌کند.
- بنابراین کاربر فعلی v1.0.0 باید ابتدا برنامه را **حذف** و سپس 1.0.1 را نصب کند. حذف برنامه داده‌های محلی (پیشرفت کودک) را پاک می‌کند — این هزینه انتقال یک‌بارِ تغییر کلید است و در گزارش ممیزی به‌عنوان ریسک ثبت شده است. (نسخه v1.0.0 طبق دستور مأموریت دست‌نخورده باقی مانده و حذف/بازنشر نشده است.)
- از این پس کلید اختصاصی تغییر نکند تا به‌روزرسانی‌های بعدی مستقیم نصب شوند. keystore و رمز آن **هرگز commit نمی‌شوند** و خارج از مخزن نگهداری می‌شوند (نسخه امن در `download/release-signing/`).
- در صورت گم‌شدن کلید: نصب مجدد از صفر لازم می‌شود؛ در انتشار عمومی گوگل‌پلی، Play App Signing جایگزین مطمئن‌تری است.
