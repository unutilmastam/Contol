<?php

namespace App\Http\Middleware;

use App\Models\User;
use Closure;
use Illuminate\Http\Request;

class EnsureParent
{
    public function handle(Request $request, Closure $next)
    {
        abort_unless($request->user() instanceof User, 403, 'Faqat ota-ona akkaunti uchun.');

        return $next($request);
    }
}
