<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\AuditLog;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;
use Illuminate\Validation\Rules\Password;

class SettingsController extends Controller
{
    public function show(Request $request)
    {
        return view('settings', [
            'user' => $request->user(),
            'audit' => AuditLog::where('user_id', $request->user()->id)->orderByDesc('id')->limit(50)->get(),
        ]);
    }

    public function profile(Request $request)
    {
        $request->user()->update($request->validate([
            'name' => 'required|string|max:255',
            'timezone' => 'required|timezone:all',
        ]));

        return back()->with('notice', 'Saqlandi.');
    }

    public function password(Request $request)
    {
        $data = $request->validate([
            'current_password' => 'required|current_password:web',
            'password' => ['required', 'confirmed', Password::min(10)->letters()->numbers()],
        ]);
        $user = $request->user();
        // Parol xeshi o'zgargani uchun auth.session boshqa brauzerlarni chiqarib yuboradi; API tokenlar ham o'chiriladi
        $user->forceFill(['password' => $data['password'], 'remember_token' => null])->save();
        $user->tokens()->delete();
        Auth::login($user);
        $request->session()->regenerate();
        AuditLog::record('password.changed', $user->id);

        return back()->with('notice', 'Parol almashtirildi.');
    }
}
