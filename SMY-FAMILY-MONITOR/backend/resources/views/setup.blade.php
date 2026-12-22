@extends('layout')
@section('title', "O'rnatish")
@section('content')
<form class="card narrow" method="post" action="/setup">
    @csrf
    <h1>O'rnatish</h1>
    @if ($dbError)
        <p class="critical">{{ $dbError }}</p>
    @else
        <p class="sub">Baza ulandi. Jadvallar yaratiladi va sizning akkauntingiz ochiladi. Shundan keyin bu sahifa yopiladi.</p>
        <label for="setup_key">O'rnatish kaliti (.env faylidagi SETUP_KEY)</label>
        <input id="setup_key" name="setup_key" type="password" autocomplete="off" required>
        <label for="name">Ismingiz</label>
        <input id="name" name="name" value="{{ old('name') }}" required>
        <label for="email">Email</label>
        <input id="email" name="email" type="email" value="{{ old('email') }}" autocomplete="username" required>
        <label for="password">Parol (kamida 10 belgi, harf va raqam)</label>
        <input id="password" name="password" type="password" autocomplete="new-password" required>
        <label for="password_confirmation">Parolni takrorlang</label>
        <input id="password_confirmation" name="password_confirmation" type="password" autocomplete="new-password" required>
        <button>O'rnatish</button>
    @endif
</form>
@endsection
