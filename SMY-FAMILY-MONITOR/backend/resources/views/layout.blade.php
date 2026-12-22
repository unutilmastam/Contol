<!DOCTYPE html>
<html lang="uz">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="robots" content="noindex, nofollow">
    <title>@yield('title') · SMY Family Monitor</title>
    <link rel="stylesheet" href="/css/app.css?v=2">
    <script src="/js/app.js?v=1" defer></script>
</head>
<body>
@auth
    <header class="top"><div>
        <a class="brand" href="/">SMY Family Monitor</a>
        <a href="/settings">Sozlamalar</a>
        <form class="inline" method="post" action="/logout">@csrf<button class="plain">Chiqish</button></form>
    </div></header>
@endauth
<main>
    @if (session('notice'))<div class="card notice" role="status">{{ session('notice') }}</div>@endif
    @if ($errors->any())
        <div class="card error" role="alert">@foreach ($errors->all() as $error)<div>{{ $error }}</div>@endforeach</div>
    @endif
    @yield('content')
</main>
</body>
</html>
