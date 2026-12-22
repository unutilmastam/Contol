<?php

namespace App\Services;

use App\Models\AppUsageSession;
use App\Models\CallLog;
use App\Models\DailyAppStatistic;
use App\Models\Device;
use App\Models\InstalledApplication;
use App\Models\SmsMetadata;
use Carbon\CarbonImmutable;
use Illuminate\Support\Facades\Crypt;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Validator;

/**
 * Qurilmadan kelgan paketlarni saqlaydi.
 *
 * - Har bir yozuv alohida tekshiriladi: bitta buzuq yozuv butun navbatni to'xtatib qo'ymaydi.
 * - Barcha yozuvlar tabiiy kalit bo'yicha upsert qilinadi, shuning uchun takroriy yuborish xavfsiz.
 */
class SyncService
{
    /** @return array{accepted: array<string,int>, rejected: list<array>} */
    public function usage(Device $device, string $batchId, array $applications, array $sessions, array $daily): array
    {
        $rejected = [];
        $time = $this->timeRules();

        $apps = $this->filter('applications', $applications, [
            'package_name' => 'required|string|max:255',
            'app_name' => 'required|string|max:255',
            'version_name' => 'nullable|string|max:100',
            'is_system' => 'required|boolean',
            'is_installed' => 'required|boolean',
        ], $rejected);
        $sessions = $this->filter('sessions', $sessions, [
            'package_name' => 'required|string|max:255',
            'started_at' => $time,
            'ended_at' => [...$time, 'gte:started_at'],
        ], $rejected);
        $daily = $this->filter('daily', $daily, [
            'package_name' => 'required|string|max:255',
            'date' => 'required|date_format:Y-m-d',
            // DST o'tishida kun 25 soat bo'lishi mumkin
            'total_ms' => 'required|integer|min:0|max:90000000',
            'first_used_at' => $time,
            'last_used_at' => [...$time, 'gte:first_used_at'],
            'is_complete' => 'required|boolean',
        ], $rejected);

        $accepted = ['applications' => count($apps), 'sessions' => count($sessions), 'daily' => count($daily)];

        DB::transaction(function () use ($device, $batchId, $apps, $sessions, $daily, $accepted, $rejected) {
            if ($apps) {
                InstalledApplication::upsert(array_map(fn ($r) => [
                    'device_id' => $device->id,
                    'package_name' => $r['package_name'],
                    'app_name' => $r['app_name'],
                    'version_name' => $r['version_name'] ?? null,
                    'is_system' => $r['is_system'],
                    'is_installed' => $r['is_installed'],
                ], $apps), ['device_id', 'package_name'], ['app_name', 'version_name', 'is_system', 'is_installed']);
            }
            if ($sessions) {
                AppUsageSession::upsert(array_map(fn ($r) => [
                    'device_id' => $device->id,
                    'package_name' => $r['package_name'],
                    'started_at' => $this->time($r['started_at']),
                    'ended_at' => $this->time($r['ended_at']),
                ], $sessions), ['device_id', 'package_name', 'started_at'], [
                    'ended_at' => DB::raw('GREATEST(ended_at, VALUES(ended_at))'),
                ]);
            }
            if ($daily) {
                // Kunlik jami faqat o'sadi. Ilova qayta o'rnatilganda Android eski kunning bir qismini
                // unutgan bo'lishi mumkin, shu sabab kichikroq qiymat to'liqroq ma'lumotni bosib ketmaydi.
                DailyAppStatistic::upsert(array_map(fn ($r) => [
                    'device_id' => $device->id,
                    'usage_date' => $r['date'],
                    'package_name' => $r['package_name'],
                    'total_ms' => $r['total_ms'],
                    'first_used_at' => $this->time($r['first_used_at']),
                    'last_used_at' => $this->time($r['last_used_at']),
                    'is_complete' => $r['is_complete'],
                ], $daily), ['device_id', 'usage_date', 'package_name'], [
                    'total_ms' => DB::raw('GREATEST(total_ms, VALUES(total_ms))'),
                    'first_used_at' => DB::raw('LEAST(first_used_at, VALUES(first_used_at))'),
                    'last_used_at' => DB::raw('GREATEST(last_used_at, VALUES(last_used_at))'),
                    'is_complete' => DB::raw('GREATEST(is_complete, VALUES(is_complete))'),
                ]);
            }
            $this->finish($device, $batchId, 'usage', array_sum($accepted), $rejected);
        });

        return ['accepted' => $accepted, 'rejected' => $rejected];
    }

    public function calls(Device $device, string $batchId, array $calls): array
    {
        $rejected = [];
        $calls = $this->filter('calls', $calls, [
            'type' => 'required|in:incoming,outgoing,missed,rejected,blocked,voicemail,other',
            'phone_number' => 'nullable|string|max:64',
            'timestamp' => $this->timeRules(),
            'duration_seconds' => 'required|integer|min:0|max:604800',
        ], $rejected);

        DB::transaction(function () use ($device, $batchId, $calls, $rejected) {
            if ($calls) {
                CallLog::upsert(array_map(fn ($r) => [
                    'device_id' => $device->id,
                    'event_hash' => $this->eventHash($r['type'], $r['phone_number'] ?? '', $r['timestamp']),
                    'type' => $r['type'],
                    'phone_number' => $this->encrypt($r['phone_number'] ?? null),
                    'event_timestamp' => $this->time($r['timestamp']),
                    'duration_seconds' => $r['duration_seconds'],
                ], $calls), ['device_id', 'event_hash'], ['duration_seconds']);
            }
            $this->finish($device, $batchId, 'calls', count($calls), $rejected);
        });

        return ['accepted' => ['calls' => count($calls)], 'rejected' => $rejected];
    }

    public function messages(Device $device, string $batchId, array $messages): array
    {
        $rejected = [];
        // SMS matni qabul qilinmaydi va hech qayerda saqlanmaydi: faqat metama'lumot.
        $messages = $this->filter('messages', $messages, [
            'direction' => 'required|in:incoming,outgoing',
            'address' => 'nullable|string|max:255',
            'timestamp' => $this->timeRules(),
        ], $rejected);

        DB::transaction(function () use ($device, $batchId, $messages, $rejected) {
            if ($messages) {
                SmsMetadata::upsert(array_map(fn ($r) => [
                    'device_id' => $device->id,
                    'event_hash' => $this->eventHash($r['direction'], $r['address'] ?? '', $r['timestamp']),
                    'direction' => $r['direction'],
                    'address' => $this->encrypt($r['address'] ?? null),
                    'event_timestamp' => $this->time($r['timestamp']),
                ], $messages), ['device_id', 'event_hash'], ['direction']);
            }
            $this->finish($device, $batchId, 'messages', count($messages), $rejected);
        });

        return ['accepted' => ['messages' => count($messages)], 'rejected' => $rejected];
    }

    private function finish(Device $device, string $batchId, string $type, int $accepted, array $rejected): void
    {
        $device->syncLogs()->updateOrCreate(['batch_id' => $batchId], [
            'type' => $type,
            'status' => $rejected ? 'PARTIAL' : 'OK',
            'accepted_count' => $accepted,
            'rejected_count' => count($rejected),
            'message' => $rejected ? mb_substr($rejected[0]['section'].': '.$rejected[0]['reason'], 0, 500) : null,
        ]);
        $device->update(['last_sync_at' => now()]);
    }

    /** Yaroqli yozuvlarni qaytaradi, yaroqsizlarini indeks va sabab bilan $rejected ga qo'shadi. */
    private function filter(string $section, array $rows, array $rules, array &$rejected): array
    {
        $valid = [];
        foreach (array_values($rows) as $index => $row) {
            $validator = Validator::make(is_array($row) ? $row : [], $rules);
            if ($validator->fails()) {
                $rejected[] = ['section' => $section, 'index' => $index, 'reason' => $validator->errors()->first()];
            } else {
                $valid[] = $validator->validated();
            }
        }

        return $valid;
    }

    /** Vaqtlar Unix millisekundlarda (UTC). Telefon soati oldinda bo'lishi mumkin, shuning uchun 1 kun zaxira. */
    private function timeRules(): array
    {
        return ['required', 'integer', 'min:1420070400000', 'max:'.now()->addDay()->getTimestampMs()];
    }

    private function time(int|string $ms): string
    {
        return CarbonImmutable::createFromTimestampMsUTC($ms)->format('Y-m-d H:i:s.v');
    }

    private function encrypt(?string $value): ?string
    {
        return $value === null ? null : Crypt::encryptString($value);
    }

    private function eventHash(string|int ...$parts): string
    {
        return hash_hmac('sha256', implode('|', $parts), config('app.key'));
    }
}
