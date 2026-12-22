# API

Asos: `https://SAYT/api/v1`. JSON; `Accept: application/json` yuboring. Autentifikatsiya: `Authorization: Bearer TOKEN`.

Ikki xil token bor va ular bir-birining o'rnida ishlamaydi (403): **ota-ona** (7 kun) va **qurilma** (90 kun, oxirgi 30 kunda o'zi yangilanadi).

So'rovlardagi vaqtlar Unix **millisekund** (UTC), javoblarda ISO 8601 (UTC). Kunlar (`date`) bolaning telefonidagi mahalliy kun.

## Autentifikatsiya va ulash

| So'rov | Kim | Izoh |
|---|---|---|
| `POST /auth/login` | — | `email`, `password` → `token`, `expires_at`, `user`. 5 urinish/daqiqa |
| `POST /auth/logout` | ota-ona | 204 |
| `POST /devices/pairing-codes` | ota-ona | `device_name` → `code`, `expires_at` |
| `POST /devices/pair` | kod | `code`, `device_uuid`, `timezone`, ixtiyoriy `manufacturer`, `model`, `android_version`, `sdk_int`, `app_version` → `device_id`, `device_name`, `parent_name`, `token`, `token_expires_at`. 10 urinish/daqiqa |
| `GET /devices`, `GET /devices/{id}` | ota-ona | |
| `POST /devices/{id}/revoke` | ota-ona | Qurilma bundan keyin 403 `DEVICE_REVOKED` oladi |
| `DELETE /devices/{id}` | ota-ona | Qurilma va barcha ma'lumoti o'chadi, 204 |

## Qurilma yuboradi

Har bir so'rovda `batch_id` (UUID); har bir ro'yxatda ko'pi bilan 500 yozuv.

- `POST /usage/sync`
  - `applications[]`: `package_name`, `app_name`, `version_name`, `is_system`, `is_installed`
  - `sessions[]`: `package_name`, `started_at`, `ended_at`
  - `daily[]`: `package_name`, `date`, `total_ms`, `first_used_at`, `last_used_at`, `is_complete`
- `POST /calls/sync`: `calls[]`: `type` (`incoming outgoing missed rejected blocked voicemail other`), `phone_number` yoki null, `timestamp`, `duration_seconds`
- `POST /messages/sync`: `messages[]`: `direction` (`incoming outgoing`), `address`, `timestamp`. Boshqa maydonlar, jumladan matn, saqlanmaydi
- `POST /sync/status`: `timezone`, `pending_count`, `last_error`, `modules[]` (`module`: `usage calls messages notifications`, `status`, `granted`, `detail`) → `server_time`, `status`, kerak bo'lsa `renewed_token`

Tasdiq: `{"batch_id", "server_time", "accepted": {...}, "rejected": [{"section", "index", "reason"}]}`. Yaroqsiz yozuv alohida rad etiladi, qolganlari saqlanadi. Bir xil ma'lumotni qayta yuborish xavfsiz.

Holatlar: `ACTIVE PERMISSION_REQUIRED UNSUPPORTED SYNC_PENDING SYNC_FAILED OFFLINE ERROR`.

## Ota-ona o'qiydi (`device_id` majburiy)

| So'rov | Izoh |
|---|---|
| `GET /usage/today` | Bugungi jami va ilovalar |
| `GET /usage/history?range=` | Kunlar bo'yicha; `today yesterday 7d 30d`. Ma'lumotsiz kunda `total_ms: null` |
| `GET /usage/top-apps?range=&limit=` | |
| `GET /calls/history?page=` | 50 tadan |
| `GET /messages/metadata?page=` | 50 tadan |
| `GET /device/permissions` | Oxirgi xabar qilingan holat |

## Xatolar

401 token yo'q yoki eskirgan · 403 token turi mos emas, qurilma uzilgan yoki HTTPS emas · 404 topilmadi yoki boshqa oilaga tegishli · 422 validatsiya · 429 juda ko'p so'rov (umumiy chegara 120/daqiqa).
