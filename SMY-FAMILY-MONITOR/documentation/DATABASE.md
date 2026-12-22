# Ma'lumotlar bazasi

Migratsiyalar: `backend/database/migrations/`. Barcha vaqtlar UTC.

| Jadval | Mazmuni | Takrorlanmaslik kaliti |
|---|---|---|
| `users` | Ota-ona akkauntlari | `email` |
| `devices` | Telefonlar, `user_id` ga tegishli | `user_id, device_uuid` |
| `device_pairing_codes` | Kodning faqat HMAC xeshi | `code_hash` |
| `installed_applications` | Ilova nomlari | `device_id, package_name` |
| `app_usage_sessions` | Aniq oraliqlar | `device_id, package_name, started_at` |
| `daily_app_statistics` | Kun × ilova jami | `device_id, usage_date, package_name` |
| `call_logs` | Raqam shifrlangan | `device_id, event_hash` |
| `sms_metadata` | Raqam shifrlangan; matn ustuni yo'q | `device_id, event_hash` |
| `sync_logs` | Paketlar va xatolar (90 kun) | `device_id, batch_id` |
| `device_permissions` | Modullar holati | `device_id, module` |
| `audit_logs` | Kirish, ulash, uzish, o'chirish | |
| `personal_access_tokens` | Sanctum tokenlari (xesh) | `token` |

Qurilma o'chirilsa, unga tegishli barcha qatorlar kaskad bilan o'chadi; `audit_logs` qoladi.

Kunlik jami serverda faqat o'sadi: Android eski hodisalarni o'chirgach qayta hisoblangan kichikroq qiymat to'g'ri qiymatni bosmaydi. `is_complete = 0`: kunning boshi uchun Android hodisa saqlamagan, jami haqiqiydan kam bo'lishi mumkin.

Telefondagi Room bazasi: `device_info`, `app_usage_sessions`, `daily_statistics`, `installed_applications`, `sync_queue`, `permission_status`, `sync_history`. Sxema `android-child/data/schemas/` da; o'zgartirilganda versiya oshirilib, `Migration` yoziladi.
