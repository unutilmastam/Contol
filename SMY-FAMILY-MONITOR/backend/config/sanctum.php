<?php

return [
    'stateful' => [],
    // API faqat Bearer token bilan ishlaydi, veb-sessiya orqali emas.
    'guard' => [],
    'expiration' => null, // har bir token o'z expires_at qiymatiga ega
    'token_prefix' => env('SANCTUM_TOKEN_PREFIX', ''),
];
