@if ($apps->isEmpty())
    <p class="sub">Bu davr uchun ma'lumot kelmagan.</p>
@else
    @php($max = max(1, $apps->max('total_ms')))
    <ul class="apps">
        @foreach ($apps as $app)
            <li><div class="row"><span class="name">{{ $app['app_name'] }}</span><span class="value">{{ App\Support\Format::duration($app['total_ms']) }}</span></div>
                <div class="bar"><i style="width: {{ round($app['total_ms'] / $max * 100, 2) }}%"></i></div></li>
        @endforeach
    </ul>
@endif
