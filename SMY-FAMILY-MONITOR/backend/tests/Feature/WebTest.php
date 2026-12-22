<?php

namespace Tests\Feature;

use App\Models\Device;
use App\Models\User;
use App\Services\PairingService;
use App\Services\SyncService;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Str;
use Tests\TestCase;

class WebTest extends TestCase
{
    use RefreshDatabase;

    private function device(User $user): Device
    {
        $code = app(PairingService::class)->createCode($user, 'Telefon')['code'];

        return app(PairingService::class)->pair($code, ['device_uuid' => (string) Str::uuid(), 'timezone' => 'Asia/Tashkent'])['device'];
    }

    public function test_guest_is_redirected_and_login_works(): void
    {
        $user = User::factory()->create();
        $this->get('/')->assertRedirect('/login');
        $this->post('/login', ['email' => $user->email, 'password' => 'xato'])->assertSessionHasErrors('email');
        $this->post('/login', ['email' => $user->email, 'password' => 'password'])->assertRedirect('/');
        $this->get('/')->assertOk()->assertSee('Hali qurilma ulanmagan');
    }

    public function test_pages_say_when_there_is_no_data(): void
    {
        $user = User::factory()->create();
        $device = $this->device($user);
        $this->actingAs($user);
        $this->get("/devices/$device->id")->assertOk()->assertSee("Ma'lumot yo'q")->assertSee('Qurilma hali holat yubormagan');
        foreach (['usage', 'usage?range=30d', 'calls', 'messages', 'status'] as $page) {
            $this->get("/devices/$device->id/$page")->assertOk();
        }
    }

    public function test_times_are_shown_in_parent_timezone_and_names_are_escaped(): void
    {
        $this->travelTo('2026-03-10 06:00:00');
        $user = User::factory()->create(['timezone' => 'America/New_York']);
        $device = $this->device($user);
        $ts = now()->subHour()->getTimestampMs();
        app(SyncService::class)->calls($device, (string) Str::uuid(), [
            ['type' => 'missed', 'phone_number' => '<script>x</script>', 'timestamp' => $ts, 'duration_seconds' => 0],
        ]);
        $this->actingAs($user)->get("/devices/$device->id/calls")->assertOk()
            ->assertSee('10.03.2026 01:00')->assertDontSee('<script>x', false);
    }

    public function test_pairing_revoke_delete_through_panel(): void
    {
        $user = User::factory()->create();
        $device = $this->device($user);
        $this->actingAs($user);
        config(['session.driver' => 'file']);
        $this->followingRedirects()->post('/pairing-codes', ['device_name' => 'X'])->assertOk()->assertSee('Ulash kodi');
        $this->post("/devices/$device->id/revoke")->assertRedirect();
        $this->assertTrue($device->fresh()->isRevoked());
        $this->delete("/devices/$device->id")->assertRedirect('/');
        $this->assertModelMissing($device);
    }

    public function test_password_change_revokes_api_tokens(): void
    {
        $user = User::factory()->create();
        $user->createToken('x');
        $this->actingAs($user)->post('/settings/password', ['current_password' => 'xato', 'password' => 'yangiparol12', 'password_confirmation' => 'yangiparol12'])->assertSessionHasErrors();
        $this->post('/settings/password', ['current_password' => 'password', 'password' => 'yangiparol12', 'password_confirmation' => 'yangiparol12'])->assertSessionHasNoErrors();
        $this->assertSame(0, $user->tokens()->count());
        $this->get('/settings')->assertOk();
    }

    public function test_setup_needs_key_and_closes_after_first_account(): void
    {
        $this->get('/setup')->assertNotFound();
        config(['smy.setup_key' => 'kalit']);
        $this->get('/setup')->assertOk();
        $data = ['name' => 'Ota', 'email' => 'ota@example.com', 'password' => 'parol12345', 'password_confirmation' => 'parol12345'];
        $this->post('/setup', $data + ['setup_key' => 'xato'])->assertSessionHasErrors('setup_key');
        $this->assertDatabaseCount('users', 0);
        $this->post('/setup', $data + ['setup_key' => 'kalit'])->assertRedirect('/login');
        $this->get('/setup')->assertNotFound();
        $this->post('/setup', $data + ['setup_key' => 'kalit'])->assertNotFound();
    }

    public function test_plain_http_is_refused_when_https_is_forced(): void
    {
        config(['smy.force_https' => true]);
        $this->postJson('http://localhost/api/v1/auth/login')->assertForbidden();
        $this->get('http://localhost/login')->assertRedirect('https://localhost/login');
        $this->get('https://localhost/login')->assertOk()->assertHeader('Strict-Transport-Security');
    }
}
