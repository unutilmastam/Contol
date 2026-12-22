@extends('layout')
@section('title', 'Qurilmalar')
@section('content')
@if ($pairing = session('pairing'))
    <section class="card notice">
        <h2>Ulash kodi</h2>
        <div class="code">{{ substr($pairing['code'], 0, 4) }}-{{ substr($pairing['code'], 4) }}</div>
        <p>Bolaning telefonidagi SMY Family Monitor ilovasiga shu kodni va server manzilini kiriting:</p>
        <p><strong>{{ request()->getSchemeAndHttpHost() }}</strong></p>
        <p class="sub">Kod bir marta ishlaydi, {{ App\Support\Format::time(Carbon\CarbonImmutable::parse($pairing['expires_at'])) }} gacha amal qiladi va qayta ko'rsatilmaydi.</p>
    </section>
@endif
<h1>Qurilmalar</h1>
@forelse ($devices as $device)
    <a class="card device" href="/devices/{{ $device->id }}">
        <div class="row">
            <strong>{{ $device->name }}</strong>
            @if ($device->isRevoked())<span class="pill critical">Uzilgan</span>
            @else @include('partials.pill', ['status' => $device->syncStatus()]) @endif
        </div>
        <div class="sub">{{ $device->manufacturer }} {{ $device->model }}</div>
        <div class="row">
            <span>Bugun: <strong>{{ App\Support\Format::duration($today[$device->id]) }}</strong></span>
            <span class="sub">Sinxronizatsiya: {{ App\Support\Format::ago($device->last_sync_at) }}</span>
        </div>
    </a>
@empty
    <p>Hali qurilma ulanmagan. Quyida kod oling va uni bolaning telefonidagi ilovaga kiriting.</p>
@endforelse
<form class="card" method="post" action="/pairing-codes">
    @csrf
    <h2>Yangi qurilma ulash</h2>
    <label for="device_name">Qurilma nomi</label>
    <input id="device_name" name="device_name" maxlength="100" placeholder="Masalan: Alining telefoni" required>
    <button>Ulash kodini olish</button>
</form>
@endsection
