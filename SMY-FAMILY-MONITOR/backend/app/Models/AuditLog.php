<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class AuditLog extends Model
{
    public const UPDATED_AT = null;

    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['meta' => 'array', 'created_at' => 'immutable_datetime'];
    }

    public static function record(string $action, ?int $userId, ?int $deviceId = null, array $meta = []): void
    {
        self::create([
            'action' => $action,
            'user_id' => $userId,
            'device_id' => $deviceId,
            'ip_address' => request()->ip(),
            'meta' => $meta ?: null,
        ]);
    }
}
