@extends('layout')
@section('title', 'SMS')
@section('content')
@include('partials.device-head')
<section class="card">
    <h2>SMS ma'lumotlari</h2>
    <p class="sub">Faqat kim bilan va qachon yozishilgani ko'rsatiladi. SMS matni yig'ilmaydi. Telegram, WhatsApp va RCS xabarlari bu yerga kirmaydi.</p>
    @include('partials.permission')
    @if ($messages->isEmpty())
        <p class="sub">Yozuvlar yo'q.</p>
    @else
        <div class="scroll"><table class="stack">
            <tr><th>Raqam yoki nom</th><th>Yo'nalishi</th><th>Vaqti</th></tr>
            @foreach ($messages as $message)
                <tr><td>{{ $message->address ?? "Noma'lum" }}</td>
                    <td>{{ $message->direction === 'incoming' ? 'Kiruvchi' : 'Chiquvchi' }}</td>
                    <td class="when" data-l="Vaqti">{{ App\Support\Format::time($message->event_timestamp) }}</td></tr>
            @endforeach
        </table></div>
        @include('partials.pager', ['items' => $messages])
    @endif
</section>
@endsection
