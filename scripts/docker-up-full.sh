#!/usr/bin/env bash
# Запуск всего стека в Docker: postgres, redis, backend, frontend (и при наличии — forecast).
# После запуска: http://localhost:3000 — фронт, http://localhost:8080 — API, http://localhost:8080/swagger-ui.html
#
# Чистая БД: docker compose down && ./scripts/dev-reset.sh && ./scripts/docker-up-full.sh
set -e
cd "$(dirname "$0")/.."
docker compose up --build "$@"
