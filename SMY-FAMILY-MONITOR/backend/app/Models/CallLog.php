<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class CallLog extends Model
{
    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['phone_number' => 'encrypted', 'event_timestamp' => 'immutable_datetime'];
    }
}
