<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class InstalledApplication extends Model
{
    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['is_system' => 'boolean', 'is_installed' => 'boolean'];
    }
}
