<?php

use App\Http\Controllers\Web\AuthController;
use App\Http\Controllers\Web\DashboardController;
use App\Http\Controllers\Web\DeviceController;
use App\Http\Controllers\Web\SettingsController;
use App\Http\Controllers\Web\SetupController;
use Illuminate\Support\Facades\Route;

Route::get('setup', [SetupController::class, 'show']);
Route::post('setup', [SetupController::class, 'store'])->middleware('throttle:setup');

Route::middleware('guest')->group(function () {
    Route::get('login', [AuthController::class, 'show'])->name('login');
    Route::post('login', [AuthController::class, 'login'])->middleware('throttle:login');
});

Route::middleware(['auth', 'auth.session'])->group(function () {
    Route::post('logout', [AuthController::class, 'logout']);

    Route::get('/', [DeviceController::class, 'index']);
    Route::post('pairing-codes', [DeviceController::class, 'createPairingCode']);
    Route::post('devices/{id}/revoke', [DeviceController::class, 'revoke'])->whereNumber('id');
    Route::delete('devices/{id}', [DeviceController::class, 'destroy'])->whereNumber('id');

    Route::controller(DashboardController::class)->prefix('devices/{id}')->whereNumber('id')->group(function () {
        Route::get('/', 'overview');
        Route::get('usage', 'usage');
        Route::get('calls', 'calls');
        Route::get('messages', 'messages');
        Route::get('status', 'status');
    });

    Route::get('settings', [SettingsController::class, 'show']);
    Route::post('settings/profile', [SettingsController::class, 'profile']);
    Route::post('settings/password', [SettingsController::class, 'password']);
});
