<?php

namespace App\Enums;

enum ModuleStatus: string
{
    case Active = 'ACTIVE';
    case PermissionRequired = 'PERMISSION_REQUIRED';
    case Unsupported = 'UNSUPPORTED';
    case SyncPending = 'SYNC_PENDING';
    case SyncFailed = 'SYNC_FAILED';
    case Offline = 'OFFLINE';
    case Error = 'ERROR';

    public function label(): string
    {
        return match ($this) {
            self::Active => 'Ishlayapti',
            self::PermissionRequired => 'Ruxsat kerak',
            self::Unsupported => "Qo'llab-quvvatlanmaydi",
            self::SyncPending => 'Navbatda kutmoqda',
            self::SyncFailed => 'Sinxronizatsiya xatosi',
            self::Offline => 'Aloqa yo\'q',
            self::Error => 'Xato',
        };
    }

    public function tone(): string
    {
        return match ($this) {
            self::Active => 'good',
            self::PermissionRequired, self::SyncPending => 'warning',
            self::Unsupported, self::Offline => 'muted',
            self::SyncFailed, self::Error => 'critical',
        };
    }
}
