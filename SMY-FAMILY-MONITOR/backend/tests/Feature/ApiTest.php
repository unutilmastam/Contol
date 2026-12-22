<?php

namespace Tests\Feature;

use App\Models\AppUsageSession;
use App\Models\Device;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use Tests\TestCase;

class ApiTest extends TestCase
{
    use RefreshDatabase;

    private const T0 = '2026-03-10 06:00:00'; // UTC, Toshkentda 11:00

    protected function setUp(): void
    {
        parent::setUp();
        $this->travelTo(self::T0);
    }

    private function as(string $token): static
    {
        $this->app['auth']->forgetGuards();

        return $this->withToken($token);
    }

    private function parentToken(?User $user = null): array
    {
        $user ??= User::factory()->create();
        $token = $this->postJson('/api/v1/auth/login', ['email' => $user->email, 'password' => 'password'])->assertOk()->json('token');

        return [$user, $token];
    }

    private function pairDevice(string $parentToken, ?string $uuid = null): array
    {
        $code = $this->as($parentToken)->postJson('/api/v1/devices/pairing-codes', ['device_name' => 'Telefon'])->assertCreated()->json('code');
        $response = $this->pairRequest($code, $uuid)->assertCreated();

        return [$response->json('device_id'), $response->json('token'), $code];
    }

    private function pairRequest(string $code, ?string $uuid = null)
    {
        return $this->postJson('/api/v1/devices/pair', [
            'code' => $code, 'device_uuid' => $uuid ?? (string) Str::uuid(), 'model' => 'Test',
            'android_version' => '15', 'sdk_int' => 35, 'timezone' => 'Asia/Tashkent',
        ]);
    }

    private function usagePayload(array $override = []): array
    {
        $start = now()->subHour()->getTimestampMs() + 123;

        return array_merge([
            'batch_id' => (string) Str::uuid(),
            'applications' => [['package_name' => 'com.a', 'app_name' => 'A ilova', 'version_name' => '1', 'is_system' => false, 'is_installed' => true]],
            'sessions' => [['package_name' => 'com.a', 'started_at' => $start, 'ended_at' => $start + 60000]],
            'daily' => [['package_name' => 'com.a', 'date' => '2026-03-10', 'total_ms' => 60000, 'first_used_at' => $start, 'last_used_at' => $start + 60000, 'is_complete' => true]],
        ], $override);
    }

    private function statusPayload(array $override = []): array
    {
        return array_merge(['timezone' => 'Asia/Tashkent', 'pending_count' => 0, 'last_error' => null, 'modules' => [
            ['module' => 'usage', 'status' => 'ACTIVE', 'granted' => true],
            ['module' => 'calls', 'status' => 'PERMISSION_REQUIRED', 'granted' => false, 'detail' => 'Ruxsat berilmagan'],
        ]], $override);
    }

    public function test_every_route_requires_authentication(): void
    {
        foreach (['devices', 'devices/1', 'usage/today', 'usage/history', 'usage/top-apps', 'calls/history', 'messages/metadata', 'device/permissions'] as $path) {
            $this->getJson("/api/v1/$path")->assertUnauthorized();
        }
        foreach (['auth/logout', 'devices/1/revoke', 'devices/pairing-codes', 'usage/sync', 'calls/sync', 'messages/sync', 'sync/status'] as $path) {
            $this->postJson("/api/v1/$path")->assertUnauthorized();
        }
        $this->deleteJson('/api/v1/devices/1')->assertUnauthorized();
    }

    public function test_login_logout_and_rate_limit(): void
    {
        [$user, $token] = $this->parentToken();
        $this->as($token)->getJson('/api/v1/devices')->assertOk();
        $this->as($token)->postJson('/api/v1/auth/logout')->assertNoContent();
        $this->as($token)->getJson('/api/v1/devices')->assertUnauthorized();

        for ($i = 0; $i < 4; $i++) {
            $this->postJson('/api/v1/auth/login', ['email' => $user->email, 'password' => 'xato'])->assertUnauthorized();
        }
        $this->postJson('/api/v1/auth/login', ['email' => $user->email, 'password' => 'password'])->assertTooManyRequests();
        $this->assertDatabaseHas('audit_logs', ['action' => 'login.failed', 'user_id' => $user->id]);
    }

    public function test_pairing_code_is_single_use_and_expires(): void
    {
        [, $parent] = $this->parentToken();
        [, , $code] = $this->pairDevice($parent);
        $this->pairRequest($code)->assertUnprocessable()->assertJson(['code' => 'INVALID_PAIRING_CODE']);

        $code = $this->as($parent)->postJson('/api/v1/devices/pairing-codes', ['device_name' => 'B'])->json('code');
        $this->assertDatabaseMissing('device_pairing_codes', ['code_hash' => $code]);
        $this->travel(11)->minutes();
        $this->pairRequest($code)->assertUnprocessable();
    }

    public function test_code_accepts_dash_and_lower_case(): void
    {
        [, $parent] = $this->parentToken();
        $code = $this->as($parent)->postJson('/api/v1/devices/pairing-codes', ['device_name' => 'B'])->json('code');
        $this->pairRequest(strtolower(substr($code, 0, 4).'-'.substr($code, 4)))->assertCreated();
    }

    public function test_repairing_same_phone_keeps_history_and_invalidates_old_token(): void
    {
        [, $parent] = $this->parentToken();
        $uuid = (string) Str::uuid();
        [$first, $oldToken] = $this->pairDevice($parent, $uuid);
        [$second, $newToken] = $this->pairDevice($parent, $uuid);
        $this->assertSame($first, $second);
        $this->as($oldToken)->postJson('/api/v1/sync/status', $this->statusPayload())->assertUnauthorized();
        $this->as($newToken)->postJson('/api/v1/sync/status', $this->statusPayload())->assertOk();
    }

    public function test_usage_sync_is_idempotent_and_reported(): void
    {
        [, $parent] = $this->parentToken();
        [$id, $device] = $this->pairDevice($parent);
        $payload = $this->usagePayload();

        for ($i = 0; $i < 3; $i++) {
            $this->as($device)->postJson('/api/v1/usage/sync', $payload)->assertOk()
                ->assertJson(['batch_id' => $payload['batch_id'], 'accepted' => ['sessions' => 1, 'daily' => 1], 'rejected' => []]);
        }
        $this->assertDatabaseCount('app_usage_sessions', 1);
        $this->assertDatabaseCount('daily_app_statistics', 1);
        $this->assertDatabaseCount('sync_logs', 1);

        $this->as($parent)->getJson("/api/v1/usage/today?device_id=$id")->assertOk()->assertJson([
            'date' => '2026-03-10', 'total_ms' => 60000,
            'apps' => [['app_name' => 'A ilova', 'total_ms' => 60000, 'first_used_at' => '2026-03-10T05:00:00.123Z']],
        ]);
        $history = $this->getJson("/api/v1/usage/history?device_id=$id&range=7d")->assertOk()->json('data');
        $this->assertCount(7, $history);
        $this->assertNull($history[0]['total_ms'], "ma'lumotsiz kun 0 emas, null bo'lishi kerak");
        $this->getJson("/api/v1/usage/top-apps?device_id=$id&limit=1")->assertOk()->assertJsonCount(1, 'data');
        $this->getJson("/api/v1/usage/history?device_id=$id&range=1y")->assertUnprocessable();
    }

    public function test_growing_session_extends_and_partial_day_never_shrinks_total(): void
    {
        [, $parent] = $this->parentToken();
        [, $device] = $this->pairDevice($parent);
        $payload = $this->usagePayload();
        $this->as($device)->postJson('/api/v1/usage/sync', $payload)->assertOk();

        $longer = $payload;
        $longer['sessions'][0]['ended_at'] += 30000;
        $longer['daily'][0]['total_ms'] = 90000;
        $this->as($device)->postJson('/api/v1/usage/sync', $longer)->assertOk();
        $partial = $payload;
        $partial['daily'][0]['total_ms'] = 10000;
        $partial['daily'][0]['is_complete'] = false;
        $this->as($device)->postJson('/api/v1/usage/sync', $partial)->assertOk();

        $this->assertDatabaseHas('daily_app_statistics', ['total_ms' => 90000, 'is_complete' => 1]);
        $session = AppUsageSession::sole();
        $this->assertEquals(90000, $session->started_at->diffInMilliseconds($session->ended_at));
    }

    public function test_bad_record_is_rejected_without_blocking_good_ones(): void
    {
        [, $parent] = $this->parentToken();
        [, $device] = $this->pairDevice($parent);
        $payload = $this->usagePayload();
        $payload['sessions'][] = ['package_name' => 'com.b', 'started_at' => now()->addDays(5)->getTimestampMs(), 'ended_at' => 5];
        $payload['sessions'][] = 'axlat';
        $this->as($device)->postJson('/api/v1/usage/sync', $payload)->assertOk()
            ->assertJson(['accepted' => ['sessions' => 1], 'rejected' => [['section' => 'sessions', 'index' => 1], ['section' => 'sessions', 'index' => 2]]]);
        $this->assertDatabaseHas('sync_logs', ['status' => 'PARTIAL', 'rejected_count' => 2]);

        $this->as($device)->postJson('/api/v1/usage/sync', $this->usagePayload(['sessions' => array_fill(0, 501, [])]))->assertUnprocessable();
    }

    public function test_calls_and_messages_are_encrypted_deduplicated_and_body_is_never_stored(): void
    {
        [, $parent] = $this->parentToken();
        [$id, $device] = $this->pairDevice($parent);
        $ts = now()->subHour()->getTimestampMs();
        for ($i = 0; $i < 2; $i++) {
            $this->as($device)->postJson('/api/v1/calls/sync', ['batch_id' => (string) Str::uuid(), 'calls' => [
                ['type' => 'missed', 'phone_number' => '+998901234567', 'timestamp' => $ts, 'duration_seconds' => 0],
                ['type' => 'incoming', 'phone_number' => null, 'timestamp' => $ts + 1, 'duration_seconds' => 12],
            ]])->assertOk()->assertJson(['accepted' => ['calls' => 2]]);
            $this->as($device)->postJson('/api/v1/messages/sync', ['batch_id' => (string) Str::uuid(), 'messages' => [
                ['direction' => 'incoming', 'address' => 'BANK', 'timestamp' => $ts, 'body' => 'maxfiy matn'],
            ]])->assertOk();
        }
        $this->assertDatabaseCount('call_logs', 2);
        $this->assertDatabaseCount('sms_metadata', 1);
        $this->assertStringNotContainsString('998901234567', json_encode(DB::table('call_logs')->get()));
        $this->assertStringNotContainsString('maxfiy', json_encode(DB::table('sms_metadata')->get()));

        $this->as($parent)->getJson("/api/v1/calls/history?device_id=$id")->assertOk()->assertJsonPath('data.1.phone_number', '+998901234567');
        $this->getJson("/api/v1/messages/metadata?device_id=$id")->assertOk()->assertJsonPath('data.0.address', 'BANK');
    }

    public function test_other_family_cannot_access_device(): void
    {
        [, $owner] = $this->parentToken();
        [$id] = $this->pairDevice($owner);
        [$stranger, $token] = $this->parentToken();

        $this->as($token)->getJson('/api/v1/devices')->assertOk()->assertJsonCount(0, 'data');
        $this->getJson("/api/v1/devices/$id")->assertNotFound();
        $this->postJson("/api/v1/devices/$id/revoke")->assertNotFound();
        $this->deleteJson("/api/v1/devices/$id")->assertNotFound();
        foreach (['usage/today', 'usage/history', 'usage/top-apps', 'calls/history', 'messages/metadata', 'device/permissions'] as $path) {
            $this->getJson("/api/v1/$path?device_id=$id")->assertNotFound();
        }
        $this->app['auth']->forgetGuards();
        $this->flushHeaders()->actingAs($stranger, 'web');
        foreach (['', '/usage', '/calls', '/messages', '/status'] as $page) {
            $this->get("/devices/$id$page")->assertNotFound();
        }
        $this->post("/devices/$id/revoke")->assertNotFound();
        $this->delete("/devices/$id")->assertNotFound();
        $this->assertNull(Device::find($id)->revoked_at);
    }

    public function test_parent_and_device_tokens_are_not_interchangeable(): void
    {
        [, $parent] = $this->parentToken();
        [$id, $device] = $this->pairDevice($parent);
        $this->as($parent)->postJson('/api/v1/usage/sync', $this->usagePayload())->assertForbidden();
        $this->as($device)->getJson('/api/v1/devices')->assertForbidden();
        $this->as($device)->getJson("/api/v1/calls/history?device_id=$id")->assertForbidden();
    }

    public function test_revoked_device_is_blocked_with_distinct_code(): void
    {
        [, $parent] = $this->parentToken();
        [$id, $device] = $this->pairDevice($parent);
        $this->as($parent)->postJson("/api/v1/devices/$id/revoke")->assertOk();
        $this->as($device)->postJson('/api/v1/usage/sync', $this->usagePayload())->assertForbidden()->assertJson(['code' => 'DEVICE_REVOKED']);
        $this->assertDatabaseCount('app_usage_sessions', 0);
    }

    public function test_delete_removes_all_data_and_tokens(): void
    {
        [, $parent] = $this->parentToken();
        [$id, $device] = $this->pairDevice($parent);
        $this->as($device)->postJson('/api/v1/usage/sync', $this->usagePayload())->assertOk();
        $this->as($parent)->deleteJson("/api/v1/devices/$id")->assertNoContent();
        foreach (['devices', 'app_usage_sessions', 'daily_app_statistics', 'installed_applications', 'sync_logs'] as $table) {
            $this->assertDatabaseCount($table, 0);
        }
        $this->as($device)->postJson('/api/v1/usage/sync', $this->usagePayload())->assertUnauthorized();
        $this->assertDatabaseHas('audit_logs', ['action' => 'device.deleted', 'device_id' => $id]);
    }

    public function test_device_token_is_renewed_before_expiry_and_expires(): void
    {
        [, $parent] = $this->parentToken();
        [, $device] = $this->pairDevice($parent);
        $this->as($device)->postJson('/api/v1/sync/status', $this->statusPayload())->assertOk()->assertJsonMissingPath('renewed_token');

        $this->travel(61)->days();
        $new = $this->as($device)->postJson('/api/v1/sync/status', $this->statusPayload())->assertOk()->json('renewed_token');
        $this->as($device)->postJson('/api/v1/sync/status', $this->statusPayload())->assertOk();
        $this->travel(30)->days();
        $this->as($device)->postJson('/api/v1/sync/status', $this->statusPayload())->assertUnauthorized();
        $this->as($new)->postJson('/api/v1/sync/status', $this->statusPayload())->assertOk();
    }

    public function test_status_reflects_reality(): void
    {
        [, $parent] = $this->parentToken();
        [$id, $device] = $this->pairDevice($parent);
        $status = fn () => $this->as($parent)->getJson("/api/v1/devices/$id")->json('data.status');

        $this->assertSame('SYNC_PENDING', $status());
        $this->as($device)->postJson('/api/v1/usage/sync', $this->usagePayload())->assertOk();
        $this->as($device)->postJson('/api/v1/sync/status', $this->statusPayload())->assertOk();
        $this->assertSame('ACTIVE', $status());
        $this->as($device)->postJson('/api/v1/sync/status', $this->statusPayload(['pending_count' => 4, 'last_error' => 'HTTP 500']))->assertOk();
        $this->assertSame('SYNC_FAILED', $status());
        $this->as($parent)->getJson("/api/v1/device/permissions?device_id=$id")->assertOk()->assertJsonPath('data.0.status', 'PERMISSION_REQUIRED');
        $this->travel(46)->minutes();
        $this->assertSame('OFFLINE', $status());
    }
}
