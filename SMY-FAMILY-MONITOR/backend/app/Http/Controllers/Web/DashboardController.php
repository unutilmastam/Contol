<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\Device;
use App\Services\UsageReport;
use Illuminate\Http\Request;

class DashboardController extends Controller
{
    public function __construct(private UsageReport $report) {}

    public function overview(Request $request, int $id)
    {
        $device = $this->device($request, $id);
        [$from, $to] = $this->report->range($device, 'today');
        [$weekFrom] = $this->report->range($device, '7d');
        $week = $this->report->days($device, $weekFrom, $to);

        return view('overview', [
            'device' => $device,
            'week' => $week,
            'today' => end($week),
            'apps' => $this->report->apps($device, $from, $to, 5),
            'permissions' => $device->permissions()->orderBy('id')->get(),
        ]);
    }

    public function usage(Request $request, int $id)
    {
        $device = $this->device($request, $id);
        $range = in_array($request->query('range'), UsageReport::RANGES, true) ? $request->query('range') : 'today';
        [$from, $to] = $this->report->range($device, $range);

        return view('usage', [
            'device' => $device,
            'range' => $range,
            'days' => $this->report->days($device, $from, $to),
            'apps' => $this->report->apps($device, $from, $to),
        ]);
    }

    public function calls(Request $request, int $id)
    {
        $device = $this->device($request, $id);

        return view('calls', [
            'device' => $device,
            'permission' => $device->permissions()->where('module', 'calls')->first(),
            'calls' => $device->callLogs()->orderByDesc('event_timestamp')->orderByDesc('id')->simplePaginate(50),
        ]);
    }

    public function messages(Request $request, int $id)
    {
        $device = $this->device($request, $id);

        return view('messages', [
            'device' => $device,
            'permission' => $device->permissions()->where('module', 'messages')->first(),
            'messages' => $device->smsMetadata()->orderByDesc('event_timestamp')->orderByDesc('id')->simplePaginate(50),
        ]);
    }

    public function status(Request $request, int $id)
    {
        $device = $this->device($request, $id);

        return view('status', [
            'device' => $device,
            'permissions' => $device->permissions()->orderBy('id')->get(),
            'logs' => $device->syncLogs()->orderByDesc('id')->limit(30)->get(),
        ]);
    }

    private function device(Request $request, int $id): Device
    {
        return $request->user()->devices()->findOrFail($id);
    }
}
