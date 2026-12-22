<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

// Barcha vaqtlar UTC. DATETIME(3) ishlatiladi: TIMESTAMP ulanish vaqt mintaqasiga bog'liq bo'lib qoladi.
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('devices', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->uuid('device_uuid');
            $table->string('name', 100);
            $table->string('manufacturer', 100)->nullable();
            $table->string('model', 100)->nullable();
            $table->string('android_version', 20)->nullable();
            $table->unsignedSmallInteger('sdk_int')->nullable();
            $table->string('app_version', 30)->nullable();
            $table->string('timezone', 64)->default('UTC');
            $table->unsignedInteger('pending_count')->default(0);
            $table->string('last_error', 500)->nullable();
            $table->dateTime('paired_at');
            $table->dateTime('last_seen_at')->nullable();
            $table->dateTime('last_sync_at')->nullable();
            $table->dateTime('revoked_at')->nullable();
            $table->timestamps();
            $table->unique(['user_id', 'device_uuid']);
            $table->index('created_at');
        });

        Schema::create('device_pairing_codes', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->char('code_hash', 64)->unique();
            $table->string('device_name', 100);
            $table->dateTime('expires_at')->index();
            $table->dateTime('used_at')->nullable();
            $table->timestamps();
            $table->index('created_at');
        });

        Schema::create('installed_applications', function (Blueprint $table) {
            $table->id();
            $table->foreignId('device_id')->constrained()->cascadeOnDelete();
            $table->string('package_name', 255);
            $table->string('app_name', 255);
            $table->string('version_name', 100)->nullable();
            $table->boolean('is_system')->default(false);
            $table->boolean('is_installed')->default(true);
            $table->timestamps();
            $table->unique(['device_id', 'package_name']);
            $table->index('package_name');
        });

        Schema::create('app_usage_sessions', function (Blueprint $table) {
            $table->id();
            $table->foreignId('device_id')->constrained()->cascadeOnDelete();
            $table->string('package_name', 255);
            $table->dateTime('started_at', 3);
            $table->dateTime('ended_at', 3);
            $table->timestamps();
            $table->unique(['device_id', 'package_name', 'started_at'], 'usage_session_unique');
            $table->index(['device_id', 'started_at']);
            $table->index('package_name');
            $table->index('created_at');
        });

        Schema::create('daily_app_statistics', function (Blueprint $table) {
            $table->id();
            $table->foreignId('device_id')->constrained()->cascadeOnDelete();
            // Bolaning telefonidagi mahalliy kun
            $table->date('usage_date');
            $table->string('package_name', 255);
            $table->unsignedInteger('total_ms');
            $table->dateTime('first_used_at', 3);
            $table->dateTime('last_used_at', 3);
            // false: Android bu kunning bir qismi uchun hodisalarni saqlamagan
            $table->boolean('is_complete')->default(true);
            $table->timestamps();
            $table->unique(['device_id', 'usage_date', 'package_name'], 'daily_stat_unique');
            $table->index('package_name');
            $table->index('created_at');
        });

        Schema::create('call_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('device_id')->constrained()->cascadeOnDelete();
            $table->char('event_hash', 64);
            $table->string('type', 20);
            $table->text('phone_number')->nullable(); // shifrlangan
            $table->dateTime('event_timestamp', 3);
            $table->unsignedInteger('duration_seconds');
            $table->timestamps();
            $table->unique(['device_id', 'event_hash']);
            $table->index(['device_id', 'event_timestamp']);
            $table->index('created_at');
        });

        Schema::create('sms_metadata', function (Blueprint $table) {
            $table->id();
            $table->foreignId('device_id')->constrained()->cascadeOnDelete();
            $table->char('event_hash', 64);
            $table->string('direction', 10);
            $table->text('address')->nullable(); // shifrlangan
            $table->dateTime('event_timestamp', 3);
            $table->timestamps();
            $table->unique(['device_id', 'event_hash']);
            $table->index(['device_id', 'event_timestamp']);
            $table->index('created_at');
        });

        Schema::create('sync_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('device_id')->constrained()->cascadeOnDelete();
            $table->uuid('batch_id')->nullable();
            $table->string('type', 20);
            $table->string('status', 20);
            $table->unsignedInteger('accepted_count')->default(0);
            $table->unsignedInteger('rejected_count')->default(0);
            $table->string('message', 500)->nullable();
            $table->timestamps();
            $table->unique(['device_id', 'batch_id']);
            $table->index('created_at');
        });

        Schema::create('device_permissions', function (Blueprint $table) {
            $table->id();
            $table->foreignId('device_id')->constrained()->cascadeOnDelete();
            $table->string('module', 20);
            $table->string('status', 30);
            $table->boolean('granted');
            $table->string('detail', 500)->nullable();
            $table->dateTime('reported_at');
            $table->timestamps();
            $table->unique(['device_id', 'module']);
        });

        Schema::create('audit_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->nullable()->constrained()->nullOnDelete();
            // FK yo'q: qurilma o'chirilgandan keyin ham yozuv saqlanadi
            $table->unsignedBigInteger('device_id')->nullable()->index();
            $table->string('action', 50);
            $table->string('ip_address', 45)->nullable();
            $table->json('meta')->nullable();
            $table->timestamp('created_at')->nullable()->index();
        });
    }

    public function down(): void
    {
        foreach (['audit_logs', 'device_permissions', 'sync_logs', 'sms_metadata', 'call_logs', 'daily_app_statistics',
            'app_usage_sessions', 'installed_applications', 'device_pairing_codes', 'devices'] as $table) {
            Schema::dropIfExists($table);
        }
    }
};
