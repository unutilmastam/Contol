@extends('layout')
@section('title', 'Kirish')
@section('content')
<form class="card narrow" method="post" action="/login">
    @csrf
    <h1>SMY Family Monitor</h1>
    <p class="sub">Ota-ona paneli</p>
    <label for="email">Email</label>
    <input id="email" name="email" type="email" value="{{ old('email') }}" autocomplete="username" required autofocus>
    <label for="password">Parol</label>
    <input id="password" name="password" type="password" autocomplete="current-password" required>
    <label><input type="checkbox" name="remember" value="1">Bu qurilmada eslab qolish</label>
    <button>Kirish</button>
</form>
@endsection
