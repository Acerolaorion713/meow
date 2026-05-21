#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MEDIA_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

RUN_HLS=0
HLS_VIDEO_ID=""
SERVICE_PID=""
SERVICE_LOG=""

usage() {
    cat <<'USAGE'
usage:
  bash scripts/media_smoke_test.sh
  bash scripts/media_smoke_test.sh --run-hls <video_id>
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
    if [[ "$#" -eq 2 && "$1" == "--run-hls" ]]; then
        RUN_HLS=1
        HLS_VIDEO_ID="$2"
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

run_client_with_retry() {
    local output=""
    for _ in {1..30}; do
        if output="$("$@" 2>&1)"; then
            printf '%s\n' "${output}"
            return 0
        fi
        sleep 0.1
    done
    printf '%s\n' "${output}" >&2
    return 1
}

parse_args "$@"
trap cleanup EXIT

cd "${MEDIA_ROOT}"

SOCKET_PATH="${MEOW_MEDIA_SOCKET_PATH:-./.runtime/sockets/media.sock}"
STATE_PATH="${MEOW_MEDIA_STATE_PATH:-./.runtime/state/media.db}"
SERVICE_LOG="$(mktemp "${TMPDIR:-/tmp}/media-service.XXXXXX.log")"

rm -f "${STATE_PATH}"

echo "[media-smoke] running go test"
go test ./...

echo "[media-smoke] starting media_service"
go run ./cmd/media_service >"${SERVICE_LOG}" 2>&1 &
SERVICE_PID="$!"
wait_for_socket "${SOCKET_PATH}"

echo "[media-smoke] submit local pipeline"
SUBMIT_OUTPUT="$(run_client_with_retry go run ./cmd/media_client submit_local_hls 1111)"
echo "${SUBMIT_OUTPUT}"
PIPELINE_ID="$(printf '%s\n' "${SUBMIT_OUTPUT}" | awk -F': ' '/^pipeline id:/ {print $2}')"
if [[ -z "${PIPELINE_ID}" ]]; then
    echo "[media-smoke] missing pipeline id in submit output" >&2
    exit 1
fi

echo "[media-smoke] query pipeline status"
run_client_with_retry go run ./cmd/media_client get_pipeline_status "${PIPELINE_ID}"

echo "[media-smoke] query pipeline events"
run_client_with_retry go run ./cmd/media_client list_pipeline_events "${PIPELINE_ID}"

echo "[media-smoke] cancel pipeline"
run_client_with_retry go run ./cmd/media_client cancel_pipeline "${PIPELINE_ID}" || true

if [[ "${RUN_HLS}" -eq 1 ]]; then
    INPUT_PATH=".runtime/inputs/videos/${HLS_VIDEO_ID}/source.mp4"
    if [[ ! -f "${INPUT_PATH}" ]]; then
        echo "[media-smoke] heavy HLS input missing: ${INPUT_PATH}" >&2
        exit 1
    fi
    echo "[media-smoke] running heavy HLS test for ${HLS_VIDEO_ID}"
    go run ./cmd/media_client submit_local_hls "${HLS_VIDEO_ID}"
fi

echo "[media-smoke] ok"
