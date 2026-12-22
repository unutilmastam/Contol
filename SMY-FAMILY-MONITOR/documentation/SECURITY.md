# Xavfsizlik va cheklovlar

## Oshkoralik

Tizim yashirin ishlamaydi: belgisi menyuda ko'rinadi, yig'iladigan ma'lumot ulashdan oldin va keyin ilovada yozilgan, ulangan paytda bildirishnoma turadi, `isMonitoringTool` belgisi qo'yilgan. Ilovani faqat o'z voyaga yetmagan farzandingizning telefoniga, unga aytib o'rnating. Boshqa odamni bilintirmay kuzatish ko'p mamlakatda jinoyat.

## Himoya

- Faqat HTTPS: server HTTP dagi API so'rovini rad etadi, release ilova HTTP ga ulanmaydi.
- Parollar bcrypt; tokenlar bazada faqat xesh; ulash kodi 10 daqiqalik, bir martalik.
- Har bir qurilmaning alohida tokeni bor va u ota-ona ma'lumotini o'qiy olmaydi.
- Har bir so'rov egasi bo'yicha tekshiriladi; begona qurilma 404 qaytaradi.
- Telefon raqamlari serverda `APP_KEY` bilan, telefonda Android Keystore kaliti bilan (AES-256-GCM) shifrlanadi. Token va yuborish navbati ham shifrlangan. Ilovalar statistikasi telefonda ilovaning yopiq papkasida, qo'shimcha shifrsiz turadi.
- Kirish, ulash va API uchun so'rov chegaralari; xavfsizlik jurnali (Sozlamalar sahifasi).
- Parol almashtirilsa, boshqa sessiyalar va API tokenlar bekor bo'ladi.
- Ilova Google zaxirasiga tushmaydi.

Hosting egasi yoki serverga kirgan odam `.env` va bazani birga olsa, raqamlarni ocha oladi. cPanel paroli kuchli bo'lsin, ikki bosqichli kirishni yoqing.

## Android cheklovlari

- **SMS matni va messenjerlar** (Telegram, WhatsApp, Instagram, RCS) o'qilmaydi. SMS dan faqat raqam, yo'nalish va vaqt.
- **Ruxsatlarni foydalanuvchi beradi** va istalgan payt o'chira oladi; panelda "Ruxsat kerak" chiqadi. Ilovani o'chirib tashlash ham mumkin; panelda "Aloqa yo'q" chiqadi.
- **Google Play**: `READ_SMS` va `READ_CALL_LOG` Play da cheklangan. APK qo'lda o'rnatishga mo'ljallangan. Ba'zi mamlakatlarda Play Protect do'kondan tashqari ilovaga SMS ruxsatini to'sishi mumkin; bunda SMS moduli ishlamaydi, himoyani chetlab o'tish yo'li yo'q.
- **Tarix**: Android batafsil hodisalarni bir necha kun saqlaydi. O'rnatishdan oldingi 7 kungacha bo'lgan davr olinadi, 30 kunlik statistika vaqt o'tishi bilan to'ladi. Yo'q kun 0 emas, "Ma'lumot yo'q".
- **Vaqt**: sinxronizatsiya taxminan har 15 daqiqada, Doze va ishlab chiqaruvchi cheklovlari uni soatlarga kechiktirishi mumkin. *Force stop* qilingan ilova qayta ochilguncha ishlamaydi.
- **Jami vaqt** ilovalar oldingi planda turgan vaqt yig'indisi, bosh ekran kirmaydi. Ekran ikkiga bo'linganda ikkala ilova ham hisoblanadi.
- **Telefon soati** noto'g'ri bo'lsa vaqtlar ham siljiydi; farq 5 daqiqadan oshsa, panelda ogohlantirish chiqadi.
- Planshetda aloqa moduli bo'lmasa, qo'ng'iroq va SMS "Qo'llab-quvvatlanmaydi".
