# Sinov hisoboti

Sana: 2026-12-22. Ilova 1.0.1.

> **Jismoniy telefonda sinov o'tkazilmagan.** Quyidagi natijalar avtomatik testlar va Android 8.0 (API 26) emulyatoridan. Topshiriqning 10-bo'limi (haqiqiy qurilma) hali ochiq: pastdagi ro'yxatni o'z telefoningizda bajaring.

## Avtomatik testlar

| To'plam | Muhit | Natija |
|---|---|---|
| Backend: API, ruxsatlar, takrorlanmaslik, token, panel, o'rnatish sahifasi | PHP 8.3, MySQL 8.0 | 22 o'tdi |
| Android `domain`: sessiya va kun hisobi | JVM | 11 o'tdi |
| Android `monitoring`: yig'uvchilar | Robolectric, API 28 va 35 | 16 o'tdi (8 × 2) |
| Android `synchronization`: navbat, xatolar, uzish | Robolectric + HTTP server | 13 o'tdi |

Hosting ZIP Apache + HTTPS + MySQL da o'rnatildi: `/setup` ishladi va yopildi, `.env`, `vendor`, `storage` tashqaridan 404, HTTP → HTTPS. Hostmaster serverining o'zida sinalmagan.

## Emulyator (Android 8.0, x86) va haqiqiy backend

Debug APK, mahalliy HTTP server. Ruxsatlar `adb` orqali berildi, ya'ni ruxsat oynalari va Sozlamalar yo'li qo'lda bosib sinalmagan.

| Ssenariy | Natija |
|---|---|
| O'rnatish, ochilish | O'tdi |
| Noto'g'ri manzil va noto'g'ri kod | O'tdi: aniq xabar |
| Ulash, doimiy bildirishnoma | O'tdi |
| Ruxsatsiz holat | O'tdi: `PERMISSION_REQUIRED` |
| Ilova vaqti | O'tdi: Sozlamalar skript bilan 60 soniyadan ortiq ochiq turdi, Android hodisalari bo'yicha 77,8 soniya |
| O'tkazib yuborilgan qo'ng'iroq, SMS metama'lumoti | O'tdi: SMS matni yo'q |
| Server mavjud emas | O'tdi: navbat saqlandi, xato ko'rsatildi |
| Aloqa qaytgach yuborish | O'tdi (keyingi sinxronizatsiyada). "Tarmoq paydo bo'lganda" ishga tushish alohida sinalmagan |
| Ilova yopiq, davriy sinxronizatsiya | O'tdi: 20:40:08 → 20:55:19 |
| Qayta yoqish, ilova ochilmagan | O'tdi: o'sha davriy ish tiklandi |
| Takroriy yozuvlar | 0 |
| SMS ruxsatini o'chirish | O'tdi: panelda `PERMISSION_REQUIRED` |
| Ilova ustidan yangilash | O'tdi: ulanish saqlandi |
| Ilovani o'chirib, qayta ulash | O'tdi: o'sha qurilma va tarixi davom etdi |
| Ota-ona uzganda | O'tdi: ilova xabar berdi, bildirishnoma olindi |
| Release APK o'rnatish va ochish | O'tdi. HTTPS serverga ulanishi sinalmagan |

Topilib tuzatilgan xatolar: uzoq tanaffusdan keyin bugungi jami yangilanmay qolishi; telefon yoqilish oynasi "Settings" vaqtiga qo'shilishi; ulash kodi sahifasidagi 500 xato.

## Haqiqiy telefonda bajarish kerak

- [ ] APK o'rnatildi; Play Protect ogohlantirishi: ______
- [ ] HTTPS sayt bilan ulandi
- [ ] Uchala ruxsat interfeys orqali yoqildi (Android 13+ da "cheklangan sozlamalar")
- [ ] Bitta ilova 5 daqiqa ishlatildi; paneldagi vaqt Digital Wellbeing bilan solishtirildi
- [ ] Qo'ng'iroq va SMS ko'rindi
- [ ] Bir kecha qoldirildi; panelda sinxronizatsiyalar oralig'i tekshirildi
- [ ] Wi-Fi va mobil internet 30 daqiqa o'chirildi, keyin yoqildi
- [ ] Telefon qayta yoqildi
- [ ] Ruxsat o'chirildi va panelda ko'rindi
- [ ] Panelda qurilma uzildi

Telefon modeli va Android versiyasi: ____________
