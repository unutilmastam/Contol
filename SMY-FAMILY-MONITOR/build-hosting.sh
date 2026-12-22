#!/usr/bin/env bash
# cPanel hostingga yuklash uchun tayyor ZIP yig'adi: dist/smy-hosting.zip
# Har safar yangi APP_KEY va SETUP_KEY yaratiladi. Mavjud saytni YANGILASHDA --update bering:
# u holda .env ZIP ga kirmaydi va serverdagi kalitlar saqlanib qoladi.
set -euo pipefail
cd "$(dirname "$0")"
ROOT=$PWD
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
mkdir -p dist
tar -C backend --exclude=./vendor --exclude=./tests --exclude=./.env --exclude=./phpunit.xml --exclude='./.phpunit*' \
    --exclude='./storage/logs/*.log' --exclude='./storage/framework/views/*.php' --exclude='./storage/framework/sessions/*' \
    --exclude='./storage/framework/cache/data/*' --exclude='./bootstrap/cache/*.php' -cf - . | tar -C "$TMP" -xf -
cd "$TMP"
mkdir -p storage/framework/{sessions,views,cache/data} storage/logs bootstrap/cache
COMPOSER_ALLOW_SUPERUSER=1 composer install --no-dev --optimize-autoloader --no-interaction --quiet
if [[ "${1:-}" != "--update" ]]; then
    cp .env.example .env
    APP_KEY="base64:$(openssl rand -base64 32)"
    SETUP_KEY=$(openssl rand -hex 16)
    sed -i "s|^APP_KEY=.*|APP_KEY=$APP_KEY|; s|^SETUP_KEY=.*|SETUP_KEY=$SETUP_KEY|" .env
fi
rm -f "$ROOT/dist/smy-hosting.zip"
zip -qr "$ROOT/dist/smy-hosting.zip" .
echo "Tayyor: $ROOT/dist/smy-hosting.zip"
