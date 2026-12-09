#!/usr/bin/env bash
set -euo pipefail

ENV_FILE="${1:-.env}"
[ -f "$ENV_FILE" ] || cp .env.example "$ENV_FILE"

SECRET="$(openssl rand -hex 32)"

if grep -q '^JWT_SECRET=' "$ENV_FILE"; then
  sed -i "s|^JWT_SECRET=.*|JWT_SECRET=${SECRET}|" "$ENV_FILE"
else
  echo "JWT_SECRET=${SECRET}" >> "$ENV_FILE"
fi
echo "JWT_SECRET generated in $ENV_FILE"