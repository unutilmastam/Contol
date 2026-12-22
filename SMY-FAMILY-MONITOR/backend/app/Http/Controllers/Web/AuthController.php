<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\AuditLog;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;

class AuthController extends Controller
{
    public function show()
    {
        return view('login');
    }

    public function login(Request $request)
    {
        $credentials = $request->validate(['email' => 'required|email', 'password' => 'required|string']);

        if (! Auth::attempt($credentials, $request->boolean('remember'))) {
            AuditLog::record('login.failed', User::where('email', $credentials['email'])->value('id'), null, ['via' => 'web']);

            return back()->withInput($request->only('email'))->withErrors(['email' => "Email yoki parol noto'g'ri."]);
        }
        $request->session()->regenerate();
        AuditLog::record('login.success', Auth::id(), null, ['via' => 'web']);

        return redirect()->intended('/');
    }

    public function logout(Request $request)
    {
        AuditLog::record('logout', Auth::id(), null, ['via' => 'web']);
        Auth::logout();
        $request->session()->invalidate();
        $request->session()->regenerateToken();

        return redirect('/login');
    }
}
