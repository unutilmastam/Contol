@extends('layout')
@section('title', 'Ilovalar')
@section('content')
@include('partials.device-head')
<nav class="nav" aria-label="Davr">
    @foreach (['today' => 'Bugun', 'yesterday' => 'Kecha', '7d' => '7 kun', '30d' => '30 kun'] as $key => $label)
        <a href="?range={{ $key }}" @if ($range === $key) aria-current="true" @endif>{{ $label }}</a>
    @endforeach
</nav>
@php($known = array_filter(array_column($days, 'total_ms'), fn ($v) => $v !== null))
<section class="card">
    <h2>Jami vaqt</h2>
    <div class="big">{{ App\Support\Format::duration($known ? array_sum($known) : null) }}</div>
    @if (count($days) > 1 && $known)
        <p class="sub">Kunlik o'rtacha: {{ App\Support\Format::duration(intdiv(array_sum($known), count($known))) }} ({{ count($known) }} kunlik ma'lumot asosida)</p>
    @endif
</section>
@if (count($days) > 1)
    <section class="card"><h2>Kunlar bo'yicha</h2>@include('partials.days')</section>
@endif
<section class="card">
    <h2>Ilovalar</h2>
    @if ($apps->isEmpty())
        <p class="sub">Bu davr uchun ma'lumot kelmagan.</p>
    @else
        <div class="scroll"><table class="stack">
            <tr><th>Ilova</th><th class="num">Vaqt</th><th>Birinchi</th><th>Oxirgi</th></tr>
            @foreach ($apps as $app)
                <tr><td>{{ $app['app_name'] }}@if ($app['app_name'] !== $app['package_name'])<div class="pkg">{{ $app['package_name'] }}</div>@endif</td>
                    <td class="num">{{ App\Support\Format::duration($app['total_ms']) }}</td>
                    <td class="when" data-l="Birinchi">{{ App\Support\Format::time($app['first_used_at']) }}</td>
                    <td class="when" data-l="Oxirgi">{{ App\Support\Format::time($app['last_used_at']) }}</td></tr>
            @endforeach
        </table></div>
        <p class="sub">Kunlar telefondagi vaqt ({{ $device->timezone }}) bo'yicha, soatlar sizning vaqtingiz ({{ auth()->user()->timezone }}) bo'yicha.</p>
    @endif
</section>
@endsection
