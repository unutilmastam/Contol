<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class DailyAppStatistic extends Model
{
    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['first_used_at' => 'immutable_datetime', 'last_used_at' => 'immutable_datetime', 'is_complete' => 'boolean'];
    }
}
