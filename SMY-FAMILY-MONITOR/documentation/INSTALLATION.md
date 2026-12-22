# O'rnatish

## 1. Hosting (cPanel, masalan Hostmaster)

Talablar: PHP 8.3 yoki yangiroq, MySQL 8 yoki MariaDB 10.6+, SSL sertifikat. PHP kengaytmalari: `ctype curl dom fileinfo filter hash mbstring openssl pcre pdo_mysql session tokenizer xml`.

1. **Domen yoki subdomen** yarating, masalan `monitor.saytingiz.uz`. Asosiy saytingiz bor bo'lsa, uni almashtirmaslik uchun subdomen oching.
2. **SSL**: cPanel → *SSL/TLS Status* → *Run AutoSSL*. HTTPS siz tizim ishlamaydi.
3. **PHP versiyasi**: cPanel → *MultiPHP Manager* yoki *Select PHP Version* → 8.3+.
4. **Baza**: cPanel → *MySQL Databases*: baza va foydalanuvchi yarating, foydalanuvchini bazaga *ALL PRIVILEGES* bilan qo'shing.
5. **Fayllar**: *File Manager* da subdomen papkasiga `smy-hosting.zip` ni yuklang va *Extract* qiling. Papka bo'sh bo'lishi kerak. Imkon bo'lsa, subdomenning *Document Root* ini `.../public` ga yo'naltiring; imkon bo'lmasa, ildizdagi `.htaccess` buni o'zi qiladi.
6. **Sozlama**: *File Manager → Settings → Show Hidden Files* ni yoqing, `.env` ni oching va to'ldiring:

   ```
   APP_URL=https://monitor.saytingiz.uz
   DB_DATABASE=cpaneluser_baza
   DB_USERNAME=cpaneluser_foydalanuvchi
   DB_PASSWORD="parol"
   ```

   Parolni qo'shtirnoqda yozing. `APP_KEY` ni **o'zgartirmang** va nusxasini xavfsiz joyda saqlang: u yo'qolsa, telefon raqamlarini o'qib bo'lmaydi.
7. **Akkaunt**: `https://monitor.saytingiz.uz/setup` ni oching, `.env` dagi `SETUP_KEY`, ismingiz, email va parolni kiriting. Birinchi akkauntdan keyin bu sahifa o'zi yopiladi.
8. **ZIP faylni serverdan o'chiring**: uning ichida kalitlar bor.
9. **Cron** (tavsiya): cPanel → *Cron Jobs*, kuniga bir marta (yo'lni o'zingiznikiga almashtiring):

   ```
   15 3 * * * /usr/local/bin/php /home/CPANELUSER/monitor.saytingiz.uz/artisan smy:prune
   ```

Tekshirish: `https://.../.env` ochilganda 404 chiqishi **shart**. Fayl mazmuni ko'rinsa, darhol to'xtating: hosting `.htaccess` ni o'qimayapti, *Document Root* ni `public` ga yo'naltiring va `APP_KEY` hamda baza parolini almashtiring.

### Muammolar

| Belgi | Yechim |
|---|---|
| 500 xato | `storage/logs/` dagi oxirgi fayl; PHP versiyasi; `storage` va `bootstrap/cache` ga yozish huquqi (755) |
| "Ma'lumotlar bazasiga ulanib bo'lmadi" | `.env` dagi `DB_*`; cPanel nom oldiga `foydalanuvchi_` qo'shadi |
| Cheksiz yo'naltirish | Sayt Cloudflare ortida: `TRUSTED_PROXIES` ga Cloudflare IP oraliqlarini yozing |
| Ilova "HTTP 403" deydi | Hosting himoyasi (ModSecurity) `/api/v1/` ni to'syapti: hosting yordamiga yozing |

### Yangilash

`./build-hosting.sh --update` bilan yig'ilgan ZIP ichida `.env` bo'lmaydi. Uni eski fayllar ustiga oching, keyin cPanel *Terminal* da yoki bir martalik cron bilan `php artisan migrate --force` ni bajaring. Avval baza va `.env` zaxirasini oling.

### Yana bir ota-ona akkaunti

`php artisan parent:create "Ism" email@example.com` (cPanel *Terminal*). Har bir akkaunt faqat o'z qurilmalarini ko'radi.

## 2. Bolaning telefoni

1. `smy-family-monitor.apk` ni telefonga yuboring va oching; "Noma'lum manbalardan o'rnatish" ga ruxsat bering.
2. Panelda *Yangi qurilma ulash → Ulash kodini olish*. Kod 10 daqiqa va bir marta ishlaydi.
3. Ilovada tushuntirishni bola bilan birga o'qing, rozilik bering, server manzili va kodni kiriting.
4. **Ruxsatlar** bo'limida har biriga *Ruxsat berish* ni bosing. "Foydalanish ma'lumoti" ro'yxatidan SMY Family Monitor ni topib yoqing.
5. Android ruxsatni "cheklangan sozlama" deb to'ssa (do'kondan tashqari o'rnatilgan ilovalarda): *Sozlamalar → Ilovalar → SMY Family Monitor → ⋮ → Cheklangan sozlamalarga ruxsat berish*.
6. Xiaomi, Samsung, Oppo, Vivo, Huawei: ilovani batareya cheklovidan chiqaring va avtoyuklashga ruxsat bering, aks holda fondagi ish to'xtatiladi.

## 3. Manba koddan yig'ish

Backend: PHP 8.3, Composer, MySQL. `backend/` ichida `composer install`, `.env.example` dan `.env`, `php artisan key:generate`, `php artisan migrate`, `php artisan test` (testlar `smy_test` bazasini ishlatadi, `phpunit.xml`). Hosting ZIP: `./build-hosting.sh`.

Android: JDK 17+ va Android SDK 37. `android-child/` ichida `./gradlew test :app:assembleDebug`. Release uchun `android-child/keystore.properties`:

```
storeFile=/to'liq/yo'l/smy-release.jks
storePassword=...
keyAlias=smy
keyPassword=...
```

Yangi versiya **aynan shu** kalit bilan imzolanmasa, telefon uni eski ilova ustiga o'rnatmaydi. Har yangi APK da `versionCode` oshirilishi kerak.
