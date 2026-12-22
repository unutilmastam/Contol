<?php

namespace App\Services;

use App\Models\Device;
use Carbon\CarbonImmutable;
use Illuminate\Support\Collection;

class UsageReport
{
    public const RANGES = ['today', 'yesterday', '7d', '30d'];

    /** @return array{0: CarbonImmutable, 1: CarbonImmutable} kunlar bolaning telefoni vaqt mintaqasida */
    public function range(Device $device, string $range): array
    {
        $today = $device->localToday();

        return match ($range) {
            'today' => [$today, $today],
            'yesterday' => [$today->subDay(), $today->subDay()],
            '7d' => [$today->subDays(6), $today],
            '30d' => [$today->subDays(29), $today],
        };
    }

    /**
     * Har bir kun uchun jami. Ma'lumot kelmagan kun 0 emas, null.
     *
     * @return list<array{date: string, total_ms: ?int, is_complete: ?bool}>
     */
    public function days(Device $device, CarbonImmutable $from, CarbonImmutable $to): array
    {
        $rows = $device->dailyStatistics()
            ->whereBetween('usage_date', [$from->toDateString(), $to->toDateString()])
            ->groupBy('usage_date')
            ->selectRaw('usage_date, SUM(total_ms) AS total, MIN(is_complete) AS complete')
            ->toBase()->get()->keyBy('usage_date');

        $days = [];
        for ($day = $from; $day->lte($to); $day = $day->addDay()) {
            $row = $rows->get($day->toDateString());
            $days[] = [
                'date' => $day->toDateString(),
                'total_ms' => $row ? (int) $row->total : null,
                'is_complete' => $row ? (bool) $row->complete : null,
            ];
        }

        return $days;
    }

    /** Ilovalar bo'yicha jami, ko'p ishlatilganidan boshlab. */
    public function apps(Device $device, CarbonImmutable $from, CarbonImmutable $to, ?int $limit = null): Collection
    {
        return $device->dailyStatistics()
            ->leftJoin('installed_applications AS a', fn ($join) => $join
                ->on('a.device_id', '=', 'daily_app_statistics.device_id')
                ->on('a.package_name', '=', 'daily_app_statistics.package_name'))
            ->whereBetween('usage_date', [$from->toDateString(), $to->toDateString()])
            ->groupBy('daily_app_statistics.package_name')
            ->selectRaw('daily_app_statistics.package_name, MAX(a.app_name) AS app_name, SUM(total_ms) AS total_ms,
                MIN(first_used_at) AS first_used_at, MAX(last_used_at) AS last_used_at,
                COUNT(DISTINCT usage_date) AS days_used')
            ->orderByDesc('total_ms')
            ->when($limit, fn ($q) => $q->limit($limit))
            ->toBase()->get()
            ->map(fn ($r) => [
                'package_name' => $r->package_name,
                'app_name' => $r->app_name ?? $r->package_name,
                'total_ms' => (int) $r->total_ms,
                'first_used_at' => CarbonImmutable::parse($r->first_used_at, 'UTC'),
                'last_used_at' => CarbonImmutable::parse($r->last_used_at, 'UTC'),
                'days_used' => (int) $r->days_used,
            ]);
    }
}
