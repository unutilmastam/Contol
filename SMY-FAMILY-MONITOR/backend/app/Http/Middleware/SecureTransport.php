<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;

class SecureTransport
{
    public function handle(Request $request, Closure $next)
    {
        $force = config('smy.force_https');
        if ($force && ! $request->isSecure()) {
            return $request->is('api/*')
                ? response()->json(['message' => 'HTTPS talab qilinadi.'], 403)
                : redirect()->secure($request->getRequestUri(), $request->isMethod('GET') ? 301 : 303);
        }

        $response = $next($request);
        $response->headers->add([
            'X-Content-Type-Options' => 'nosniff',
            'X-Frame-Options' => 'DENY',
            'Referrer-Policy' => 'same-origin',
            'Content-Security-Policy' => "default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'",
            'Cache-Control' => 'no-store, private',
        ]);
        if ($force) {
            $response->headers->set('Strict-Transport-Security', 'max-age=31536000');
        }

        return $response;
    }
}
