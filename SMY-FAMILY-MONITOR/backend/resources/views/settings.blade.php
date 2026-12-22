@extends('layout')
@section('title', 'Sozlamalar')
@section('content')
<h1>Sozlamalar</h1>
<form class="card" method="post" action="/settings/profile">
    @csrf
    <h2>Profil</h2>
    <label for="name">Ism</label>
    <input id="name" name="name" value="{{ old('name', $user->name) }}" required>
    <label for="timezone">Vaqt mintaqasi</label>
    <select id="timezone" name="timezone">
        @foreach (timezone_identifiers_list() as $zone)<option @selected($zone === $user->timezone)>{{ $zone }}</option>@endforeach
    </select>
    <button>Saqlash</button>
</form>
<form class="card" method="post" action="/settings/password">
    @csrf
    <h2>Parolni almashtirish</h2>
    <label for="current_password">Hozirgi parol</label>
    <input id="current_password" name="current_password" type="password" autocomplete="current-password" required>
    <label for="password">Yangi parol (kamida 10 belgi, harf va raqam)</label>
    <input id="password" name="password" type="password" autocomplete="new-password" required>
    <label for="password_confirmation">Yangi parolni takrorlang</label>
    <input id="password_confirmation" name="password_confirmation" type="password" autocomplete="new-password" required>
    <button>Almashtirish</button>
</form>
<section class="card">
    <h2>Xavfsizlik jurnali</h2>
    <div class="scroll"><table>
        <tr><th>Vaqti</th><th>Amal</th><th>IP</th></tr>
        @foreach ($audit as $entry)
            <tr><td class="when">{{ App\Support\Format::time($entry->created_at) }}</td>
                <td>{{ ['login.success' => 'Tizimga kirildi', 'login.failed' => 'Kirishga muvaffaqiyatsiz urinish', 'logout' => 'Tizimdan chiqildi', 'pairing_code.created' => 'Ulash kodi yaratildi', 'device.paired' => 'Qurilma ulandi', 'device.revoked' => 'Qurilma uzildi', 'device.deleted' => "Qurilma o'chirildi", 'password.changed' => 'Parol almashtirildi', 'parent.created' => 'Akkaunt yaratildi'][$entry->action] ?? $entry->action }}</td>
                <td>{{ $entry->ip_address }}</td></tr>
        @endforeach
    </table></div>
</section>
@endsection
