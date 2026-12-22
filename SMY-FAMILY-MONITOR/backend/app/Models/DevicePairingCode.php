<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class DevicePairingCode extends Model
{
    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['expires_at' => 'immutable_datetime', 'used_at' => 'immutable_datetime'];
    }
}
