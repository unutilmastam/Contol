@php($max = max(1, ...array_map(fn ($d) => $d['total_ms'] ?? 0, $days)))
@php($step = count($days) > 10 ? 6 : 1)
<div class="chart" role="group" aria-label="Kunlar bo'yicha foydalanish vaqti">
    @foreach ($days as $i => $day)
        @php($text = App\Support\Format::day($day['date']).': '.App\Support\Format::duration($day['total_ms']).($day['is_complete'] === false ? ' (qisman)' : ''))
        <div tabindex="0" aria-label="{{ $text }}">
            <span class="tip" aria-hidden="true">{{ $text }}</span>
            <div class="area">
                @if ($day['total_ms'] === null)<div class="none"></div>
                @else<div class="col" style="height: {{ round($day['total_ms'] / $max * 100, 2) }}%"></div>@endif
            </div>
            <div class="lab">{{ (count($days) - 1 - $i) % $step === 0 ? ($step === 1 ? App\Support\Format::day($day['date']) : substr($day['date'], 8, 2).'.'.substr($day['date'], 5, 2)) : '' }}</div>
        </div>
    @endforeach
</div>
<p class="sub">Eng yuqori ustun: {{ App\Support\Format::duration($max > 1 ? $max : 0) }}. Chiziqli belgi: ma'lumot kelmagan kun.</p>
<details>
    <summary>Jadval ko'rinishi</summary>
    <table>
        <tr><th>Kun</th><th class="num">Jami vaqt</th></tr>
        @foreach (array_reverse($days) as $day)
            <tr><td>{{ App\Support\Format::day($day['date']) }}</td>
                <td class="num">{{ App\Support\Format::duration($day['total_ms']) }}{{ $day['is_complete'] === false ? ' (qisman)' : '' }}</td></tr>
        @endforeach
    </table>
</details>
