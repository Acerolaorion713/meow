#!/usr/bin/env bash
set -euo pipefail

MODE="${MODE:-run}"
WORKSPACE="${WORKSPACE:-/workspace}"
ARTIFACTS_DIR="${ARTIFACTS_DIR:-$WORKSPACE/.deploy/artifacts}"
BUILD_WORKDIR="${BUILD_WORKDIR:-/tmp/meow-build}"

MEDIA_SOCKET_PATH="${MEOW_MEDIA_SOCKET_PATH:-/run/meow/internal/media.sock}"
MEDIA_HOME="${MEOW_MEDIA_HOME:-/deploy/data/media}"
MEDIA_STATE_PATH="${MEOW_MEDIA_STATE_PATH:-$MEDIA_HOME/state/media.db}"

build_all() {
  echo "[build] workspace: $WORKSPACE"
  mkdir -p "$ARTIFACTS_DIR/server" "$ARTIFACTS_DIR/media" "$ARTIFACTS_DIR/frontend-dist"
  case "$BUILD_WORKDIR" in
    "$WORKSPACE"/*)
      echo "[build] BUILD_WORKDIR must not be under WORKSPACE (ro mount): $BUILD_WORKDIR" >&2
      exit 1
      ;;
  esac
  echo "[build] stage source with git archive to isolated workdir: $BUILD_WORKDIR"
  rm -rf "$BUILD_WORKDIR"
  mkdir -p "$BUILD_WORKDIR"
  trap 'rm -rf "$BUILD_WORKDIR"' RETURN
  git -c safe.directory="$WORKSPACE" -C "$WORKSPACE" archive --format=tar HEAD | tar -xf - -C "$BUILD_WORKDIR"
  BUILD_ROOT="$BUILD_WORKDIR"

  echo "[build] backend jar"
  cd "$BUILD_ROOT/backend"
  sh ./mvnw -DskipTests package
  backend_jar="$(ls -1 target/*.jar | grep -v '\.original$' | head -n 1 || true)"
  if [[ -z "$backend_jar" ]]; then
    echo "[build] no backend jar found in target/" >&2
    exit 1
  fi
  cp -f "$backend_jar" "$ARTIFACTS_DIR/server/meow-api.jar"

  echo "[build] media binary"
  cd "$BUILD_ROOT/media"
  go build -buildvcs=false -o "$ARTIFACTS_DIR/media/media_service" ./cmd/media_service

  echo "[build] frontend dist"
  cd "$BUILD_ROOT/frontend"
  pnpm install --frozen-lockfile --config.confirmModulesPurge=false --store-dir /root/.local/share/pnpm/store || true
  pnpm approve-builds --all
  pnpm run build
  rm -rf "$ARTIFACTS_DIR/frontend-dist"
  cp -a dist "$ARTIFACTS_DIR/frontend-dist"

  echo "[build] done:"
  ls -lah "$ARTIFACTS_DIR/server/meow-api.jar" "$ARTIFACTS_DIR/media/media_service"
  ls -lah "$ARTIFACTS_DIR/frontend-dist"
}

run_all() {
  if [[ ! -f "$ARTIFACTS_DIR/server/meow-api.jar" ]]; then
    echo "[run] missing jar: $ARTIFACTS_DIR/server/meow-api.jar" >&2
    exit 1
  fi
  if [[ ! -x "$ARTIFACTS_DIR/media/media_service" ]]; then
    echo "[run] missing media_service: $ARTIFACTS_DIR/media/media_service" >&2
    exit 1
  fi

  mkdir -p /run/meow/internal "$(dirname "$MEDIA_STATE_PATH")" "$MEDIA_HOME"
  rm -f "$MEDIA_SOCKET_PATH"

  export MEOW_MEDIA_HOME="$MEDIA_HOME"
  export MEOW_MEDIA_SOCKET_PATH="$MEDIA_SOCKET_PATH"
  export MEOW_MEDIA_STATE_PATH="$MEDIA_STATE_PATH"

  # media in background, API in foreground.
  "$ARTIFACTS_DIR/media/media_service" &
  media_pid=$!

  cleanup() {
    kill "$media_pid" 2>/dev/null || true
    wait "$media_pid" 2>/dev/null || true
  }
  trap cleanup EXIT INT TERM

  exec java ${JAVA_OPTS:-} -jar "$ARTIFACTS_DIR/server/meow-api.jar"
}

case "$MODE" in
  build)
    build_all
    ;;
  run)
    run_all
    ;;
  *)
    echo "unsupported MODE=$MODE (use build or run)" >&2
    exit 2
    ;;
esac
