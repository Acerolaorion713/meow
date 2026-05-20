#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MEDIA_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

RUN_HLS=0
HLS_VIDEO_ID=""
HLS_MEDIA_VERSION=""
SERVICE_PID=""
SERVICE_LOG=""

usage() {
    cat <<'USAGE'
usage:
  bash scripts/media_smoke_test.sh
  bash scripts/media_smoke_test.sh --run-hls <video_id> <media_version>
USAGE
}

cleanup() {
    if [[ -n "${SERVICE_PID}" ]] && kill -0 "${SERVICE_PID}" 2>/dev/null; then
        kill "${SERVICE_PID}" 2>/dev/null || true
        wait "${SERVICE_PID}" 2>/dev/null || true
    fi
    if [[ -n "${SERVICE_LOG}" && -f "${SERVICE_LOG}" ]]; then
        rm -f "${SERVICE_LOG}"
    fi
}

parse_args() {
    if [[ "$#" -eq 0 ]]; then
        return
    fi
    if [[ "$#" -eq 3 && "$1" == "--run-hls" ]]; then
        RUN_HLS=1
        HLS_VIDEO_ID="$2"
        HLS_MEDIA_VERSION="$3"
        return
    fi
    usage
    exit 2
}

wait_for_socket() {
    local socket_path="$1"
    for _ in {1..100}; do
        if [[ -S "${socket_path}" ]]; then
            return
        fi
        if ! kill -0 "${SERVICE_PID}" 2>/dev/null; then
            echo "[media-smoke] media_service exited before socket was ready" >&2
            if [[ -f "${SERVICE_LOG}" ]]; then
                cat "${SERVICE_LOG}" >&2
            fi
            exit 1
        fi
        sleep 0.1
    done
    echo "[media-smoke] timed out waiting for socket: ${socket_path}" >&2
    if [[ -f "${SERVICE_LOG}" ]]; then
        cat "${SERVICE_LOG}" >&2
    fi
    exit 1
}

run_recover_with_retry() {
    for _ in {1..20}; do
        if go run ./cmd/media_client recover_pipelines; then
            return
        fi
        sleep 0.1
    done
    echo "[media-smoke] recover_pipelines failed after retries" >&2
    exit 1
}

parse_args "$@"
trap cleanup EXIT

cd "${MEDIA_ROOT}"

SOCKET_PATH="${MEOW_MEDIA_SOCKET_PATH:-./.runtime/sockets/media.sock}"
SERVICE_LOG="$(mktemp "${TMPDIR:-/tmp}/media-service.XXXXXX.log")"

echo "[media-smoke] running go test"
go test ./...

echo "[media-smoke] starting media_service"
go run ./cmd/media_service >"${SERVICE_LOG}" 2>&1 &
SERVICE_PID="$!"
wait_for_socket "${SOCKET_PATH}"

echo "[media-smoke] running recover_pipelines"
run_recover_with_retry

if [[ "${RUN_HLS}" -eq 1 ]]; then
    INPUT_PATH=".runtime/inputs/videos/${HLS_VIDEO_ID}/source.mp4"
    if [[ ! -f "${INPUT_PATH}" ]]; then
        echo "[media-smoke] heavy HLS input missing: ${INPUT_PATH}" >&2
        exit 1
    fi
    echo "[media-smoke] running heavy HLS test for ${HLS_VIDEO_ID} ${HLS_MEDIA_VERSION}"
    go run ./cmd/media_client submit_local_hls "${HLS_VIDEO_ID}" "${HLS_MEDIA_VERSION}"
fi

echo "[media-smoke] ok"
