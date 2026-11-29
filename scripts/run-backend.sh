#!/usr/bin/env sh
# Starts the API with the settings from .env (Spring Boot does not read that file itself).
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
if [ -f "$root/.env" ]; then
  set -a
  # shellcheck disable=SC1091
  . "$root/.env"
  set +a
fi
cd "$root/backend"
exec ./mvnw spring-boot:run "$@"
