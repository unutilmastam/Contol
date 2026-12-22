@php($path = request()->segment(3))
<div>
    <div class="row">
        <h1>{{ $device->name }}</h1>
        @if ($device->isRevoked())
            <span class="pill critical">Uzilgan</span>
        @elseif ($device->isOnline())
            <span class="pill good">Aloqada</span>
        @else
            <span class="pill muted">Aloqa yo'q</span>
        @endif
    </div>
    <p class="sub">Oxirgi sinxronizatsiya: {{ App\Support\Format::ago($device->last_sync_at) }}@if ($device->last_sync_at) ({{ App\Support\Format::time($device->last_sync_at) }})@endif</p>
</div>
<nav class="nav" aria-label="Qurilma bo'limlari">
    @foreach (['' => 'Umumiy', 'usage' => 'Ilovalar', 'calls' => "Qo'ng'iroqlar", 'messages' => 'SMS', 'status' => 'Holat'] as $slug => $label)
        <a href="/devices/{{ $device->id }}{{ $slug ? "/$slug" : '' }}" @if ((string) $path === $slug) aria-current="page" @endif>{{ $label }}</a>
    @endforeach
</nav>
