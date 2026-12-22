@extends('layout')
@section('title', $device->name)
@section('content')
@include('partials.device-head')
<section class="card">
    <h2>Bugun ilovalarda o'tkazilgan vaqt</h2>
    <div class="big">{{ App\Support\Format::duration($today['total_ms']) }}</div>
    @if ($today['is_complete'] === false)<p class="sub">Kunning faqat bir qismi uchun ma'lumot bor.</p>@endif
</section>
<section class="card">
    <h2>Bugun eng ko'p ishlatilgan ilovalar</h2>
    @include('partials.apps', ['apps' => $apps])
</section>
<section class="card">
    <h2>Oxirgi 7 kun</h2>
    @include('partials.days', ['days' => $week])
</section>
<section class="card">
    <h2>Ruxsatlar</h2>
    @include('partials.permissions')
</section>
@endsection
