#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 2 ]]; then
  echo "usage: $0 /path/to/media.sock /path/to/tiny.mp4" >&2
  exit 2
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
python "$SCRIPT_DIR/../run_e2e.py" \
  --mode real-media \
  --platform linux \
  --backend-url "${BACKEND_URL:-http://localhost:18080}" \
  --start-db \
  --start-backend \
  --media-socket "$1" \
  --fixture-video "$2" \
  --pg-user "${PGUSER:-postgres}" \
  --pg-password "${PGPASSWORD:-}"
