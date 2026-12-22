<?php

return [
    'setup_key' => env('SETUP_KEY'),
    'force_https' => env('FORCE_HTTPS', env('APP_ENV', 'production') === 'production'),

    // Qurilma shu muddatdan ko'p aloqaga chiqmasa OFFLINE hisoblanadi (3 ta sinxronizatsiya oralig'i).
    'online_minutes' => 45,

    'pairing_code_minutes' => 10,
    'parent_token_days' => 7,
    'device_token_days' => 90,
    'device_token_renew_days' => 30,

    'max_batch' => 500,
    'sync_log_days' => 90,
];
