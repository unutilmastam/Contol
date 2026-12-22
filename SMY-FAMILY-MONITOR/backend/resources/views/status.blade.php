@extends('layout')
@section('title', 'Qurilma holati')
@section('content')
@include('partials.device-head')
<section class="card">
    <h2>Qurilma</h2>
    <dl>
        <dt>Model</dt><dd>{{ trim($device->manufacturer.' '.$device->model) ?: '—' }}</dd>
        <dt>Android</dt><dd>{{ $device->android_version ?? '—' }}@if ($device->sdk_int) (API {{ $device->sdk_int }})@endif</dd>
        <dt>Ilova versiyasi</dt><dd>{{ $device->app_version ?? '—' }}</dd>
        <dt>Vaqt mintaqasi</dt><dd>{{ $device->timezone }}</dd>
        <dt>Ulangan</dt><dd>{{ App\Support\Format::time($device->paired_at) }}</dd>
        <dt>Oxirgi aloqa</dt><dd>{{ App\Support\Format::time($device->last_seen_at) }}</dd>
        <dt>Oxirgi sinxronizatsiya</dt><dd>{{ App\Support\Format::time($device->last_sync_at) }}</dd>
        <dt>Navbatda</dt><dd>{{ $device->pending_count }} ta yozuv</dd>
        <dt>Oxirgi xato</dt><dd>{{ $device->last_error ?? "Yo'q" }}</dd>
        <dt>Umumiy holat</dt><dd>@if ($device->isRevoked())<span class="pill critical">Uzilgan</span>@else @include('partials.pill', ['status' => $device->syncStatus()]) @endif</dd>
    </dl>
</section>
<section class="card"><h2>Ruxsatlar</h2>@include('partials.permissions')</section>
<section class="card">
    <h2>Oxirgi sinxronizatsiyalar</h2>
    @if ($logs->isEmpty())<p class="sub">Hali sinxronizatsiya bo'lmagan.</p>
    @else<div class="scroll"><table>
        <tr><th>Vaqti</th><th>Turi</th><th>Natija</th><th class="num">Qabul qilindi</th></tr>
        @foreach ($logs as $log)
            <tr><td class="when">{{ App\Support\Format::time($log->created_at) }}</td>
                <td>{{ App\Support\Format::module($log->type) }}</td>
                <td>@if ($log->status === 'OK')<span class="pill good">Saqlandi</span>
                    @elseif ($log->status === 'PARTIAL')<span class="pill warning">Qisman, {{ $log->rejected_count }} ta rad etildi</span>
                    @else<span class="pill critical">Xato</span>@endif
                    @if ($log->message)<div class="sub">{{ $log->message }}</div>@endif</td>
                <td class="num">{{ $log->status === 'SYNC_FAILED' ? '—' : $log->accepted_count }}</td></tr>
        @endforeach
    </table></div>@endif
</section>
<section class="card">
    <h2>Boshqarish</h2>
    @unless ($device->isRevoked())
        <p>Uzilgan qurilma ma'lumot yubora olmaydi. Yig'ilgan ma'lumotlar saqlanib qoladi. Qayta ulash uchun yangi kod kerak.</p>
        <form method="post" action="/devices/{{ $device->id }}/revoke" data-confirm="Qurilma uzilsinmi?">@csrf<button class="plain">Qurilmani uzish</button></form>
    @endunless
    <p style="margin-top: 1.5rem">O'chirilganda qurilma va undan yig'ilgan hamma ma'lumot butunlay yo'qoladi.</p>
    <form method="post" action="/devices/{{ $device->id }}" data-confirm="Barcha ma'lumotlar butunlay o'chirilsinmi? Buni qaytarib bo'lmaydi.">@csrf @method('DELETE')<button class="danger">Barcha ma'lumotlarni o'chirish</button></form>
</section>
@endsection
