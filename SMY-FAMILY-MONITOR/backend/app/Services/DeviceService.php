<?php

namespace App\Services;

use App\Models\AuditLog;
use App\Models\Device;

class DeviceService
{
    public function revoke(Device $device): void
    {
        if (! $device->isRevoked()) {
            $device->update(['revoked_at' => now()]);
            AuditLog::record('device.revoked', $device->user_id, $device->id);
        }
    }

    /** Qurilma va undan yig'ilgan barcha ma'lumot qaytarib bo'lmaydigan qilib o'chiriladi. */
    public function delete(Device $device): void
    {
        $device->delete();
        AuditLog::record('device.deleted', $device->user_id, $device->id, ['name' => $device->name]);
    }
}
