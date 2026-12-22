<?php

namespace App\Models;

use App\Enums\ModuleStatus;
use Carbon\CarbonImmutable;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Laravel\Sanctum\HasApiTokens;

/** Bolaning telefoni. O'z Sanctum tokeniga ega, ota-ona tokenidan butunlay alohida. */
class Device extends Authenticatable
{
    use HasApiTokens;

    protected $guarded = ['id'];

    protected $attributes = ['pending_count' => 0, 'timezone' => 'UTC'];

    protected function casts(): array
    {
        return [
            'paired_at' => 'immutable_datetime',
            'last_seen_at' => 'immutable_datetime',
            'last_sync_at' => 'immutable_datetime',
            'revoked_at' => 'immutable_datetime',
        ];
    }

    protected static function booted(): void
    {
        static::deleting(fn (Device $device) => $device->tokens()->delete());
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function applications(): HasMany
    {
        return $this->hasMany(InstalledApplication::class);
    }

    public function usageSessions(): HasMany
    {
        return $this->hasMany(AppUsageSession::class);
    }

    public function dailyStatistics(): HasMany
    {
        return $this->hasMany(DailyAppStatistic::class);
    }

    public function callLogs(): HasMany
    {
        return $this->hasMany(CallLog::class);
    }

    public function smsMetadata(): HasMany
    {
        return $this->hasMany(SmsMetadata::class);
    }

    public function syncLogs(): HasMany
    {
        return $this->hasMany(SyncLog::class);
    }

    public function permissions(): HasMany
    {
        return $this->hasMany(DevicePermission::class);
    }

    public function isRevoked(): bool
    {
        return $this->revoked_at !== null;
    }

    public function isOnline(): bool
    {
        return ! $this->isRevoked()
            && $this->last_seen_at !== null
            && $this->last_seen_at->gte(now()->subMinutes(config('smy.online_minutes')));
    }

    /** Umumiy sinxronizatsiya holati: faqat real ma'lumotdan hisoblanadi. */
    public function syncStatus(): ModuleStatus
    {
        return match (true) {
            ! $this->isOnline() => ModuleStatus::Offline,
            $this->last_error !== null => ModuleStatus::SyncFailed,
            $this->last_sync_at === null, $this->pending_count > 0 => ModuleStatus::SyncPending,
            default => ModuleStatus::Active,
        };
    }

    /** Bolaning telefonidagi bugungi kun. */
    public function localToday(): CarbonImmutable
    {
        return CarbonImmutable::now($this->timezone)->startOfDay();
    }
}
