#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
python "$SCRIPT_DIR/../run_e2e.py" \
  --mode fake-uds \
  --platform linux \
  --backend-url "${BACKEND_URL:-http://localhost:18080}" \
  --start-db \
  --start-backend \
  --pg-user "${PGUSER:-postgres}" \
  --pg-password "${PGPASSWORD:-}"
