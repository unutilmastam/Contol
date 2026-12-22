<?php

namespace App\Http\Controllers\Web;

use App\Http\Controllers\Controller;
use App\Models\AuditLog;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Artisan;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;
use Illuminate\Validation\Rules\Password;
use PDOException;

/**
 * SSH siz (cPanel) hosting uchun birinchi o'rnatish: jadvallarni yaratadi va birinchi akkauntni ochadi.
 * Faqat SETUP_KEY bilan va birorta ham akkaunt bo'lmaganda ishlaydi, keyin butunlay yopiladi.
 */
class SetupController extends Controller
{
    public function show()
    {
        abort_unless(config('smy.setup_key'), 404);

        return view('setup', ['dbError' => $this->databaseError()]);
    }

    public function store(Request $request)
    {
        abort_unless(config('smy.setup_key'), 404);
        if ($error = $this->databaseError()) {
            return back()->withErrors(['database' => $error]);
        }

        $data = $request->validate([
            'setup_key' => 'required|string',
            'name' => 'required|string|max:255',
            'email' => 'required|email|max:255',
            'password' => ['required', 'confirmed', Password::min(10)->letters()->numbers()],
        ]);
        if (! hash_equals(config('smy.setup_key'), $data['setup_key'])) {
            return back()->withInput($request->except(['password', 'password_confirmation', 'setup_key']))
                ->withErrors(['setup_key' => "O'rnatish kaliti noto'g'ri."]);
        }

        Artisan::call('migrate', ['--force' => true]);
        $user = User::create($data);
        AuditLog::record('parent.created', $user->id, null, ['via' => 'setup']);

        return redirect('/login')->with('notice', "O'rnatish tugadi. Endi kiring.");
    }

    private function databaseError(): ?string
    {
        try {
            DB::connection()->getPdo();
        } catch (PDOException $e) {
            report($e);

            return "Ma'lumotlar bazasiga ulanib bo'lmadi. .env faylidagi DB_DATABASE, DB_USERNAME va DB_PASSWORD qiymatlarini tekshiring.";
        }
        abort_if(Schema::hasTable('users') && User::exists(), 404);

        return null;
    }
}
