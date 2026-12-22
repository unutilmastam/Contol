<?php

namespace App\Support;

use Carbon\CarbonImmutable;
use DateTimeInterface;

class Format
{
    private const WEEKDAYS = ['Ya', 'Du', 'Se', 'Ch', 'Pa', 'Ju', 'Sh'];

    public static function duration(?int $ms): string
    {
        if ($ms === null) {
            return "Ma'lumot yo'q";
        }
        $seconds = intdiv($ms, 1000);
        if ($seconds < 60) {
            return "$seconds soniya";
        }
        $minutes = intdiv($seconds, 60);
        $hours = intdiv($minutes, 60);
        $minutes %= 60;

        return trim(($hours ? "$hours soat " : '').($minutes ? "$minutes daq" : ''));
    }

    /** UTC vaqtni ota-onaning vaqt mintaqasida ko'rsatadi. */
    public static function time(?DateTimeInterface $time): string
    {
        return $time ? CarbonImmutable::instance($time)->setTimezone(auth()->user()->timezone)->format('d.m.Y H:i') : '—';
    }

    public static function ago(?DateTimeInterface $time): string
    {
        if (! $time) {
            return 'hali bo\'lmagan';
        }
        $minutes = (int) CarbonImmutable::instance($time)->diffInMinutes(now(), true);

        return match (true) {
            $minutes < 1 => 'hozirgina',
            $minutes < 60 => "$minutes daqiqa oldin",
            $minutes < 1440 => intdiv($minutes, 60).' soat oldin',
            default => intdiv($minutes, 1440).' kun oldin',
        };
    }

    public static function day(string $date): string
    {
        $day = CarbonImmutable::parse($date);

        return self::WEEKDAYS[$day->dayOfWeek].' '.$day->format('d.m');
    }

    public static function module(string $module): string
    {
        return [
            'usage' => 'Ilovalardan foydalanish', 'calls' => "Qo'ng'iroqlar", 'messages' => 'SMS',
            'notifications' => 'Bildirishnoma', 'status' => 'Holat',
        ][$module] ?? $module;
    }
}
