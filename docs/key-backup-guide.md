# راهنمای پشتیبان‌گیری امن کلید امضا — Football IQ Kids

> **وضعیت فعلی (صادقانه):** کلید Release (`football-iq-release.keystore`، RSA-2048، alias
> `football-iq-release`) و رمز آن **فقط یک نسخه** دارند و در محیط ساخت این مأموریت نگهداری
> می‌شوند (`download/release-signing/` خارج از Git). **هیچ نسخه پشتیبان خارجی وجود ندارد**
> و این بزرگ‌ترین ریسک عملیاتی فعلی است. تا تهیه پشتیبان، هیچ وابستگی بلندمدت به این کلید
> نسازید. **کلید و رمز هرگز به Git، لاگ، گزارش یا ایمیل وارد نمی‌شوند.**

## ۱) چرا فوری است؟

- اگر کلید گم شود، هیچ به‌روزرسانی با همان امضا ممکن نیست؛ در Play Store یعنی اپ جدید یا
  ثبت‌نام Play App Signing قبل از اولین انتشار.
- کاربران v1.0.0 (امضا با کلید debug) به هر حال باید یک‌بار حذف/نصب کنند — اما بعد از
  انتشار v1.0.1، همین کلید هویت دائمی اپ است.

## ۲) نسخه پشتیبان رمزنگاری‌شده (دو روش استاندارد)

**روش A — مدیر رمز (ساده‌ترین، پیشنهادی):**
1. فایل `football-iq-release.keystore` و متن `keystore-password.txt` را دریافت کنید.
2. در مدیر رمز (KeePassXC / Bitwarden / 1Password) یک رکورد بسازید؛ فایل keystore را به‌عنوان
   پیوست و رمز را به‌عنوان فیلد امن ذخیره کنید.
3. گزینه «Export/Backup رمزگذاری‌شده» مدیر رمز را روی یک فلش/هارد جداگانه نگه دارید.

**روش B — رمزنگاری با openssl (بدون مدیر رمز):**
```bash
# رمزنگاری symmetric قوی (AES-256)؛ PASSPHRASE را جدا از فایل نگه دارید
openssl enc -aes-256-cbc -pbkdf2 -iter 200000 -salt \
  -in football-iq-release.keystore -out football-iq-release.keystore.enc
# نگهداری جداگانه:
#   فایل .enc  → رایانه/فضای ابری شخصی
#   passphrase → مدیر رمز یا کاغذ در گاوصندوق؛ هرگز همراه فایل
# بازیابی:
openssl enc -d -aes-256-cbc -pbkdf2 -iter 200000 \
  -in football-iq-release.keystore.enc -out football-iq-release.keystore
# پس از بازیابی، صحت را بررسی کنید:
keytool -list -keystore football-iq-release.keystore   # alias: football-iq-release
```

**قاعده ۳-۲-۱:** حداقل ۳ نسخه، روی ۲ نوع رسانه، ۱ نسخه خارج از محل اصلی.
هرگز کلید و passphrase را در همان جا نگه ندارید. هرگز در Git/تلگرام/ایمیل نفرستید.

## ۳) Secrets موردنیاز CI و روش ثبت

(جزئیات کامل: `docs/release-signing.md` §۲) — مخزن → Settings → Secrets and variables → Actions:

| نام Secret | مقدار |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | محتوای `keystore-base64.txt` |
| `RELEASE_STORE_PASSWORD` | محتوای `keystore-password.txt` |
| `RELEASE_KEY_ALIAS` | `football-iq-release` |
| `RELEASE_KEY_PASSWORD` | محتوای `keystore-password.txt` |

ثبت این چهار Secret فقط توسط مالک (دسترسی ادمین مخزن) انجام می‌شود. تا زمانی که ثبت
نشده‌اند، CI خروجی Release را **unsigned** می‌سازد و آن را آپلود نمی‌کند (مسیر آرتیفکت
مطابق نیست) — هیچ نسخه‌ای منتشر نمی‌شود و این طبق طراحی است.
