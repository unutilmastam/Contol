<?php

return [
    'required' => ':attribute kiritilishi shart.',
    'email' => ":attribute to'g'ri email bo'lishi kerak.",
    'string' => ":attribute matn bo'lishi kerak.",
    'confirmed' => ':attribute takrori mos kelmadi.',
    'unique' => 'Bu :attribute band.',
    'current_password' => "Hozirgi parol noto'g'ri.",
    'integer' => ":attribute butun son bo'lishi kerak.",
    'array' => ":attribute ro'yxat bo'lishi kerak.",
    'boolean' => ":attribute true yoki false bo'lishi kerak.",
    'uuid' => ":attribute UUID bo'lishi kerak.",
    'in' => ":attribute qiymati noto'g'ri.",
    'enum' => ":attribute qiymati noto'g'ri.",
    'distinct' => ':attribute takrorlangan.',
    'timezone' => ":attribute noto'g'ri vaqt mintaqasi.",
    'date_format' => ':attribute :format formatida bo\'lishi kerak.',
    'max' => [
        'string' => ':attribute :max belgidan oshmasin.', 'numeric' => ':attribute :max dan oshmasin.',
        'array' => ':attribute :max tadan oshmasin.',
    ],
    'min' => [
        'string' => ":attribute kamida :min belgi bo'lsin.", 'numeric' => ':attribute kamida :min bo\'lsin.',
        'array' => ":attribute kamida :min ta bo'lsin.",
    ],
    'gte' => ['numeric' => ':attribute :value dan kichik bo\'lmasin.', 'string' => ':attribute :value dan kichik bo\'lmasin.'],
    'password' => ['letters' => ":attribute ichida harf bo'lishi kerak.", 'numbers' => ":attribute ichida raqam bo'lishi kerak."],
    'attributes' => [
        'name' => 'Ism', 'email' => 'Email', 'password' => 'Parol', 'device_name' => 'Qurilma nomi',
        'setup_key' => "O'rnatish kaliti", 'timezone' => 'Vaqt mintaqasi',
    ],
];
