<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Device;
use App\Services\DeviceService;
use App\Services\PairingService;
use Illuminate\Http\Request;

class DeviceController extends Controller
{
    public function __construct(private PairingService $pairing, private DeviceService $devices) {}

    public function createPairingCode(Request $request)
    {
        $data = $request->validate(['device_name' => 'required|string|max:100']);
        $result = $this->pairing->createCode($request->user(), $data['device_name']);

        return response()->json([
            'code' => $result['code'],
            'expires_at' => $result['expires_at']->toIso8601ZuluString(),
        ], 201);
    }

    public function pair(Request $request)
    {
        $data = $request->validate([
            'code' => 'required|string|max:20',
            'device_uuid' => 'required|uuid',
            'manufacturer' => 'nullable|string|max:100',
            'model' => 'nullable|string|max:100',
            'android_version' => 'nullable|string|max:20',
            'sdk_int' => 'nullable|integer|min:26|max:1000',
            'app_version' => 'nullable|string|max:30',
            'timezone' => 'required|timezone:all_with_bc',
        ]);
        $code = $data['code'];
        unset($data['code']);

        $result = $this->pairing->pair($code, $data);
        if (! $result) {
            return response()->json([
                'message' => "Kod noto'g'ri, eskirgan yoki allaqachon ishlatilgan.", 'code' => 'INVALID_PAIRING_CODE',
            ], 422);
        }

        return response()->json([
            'device_id' => $result['device']->id,
            'device_name' => $result['device']->name,
            'parent_name' => $result['device']->user->name,
            'token' => $result['token'],
            'token_expires_at' => $result['expires_at']->toIso8601ZuluString(),
        ], 201);
    }

    public function index(Request $request)
    {
        return ['data' => $request->user()->devices()->orderBy('id')->get()->map($this->present(...))];
    }

    public function show(Request $request, int $id)
    {
        return ['data' => $this->present($request->user()->devices()->findOrFail($id))];
    }

    public function revoke(Request $request, int $id)
    {
        $device = $request->user()->devices()->findOrFail($id);
        $this->devices->revoke($device);

        return ['data' => $this->present($device)];
    }

    public function destroy(Request $request, int $id)
    {
        $this->devices->delete($request->user()->devices()->findOrFail($id));

        return response()->noContent();
    }

    private function present(Device $device): array
    {
        return [
            'id' => $device->id,
            'name' => $device->name,
            'manufacturer' => $device->manufacturer,
            'model' => $device->model,
            'android_version' => $device->android_version,
            'app_version' => $device->app_version,
            'timezone' => $device->timezone,
            'online' => $device->isOnline(),
            'status' => $device->syncStatus()->value,
            'pending_count' => $device->pending_count,
            'last_error' => $device->last_error,
            'paired_at' => $device->paired_at->toIso8601ZuluString(),
            'last_seen_at' => $device->last_seen_at?->toIso8601ZuluString(),
            'last_sync_at' => $device->last_sync_at?->toIso8601ZuluString(),
            'revoked_at' => $device->revoked_at?->toIso8601ZuluString(),
        ];
    }
}
