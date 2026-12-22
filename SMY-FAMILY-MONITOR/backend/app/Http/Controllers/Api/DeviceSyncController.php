<?php

namespace App\Http\Controllers\Api;

use App\Enums\ModuleStatus;
use App\Http\Controllers\Controller;
use App\Services\PairingService;
use App\Services\SyncService;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\Rule;

/** Bolaning telefoni chaqiradigan so'rovlar. */
class DeviceSyncController extends Controller
{
    public function __construct(private SyncService $sync) {}

    public function usage(Request $request)
    {
        $data = $this->batch($request, ['applications', 'sessions', 'daily']);

        return $this->ack($data['batch_id'], $this->sync->usage(
            $request->user(), $data['batch_id'], $data['applications'] ?? [], $data['sessions'] ?? [], $data['daily'] ?? [],
        ));
    }

    public function calls(Request $request)
    {
        $data = $this->batch($request, ['calls']);

        return $this->ack($data['batch_id'], $this->sync->calls($request->user(), $data['batch_id'], $data['calls'] ?? []));
    }

    public function messages(Request $request)
    {
        $data = $this->batch($request, ['messages']);

        return $this->ack($data['batch_id'], $this->sync->messages($request->user(), $data['batch_id'], $data['messages'] ?? []));
    }

    public function status(Request $request, PairingService $pairing)
    {
        $data = $request->validate([
            'android_version' => 'nullable|string|max:20',
            'sdk_int' => 'nullable|integer|min:26|max:1000',
            'app_version' => 'nullable|string|max:30',
            'timezone' => 'required|timezone:all_with_bc',
            'pending_count' => 'required|integer|min:0|max:100000000',
            'last_error' => 'nullable|string|max:500',
            'modules' => 'required|array|max:10',
            'modules.*.module' => 'required|distinct|in:usage,calls,messages,notifications',
            'modules.*.status' => ['required', Rule::enum(ModuleStatus::class)],
            'modules.*.granted' => 'required|boolean',
            'modules.*.detail' => 'nullable|string|max:500',
        ]);
        $device = $request->user();
        $modules = $data['modules'];
        unset($data['modules']);
        $data['last_error'] ??= null;

        DB::transaction(function () use ($device, $data, $modules) {
            $device->update($data);
            foreach ($modules as $module) {
                $device->permissions()->updateOrCreate(['module' => $module['module']], [
                    'status' => $module['status'],
                    'granted' => $module['granted'],
                    'detail' => $module['detail'] ?? null,
                    'reported_at' => now(),
                ]);
            }
            if ($data['last_error'] !== null) {
                $device->syncLogs()->create(['type' => 'status', 'status' => 'SYNC_FAILED', 'message' => $data['last_error']]);
            }
        });

        $response = ['server_time' => now()->getTimestampMs(), 'status' => $device->syncStatus()->value];

        // Eski token muddati tugaguncha amal qiladi: javob yo'qolsa ham qurilma uzilib qolmaydi.
        $expires = $device->currentAccessToken()->expires_at;
        if ($expires && $expires->lt(now()->addDays(config('smy.device_token_renew_days')))) {
            $token = $pairing->issueToken($device);
            $response['renewed_token'] = $token['token'];
            $response['token_expires_at'] = $token['expires_at']->toIso8601ZuluString();
        }

        return $response;
    }

    private function batch(Request $request, array $sections): array
    {
        $rules = ['batch_id' => 'required|uuid'];
        foreach ($sections as $section) {
            $rules[$section] = ['array', 'max:'.config('smy.max_batch')];
        }

        return $request->validate($rules);
    }

    private function ack(string $batchId, array $result): array
    {
        return ['batch_id' => $batchId, 'server_time' => now()->getTimestampMs()] + $result;
    }
}
