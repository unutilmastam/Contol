<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\AuditLog;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;

class AuthController extends Controller
{
    public function login(Request $request)
    {
        $credentials = $request->validate(['email' => 'required|email', 'password' => 'required|string']);

        if (! Auth::guard('web')->validate($credentials)) {
            AuditLog::record('login.failed', User::where('email', $credentials['email'])->value('id'), null, ['via' => 'api']);

            return response()->json(['message' => "Email yoki parol noto'g'ri."], 401);
        }
        $user = Auth::guard('web')->getLastAttempted();
        $expires = now()->addDays(config('smy.parent_token_days'));
        AuditLog::record('login.success', $user->id, null, ['via' => 'api']);

        return [
            'token' => $user->createToken('parent-api', ['parent'], $expires)->plainTextToken,
            'expires_at' => $expires->toIso8601ZuluString(),
            'user' => $user->only(['id', 'name', 'email', 'timezone']),
        ];
    }

    public function logout(Request $request)
    {
        $request->user()->currentAccessToken()->delete();
        AuditLog::record('logout', $request->user()->id, null, ['via' => 'api']);

        return response()->noContent();
    }
}
