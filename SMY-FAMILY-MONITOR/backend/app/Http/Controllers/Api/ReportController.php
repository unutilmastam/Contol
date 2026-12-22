<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Device;
use App\Services\UsageReport;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

/** Ota-ona uchun hisobotlar. Barcha so'rovlarda device_id majburiy. */
class ReportController extends Controller
{
    public function __construct(private UsageReport $report) {}

    public function today(Request $request)
    {
        $device = $this->device($request);
        [$from, $to] = $this->report->range($device, 'today');
        $day = $this->report->days($device, $from, $to)[0];

        return $day + ['timezone' => $device->timezone, 'apps' => $this->apps($device, $from, $to)];
    }

    public function history(Request $request)
    {
        $device = $this->device($request);
        [$from, $to] = $this->report->range($device, $this->range($request, '7d'));

        return ['timezone' => $device->timezone, 'data' => $this->report->days($device, $from, $to)];
    }

    public function topApps(Request $request)
    {
        $device = $this->device($request);
        $limit = (int) ($request->validate(['limit' => 'integer|min:1|max:100'])['limit'] ?? 10);
        [$from, $to] = $this->report->range($device, $this->range($request, '7d'));

        return ['from' => $from->toDateString(), 'to' => $to->toDateString(), 'data' => $this->apps($device, $from, $to, $limit)];
    }

    public function calls(Request $request)
    {
        return $this->device($request)->callLogs()->orderByDesc('event_timestamp')->orderByDesc('id')
            ->paginate(50, ['id', 'type', 'phone_number', 'event_timestamp', 'duration_seconds']);
    }

    public function messages(Request $request)
    {
        return $this->device($request)->smsMetadata()->orderByDesc('event_timestamp')->orderByDesc('id')
            ->paginate(50, ['id', 'direction', 'address', 'event_timestamp']);
    }

    public function permissions(Request $request)
    {
        $device = $this->device($request);

        return [
            'online' => $device->isOnline(),
            'data' => $device->permissions()->orderBy('module')->get(['module', 'status', 'granted', 'detail', 'reported_at']),
        ];
    }

    private function device(Request $request): Device
    {
        $id = $request->validate(['device_id' => 'required|integer'])['device_id'];

        // Boshqa oilaning qurilmasi 404: mavjudligi ham oshkor qilinmaydi
        return $request->user()->devices()->findOrFail($id);
    }

    private function range(Request $request, string $default): string
    {
        return $request->validate(['range' => [Rule::in(UsageReport::RANGES)]])['range'] ?? $default;
    }

    private function apps(Device $device, $from, $to, ?int $limit = null)
    {
        return $this->report->apps($device, $from, $to, $limit)->map(fn ($app) => array_merge($app, [
            'first_used_at' => $app['first_used_at']->toIso8601ZuluString('millisecond'),
            'last_used_at' => $app['last_used_at']->toIso8601ZuluString('millisecond'),
        ]));
    }
}
