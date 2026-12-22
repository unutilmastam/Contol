<?php

namespace App\Http\Middleware;

use App\Models\Device;
use Closure;
use Illuminate\Http\Request;

class EnsureDevice
{
    public function handle(Request $request, Closure $next)
    {
        $device = $request->user();
        abort_unless($device instanceof Device, 403, 'Faqat ulangan qurilma uchun.');

        if ($device->isRevoked()) {
            // Ilova buni 401 dan (token eskirgan) ajratib ko'rsata olishi uchun alohida kod
            return response()->json(['message' => 'Qurilma ruxsati bekor qilingan.', 'code' => 'DEVICE_REVOKED'], 403);
        }
        $device->update(['last_seen_at' => now()]);

        return $next($request);
    }
}
