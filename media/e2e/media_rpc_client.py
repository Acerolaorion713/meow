from __future__ import annotations

import socket
import struct
import time
import uuid
from dataclasses import dataclass
from pathlib import Path

from media_service_pb2 import (
    GetPipelineStatusRequest,
    ListPipelineEventsRequest,
    MediaRpcRequest,
    MediaRpcResponse,
    ObjectRef,
    PipelinePlan,
    PipelineStagePlan,
    StageConfig,
    SubmitPipelineRequest,
    SubtitleInput,
)

TERMINAL_STATES = {"PIPELINE_STATUS_SUCCEEDED", "PIPELINE_STATUS_FAILED", "PIPELINE_STATUS_CANCELED"}


@dataclass
class PipelineResult:
    status: str
    error_message: str


class MediaRpcClient:
    def __init__(self, socket_path: Path):
        self.socket_path = socket_path

    def _call(self, request: MediaRpcRequest) -> MediaRpcResponse:
        print(f"[e2e] rpc send: op={request.operation} request_id={request.request_id}", flush=True)
        with socket.socket(socket.AF_UNIX, socket.SOCK_STREAM) as sock:
            sock.connect(str(self.socket_path))
            payload = request.SerializeToString()
            sock.sendall(struct.pack(">I", len(payload)) + payload)
            header = self._recv_exact(sock, 4)
            size = struct.unpack(">I", header)[0]
            body = self._recv_exact(sock, size)
        resp = MediaRpcResponse()
        resp.ParseFromString(body)
        if not resp.ok:
            print(f"[e2e] rpc fail: op={request.operation} request_id={request.request_id} error={resp.error_message}", flush=True)
            raise RuntimeError(resp.error_message)
        print(f"[e2e] rpc ok: op={request.operation} request_id={request.request_id}", flush=True)
        return resp

    @staticmethod
    def _recv_exact(sock: socket.socket, size: int) -> bytes:
        out = b""
        while len(out) < size:
            chunk = sock.recv(size - len(out))
            if not chunk:
                raise RuntimeError("unexpected EOF")
            out += chunk
        return out

    def submit_pipeline(
        self,
        *,
        pipeline_id: str,
        video_id: int,
        source_bucket: str,
        source_key: str,
        output_bucket: str,
        output_prefix: str,
        with_subtitle: bool,
    ) -> str:
        stages: list[PipelineStagePlan] = []
        p = pipeline_id
        stages.append(PipelineStagePlan(stage_id=f"{p}-prepare_workspace", stage_type="prepare_workspace", config=StageConfig(fields={})))
        stages.append(PipelineStagePlan(stage_id=f"{p}-probe_source", stage_type="probe_source", depends_on=[f"{p}-prepare_workspace"], config=StageConfig(fields={})))
        stages.append(PipelineStagePlan(stage_id=f"{p}-transcode_hls_720p", stage_type="transcode_hls_720p", depends_on=[f"{p}-probe_source"], config=StageConfig(fields={})))
        stages.append(PipelineStagePlan(stage_id=f"{p}-extract_default_cover", stage_type="extract_default_cover", depends_on=[f"{p}-probe_source"], config=StageConfig(fields={})))
        stages.append(PipelineStagePlan(stage_id=f"{p}-extract_timeline_frames", stage_type="extract_timeline_frames", depends_on=[f"{p}-probe_source"], config=StageConfig(fields={})))
        verify_depends = [f"{p}-transcode_hls_720p", f"{p}-extract_default_cover", f"{p}-extract_timeline_frames"]

        subtitle_inputs: list[SubtitleInput] = []
        if with_subtitle:
            subtitle_stage = f"{p}-parse_subtitle-zh"
            stages.append(
                PipelineStagePlan(
                    stage_id=subtitle_stage,
                    stage_type="parse_subtitle",
                    depends_on=[f"{p}-prepare_workspace"],
                    config=StageConfig(fields={"subtitle_language": "zh"}),
                )
            )
            verify_depends.append(subtitle_stage)
            subtitle_inputs.append(SubtitleInput(language="zh", bucket="private", key=f"videos/{video_id}/raw/subtitles/zh.srt", format="srt"))

        stages.append(PipelineStagePlan(stage_id=f"{p}-verify_media_outputs", stage_type="verify_media_outputs", depends_on=verify_depends, config=StageConfig(fields={})))
        stages.append(PipelineStagePlan(stage_id=f"{p}-publish_outputs", stage_type="publish_outputs", depends_on=[f"{p}-verify_media_outputs"], config=StageConfig(fields={})))

        req = MediaRpcRequest(
            request_id=f"req-{uuid.uuid4().hex}",
            operation="submit_pipeline",
            submit_pipeline=SubmitPipelineRequest(
                plan=PipelinePlan(
                    pipeline_id=pipeline_id,
                    video_id=str(video_id),
                    source_object=ObjectRef(bucket=source_bucket, key=source_key),
                    output_object=ObjectRef(bucket=output_bucket, prefix=output_prefix),
                    stages=stages,
                    subtitle_inputs=subtitle_inputs,
                )
            ),
        )
        resp = self._call(req)
        if resp.submit_pipeline.status != "PIPELINE_STATUS_QUEUED":
            raise RuntimeError(f"submit status is not queued: {resp.submit_pipeline.status}")
        return resp.submit_pipeline.status

    def get_pipeline_status(self, pipeline_id: str) -> PipelineResult:
        req = MediaRpcRequest(
            request_id=f"req-{uuid.uuid4().hex}",
            operation="get_pipeline_status",
            get_pipeline_status=GetPipelineStatusRequest(pipeline_id=pipeline_id),
        )
        resp = self._call(req)
        return PipelineResult(status=resp.get_pipeline_status.status, error_message=resp.get_pipeline_status.error_message)

    def list_pipeline_events(self, pipeline_id: str) -> list[str]:
        req = MediaRpcRequest(
            request_id=f"req-{uuid.uuid4().hex}",
            operation="list_pipeline_events",
            list_pipeline_events=ListPipelineEventsRequest(pipeline_id=pipeline_id),
        )
        resp = self._call(req)
        out = []
        for e in resp.list_pipeline_events.events:
            out.append(f"{e.created_at} {e.stage_id or '-'} {e.event_type} {e.progress} {e.message}")
        return out

    def wait_terminal(self, pipeline_id: str, timeout_seconds: int) -> PipelineResult:
        deadline = time.time() + timeout_seconds
        print(f"[e2e] wait pipeline terminal: pipeline_id={pipeline_id} timeout={timeout_seconds}s", flush=True)
        while time.time() < deadline:
            result = self.get_pipeline_status(pipeline_id)
            print(f"[e2e] pipeline status: pipeline_id={pipeline_id} status={result.status}", flush=True)
            if result.status in TERMINAL_STATES:
                return result
            time.sleep(1)
        raise TimeoutError(f"pipeline {pipeline_id} not terminal before timeout")
