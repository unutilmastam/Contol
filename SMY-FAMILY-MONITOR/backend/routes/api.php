<?php

use App\Http\Controllers\Api\AuthController;
use App\Http\Controllers\Api\DeviceController;
use App\Http\Controllers\Api\DeviceSyncController;
use App\Http\Controllers\Api\ReportController;
use Illuminate\Support\Facades\Route;

// Prefiks: /api/v1

Route::post('auth/login', [AuthController::class, 'login'])->middleware('throttle:login');
// Bu so'rovda bir martalik kodning o'zi hisob ma'lumoti vazifasini bajaradi
Route::post('devices/pair', [DeviceController::class, 'pair'])->middleware('throttle:pair');

Route::middleware(['auth:sanctum', 'throttle:api'])->group(function () {
    Route::middleware('parent')->group(function () {
        Route::post('auth/logout', [AuthController::class, 'logout']);

        Route::get('devices', [DeviceController::class, 'index']);
        Route::post('devices/pairing-codes', [DeviceController::class, 'createPairingCode']);
        Route::get('devices/{id}', [DeviceController::class, 'show'])->whereNumber('id');
        Route::post('devices/{id}/revoke', [DeviceController::class, 'revoke'])->whereNumber('id');
        Route::delete('devices/{id}', [DeviceController::class, 'destroy'])->whereNumber('id');

        Route::get('usage/today', [ReportController::class, 'today']);
        Route::get('usage/history', [ReportController::class, 'history']);
        Route::get('usage/top-apps', [ReportController::class, 'topApps']);
        Route::get('calls/history', [ReportController::class, 'calls']);
        Route::get('messages/metadata', [ReportController::class, 'messages']);
        Route::get('device/permissions', [ReportController::class, 'permissions']);
    });

    Route::middleware('device')->group(function () {
        Route::post('usage/sync', [DeviceSyncController::class, 'usage']);
        Route::post('calls/sync', [DeviceSyncController::class, 'calls']);
        Route::post('messages/sync', [DeviceSyncController::class, 'messages']);
        Route::post('sync/status', [DeviceSyncController::class, 'status']);
    });
});
