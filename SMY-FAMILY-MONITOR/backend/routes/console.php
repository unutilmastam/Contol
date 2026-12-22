<?php

use App\Models\AuditLog;
use App\Models\DevicePairingCode;
use App\Models\SyncLog;
use App\Models\User;
use Illuminate\Support\Facades\Artisan;
use Illuminate\Support\Facades\Schedule;
use Illuminate\Support\Facades\Validator;
use Illuminate\Validation\Rules\Password;

Artisan::command('parent:create {name} {email}', function () {
    $input = $this->arguments() + ['password' => $this->secret('Parol (kamida 10 belgi, harf va raqam)')];
    $validator = Validator::make($input, [
        'name' => 'required|string|max:255',
        'email' => 'required|email|max:255|unique:users',
        'password' => ['required', Password::min(10)->letters()->numbers()],
    ]);
    if ($validator->fails()) {
        foreach ($validator->errors()->all() as $error) {
            $this->error($error);
        }

        return 1;
    }
    $user = User::create($validator->validated());
    AuditLog::record('parent.created', $user->id, null, ['via' => 'console']);
    $this->info('Akkaunt yaratildi.');
})->purpose('Yangi ota-ona akkauntini yaratish');

Artisan::command('smy:prune', function () {
    SyncLog::where('created_at', '<', now()->subDays(config('smy.sync_log_days')))->delete();
    DevicePairingCode::where('expires_at', '<', now()->subDay())->delete();
    $this->call('sanctum:prune-expired', ['--hours' => 24]);
})->purpose('Eskirgan texnik yozuvlarni tozalash');

Schedule::command('smy:prune')->daily();
