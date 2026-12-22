@if (! $permission)
    <p class="sub">Qurilma bu modul holatini hali yubormagan.</p>
@elseif ($permission->status !== App\Enums\ModuleStatus::Active)
    <p>@include('partials.pill', ['status' => $permission->status]) {{ $permission->detail }}</p>
@endif
