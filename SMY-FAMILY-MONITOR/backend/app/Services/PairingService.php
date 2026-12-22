<?php

namespace App\Services;

use App\Models\AuditLog;
use App\Models\Device;
use App\Models\DevicePairingCode;
use App\Models\User;
use Carbon\CarbonImmutable;
use Illuminate\Support\Facades\DB;

class PairingService
{
    // O'xshash belgilar (0/O, 1/I/L) chiqarib tashlangan
    private const ALPHABET = '23456789ABCDEFGHJKMNPQRSTUVWXYZ';

    /** @return array{code: string, expires_at: CarbonImmutable} */
    public function createCode(User $user, string $deviceName): array
    {
        $code = '';
        for ($i = 0; $i < 8; $i++) {
            $code .= self::ALPHABET[random_int(0, strlen(self::ALPHABET) - 1)];
        }
        $expires = CarbonImmutable::now()->addMinutes(config('smy.pairing_code_minutes'));

        // Bir vaqtda faqat bitta amaldagi kod
        $user->pairingCodes()->whereNull('used_at')->delete();
        $user->pairingCodes()->create([
            'code_hash' => $this->hash($code),
            'device_name' => $deviceName,
            'expires_at' => $expires,
        ]);
        AuditLog::record('pairing_code.created', $user->id, null, ['device_name' => $deviceName]);

        return ['code' => $code, 'expires_at' => $expires];
    }

    /**
     * Kodni bir marta ishlatadi va qurilmaga alohida token beradi.
     *
     * @return array{device: Device, token: string, expires_at: CarbonImmutable}|null
     */
    public function pair(string $code, array $info): ?array
    {
        return DB::transaction(function () use ($code, $info) {
            $pairing = DevicePairingCode::where('code_hash', $this->hash($code))
                ->whereNull('used_at')
                ->where('expires_at', '>', now())
                ->lockForUpdate()
                ->first();
            if (! $pairing) {
                return null;
            }
            $pairing->update(['used_at' => now()]);

            $device = Device::firstOrNew(['user_id' => $pairing->user_id, 'device_uuid' => $info['device_uuid']]);
            $device->fill($info + ['name' => $pairing->device_name]);
            $device->fill([
                'paired_at' => now(), 'last_seen_at' => now(), 'revoked_at' => null,
                'last_error' => null, 'pending_count' => 0,
            ]);
            $device->save();
            $device->tokens()->delete();

            AuditLog::record('device.paired', $pairing->user_id, $device->id, ['model' => $device->model]);

            return ['device' => $device] + $this->issueToken($device);
        });
    }

    /** @return array{token: string, expires_at: CarbonImmutable} */
    public function issueToken(Device $device): array
    {
        $expires = CarbonImmutable::now()->addDays(config('smy.device_token_days'));

        return [
            'token' => $device->createToken('device', ['device'], $expires)->plainTextToken,
            'expires_at' => $expires,
        ];
    }

    private function hash(string $code): string
    {
        $normalized = preg_replace('/[^0-9A-Z]/', '', strtoupper($code));

        return hash_hmac('sha256', $normalized, config('app.key'));
    }
}
