@if ($permissions->isEmpty())
    <p class="sub">Qurilma hali holat yubormagan.</p>
@else
    <table>
        <tr><th>Modul</th><th>Holat</th></tr>
        @foreach ($permissions as $permission)
            <tr><td>{{ App\Support\Format::module($permission->module) }}</td>
                <td>@include('partials.pill', ['status' => $permission->status])
                    @if ($permission->detail)<div class="sub">{{ $permission->detail }}</div>@endif</td></tr>
        @endforeach
    </table>
    @unless ($device->isOnline())<p class="sub">Qurilma aloqada emas: bu oxirgi ma'lum holat ({{ App\Support\Format::time($permissions->max('reported_at')) }}).</p>@endunless
@endif
