@extends('layout')
@section('title', "Qo'ng'iroqlar")
@section('content')
@include('partials.device-head')
<section class="card">
    <h2>Qo'ng'iroqlar tarixi</h2>
    @include('partials.permission')
    @if ($calls->isEmpty())
        <p class="sub">Yozuvlar yo'q.</p>
    @else
        <div class="scroll"><table class="stack">
            <tr><th>Raqam</th><th>Turi</th><th>Vaqti</th><th class="num">Davomiyligi</th></tr>
            @foreach ($calls as $call)
                <tr><td>{{ $call->phone_number ?? 'Yashirin raqam' }}</td>
                    <td>{{ ['incoming' => 'Kiruvchi', 'outgoing' => 'Chiquvchi', 'missed' => "O'tkazib yuborilgan", 'rejected' => 'Rad etilgan', 'blocked' => 'Bloklangan', 'voicemail' => 'Ovozli pochta', 'other' => 'Boshqa'][$call->type] }}</td>
                    <td class="when" data-l="Vaqti">{{ App\Support\Format::time($call->event_timestamp) }}</td>
                    <td class="num" data-l="Davomiyligi">{{ $call->duration_seconds ? App\Support\Format::duration($call->duration_seconds * 1000) : '—' }}</td></tr>
            @endforeach
        </table></div>
        @include('partials.pager', ['items' => $calls])
    @endif
</section>
@endsection
