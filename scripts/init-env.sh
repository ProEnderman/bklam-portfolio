#!/usr/bin/env bash
# Creates .env from .env.example with random values for local development. Never overwrites an existing .env.
# Usage: ./scripts/init-env.sh          secrets only
#        ./scripts/init-env.sh --demo   also enables demo accounts, demo data generators and login codes in the log
set -euo pipefail
cd "$(dirname "$0")/.."

[[ -e .env ]] && { echo ".env already exists; leaving it unchanged." >&2; exit 1; }
command -v openssl >/dev/null || { echo "openssl is required." >&2; exit 1; }

demo=false
[[ "${1:-}" == "--demo" ]] && demo=true
demo_password="$(openssl rand -hex 12)"

umask 077
while IFS= read -r line || [[ -n "$line" ]]; do
  case "$line" in
    JWT_SECRET=*|QR_SIGNING_SECRET=*) line="${line%%=*}=$(openssl rand -hex 32)" ;;
    FORECAST_INTERNAL_JWT_SECRET_B64=*|TELEGRAM_PAYMENT_MASTER_KEY=*) line="${line%%=*}=$(openssl rand -base64 32)" ;;
    DB_PASSWORD=*) line="DB_PASSWORD=$(openssl rand -hex 16)" ;;
    EMAIL_DEV_LOG_CODES=*|SEED_DEMO_USERS_ENABLED=*|DEMO_ORDER_SEED_ENABLED=*|DEMO_BOOKING_SEED_ENABLED=*)
      line="${line%%=*}=$demo" ;;
    COMPOSE_SPRING_PROFILE=*) [[ "$demo" == true ]] && line="COMPOSE_SPRING_PROFILE=demo" ;;
    SEED_DEMO_USERS_PASSWORD=*) [[ "$demo" == true ]] && line="SEED_DEMO_USERS_PASSWORD=$demo_password" ;;
  esac
  printf '%s\n' "$line"
done < .env.example > .env

echo "Created .env (git-ignored)."
if [[ "$demo" == true ]]; then
  echo "Demo sign-in password: $demo_password (also stored in .env as SEED_DEMO_USERS_PASSWORD)"
fi
