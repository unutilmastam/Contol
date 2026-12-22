# SMY Family Monitor

Ochiq (yashirin bo'lmagan) ota-ona nazorati tizimi.

| Qism | Joyi | Texnologiya |
|---|---|---|
| Bola telefoni ilovasi | `android-child/` | Kotlin, Compose, Room, WorkManager, Retrofit; Android 8.0+ (API 26) |
| Server va REST API | `backend/` | Laravel 13, PHP 8.3+, MySQL 8, Sanctum |
| Ota-ona paneli | `backend/resources/views/` | Laravel Blade |

Panel alohida `parent-dashboard/` papkasida emas, backend ichida: Blade tanlangani uchun hostingga bitta ZIP yuklash kifoya.

- [O'rnatish](documentation/INSTALLATION.md)
- [API](documentation/API.md)
- [Ma'lumotlar bazasi](documentation/DATABASE.md)
- [Xavfsizlik va cheklovlar](documentation/SECURITY.md)
- [Sinov hisoboti](documentation/TESTING.md)
