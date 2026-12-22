<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Services\DeviceService;
use App\Services\PairingService;
use App\Services\UsageReport;
use Illuminate\Http\Request;

class DeviceController extends Controller
{
    public function index(Request $request, UsageReport $report)
    {
        $devices = $request->user()->devices()->orderBy('id')->get();
        $today = $devices->mapWithKeys(function ($device) use ($report) {
            [$from, $to] = $report->range($device, 'today');

            return [$device->id => $report->days($device, $from, $to)[0]['total_ms']];
        });

        return view('devices', compact('devices', 'today'));
    }

    public function createPairingCode(Request $request, PairingService $pairing)
    {
        $data = $request->validate(['device_name' => 'required|string|max:100']);

        $result = $pairing->createCode($request->user(), $data['device_name']);

        // Sessiya JSON da saqlanadi, sana obyekti emas, matn bo'lishi kerak
        return redirect('/')->with('pairing', [
            'code' => $result['code'], 'expires_at' => $result['expires_at']->toIso8601ZuluString(),
        ]);
    }

    public function revoke(Request $request, int $id, DeviceService $devices)
    {
        $devices->revoke($request->user()->devices()->findOrFail($id));

        return redirect("/devices/$id/status")->with('notice', "Qurilma uzildi. U endi ma'lumot yubora olmaydi.");
    }

    public function destroy(Request $request, int $id, DeviceService $devices)
    {
        $devices->delete($request->user()->devices()->findOrFail($id));

        return redirect('/')->with('notice', "Qurilma va uning barcha ma'lumotlari o'chirildi.");
    }
}
