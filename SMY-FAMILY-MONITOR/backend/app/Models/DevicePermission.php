<?php

namespace App\Models;

use App\Enums\ModuleStatus;
use Illuminate\Database\Eloquent\Model;

class DevicePermission extends Model
{
    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['status' => ModuleStatus::class, 'granted' => 'boolean', 'reported_at' => 'immutable_datetime'];
    }
}
