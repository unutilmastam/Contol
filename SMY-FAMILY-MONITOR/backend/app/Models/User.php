<?php

namespace App\Models;

use Database\Factories\UserFactory;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Attributes\Hidden;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Laravel\Sanctum\HasApiTokens;

/** Ota-ona akkaunti. */
#[Fillable(['name', 'email', 'password', 'timezone'])]
#[Hidden(['password', 'remember_token'])]
class User extends Authenticatable
{
    /** @use HasFactory<UserFactory> */
    use HasApiTokens, HasFactory;

    // DB dagi standart qiymat bilan bir xil: yangi yaratilgan modelda ham mavjud bo'lsin
    protected $attributes = ['timezone' => 'Asia/Tashkent'];

    protected function casts(): array
    {
        return ['password' => 'hashed'];
    }

    public function devices(): HasMany
    {
        return $this->hasMany(Device::class);
    }

    public function pairingCodes(): HasMany
    {
        return $this->hasMany(DevicePairingCode::class);
    }
}
