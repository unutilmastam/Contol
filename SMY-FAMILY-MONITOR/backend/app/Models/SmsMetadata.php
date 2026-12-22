<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class SmsMetadata extends Model
{
    protected $table = 'sms_metadata';

    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['address' => 'encrypted', 'event_timestamp' => 'immutable_datetime'];
    }
}
