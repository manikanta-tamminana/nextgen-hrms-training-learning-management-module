#!/usr/bin/env sh
# Starts the AI service on this machine with the settings from .env. Needs uv.
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
if [ -f "$root/.env" ]; then
  set -a
  # shellcheck disable=SC1091
  . "$root/.env"
  set +a
fi
cd "$root/ai-service"
# Local connections only: the backend is the one caller.
exec uv run --locked --no-dev uvicorn app.main:create_app --factory \
  --host 127.0.0.1 --port "${AI_SERVICE_PORT:-8000}" --no-access-log "$@"
