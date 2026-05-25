from __future__ import annotations

import importlib.util
import os
import shutil
import socket
import struct
import subprocess
import sys
import threading
from dataclasses import dataclass, field
from pathlib import Path
from types import ModuleType

from common.config import E2eConfig
from suites.upload_to_workspace_flow import run_media_upload_to_workspace_flow


@dataclass
class FakeUdsServer:
    socket_path: Path
    proto_module: ModuleType
    thread: threading.Thread | None = None
    stop_event: threading.Event = field(default_factory=threading.Event)
    server_socket: socket.socket | None = None
    pipelines: dict[str, object] = field(default_factory=dict)

    def start(self) -> None:
        if self.socket_path.exists():
            self.socket_path.unlink()
        self.socket_path.parent.mkdir(parents=True, exist_ok=True)
        self.server_socket = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
        self.server_socket.bind(str(self.socket_path))
        self.server_socket.listen(8)
        self.thread = threading.Thread(target=self._serve, name="fake-media-uds", daemon=True)
        self.thread.start()
        print(f"==> Fake UDS media server listening: {self.socket_path}")

    def stop(self) -> None:
        self.stop_event.set()
        if self.server_socket is not None:
            try:
                self.server_socket.close()
            except OSError:
                pass
        if self.thread is not None:
            self.thread.join(timeout=3)
        try:
            self.socket_path.unlink()
        except OSError:
            pass

    def _serve(self) -> None:
        assert self.server_socket is not None
        while not self.stop_event.is_set():
            try:
                conn, _ = self.server_socket.accept()
            except OSError:
                return
            with conn:
                self._handle(conn)

    def _handle(self, conn: socket.socket) -> None:
        header = self._read_exact(conn, 4)
        if not header:
            return
        size = struct.unpack(">I", header)[0]
        payload = self._read_exact(conn, size)
        request = self.proto_module.MediaRpcRequest()
        request.ParseFromString(payload)
        response = self._response_for(request)
        data = response.SerializeToString()
        conn.sendall(struct.pack(">I", len(data)) + data)

    def _response_for(self, request):
        pb = self.proto_module
        response = pb.MediaRpcResponse(request_id=request.request_id, ok=True)
        if request.operation == "submit_pipeline":
            plan = request.submit_pipeline.plan
            self.pipelines[plan.pipeline_id] = plan
            response.submit_pipeline.pipeline_id = plan.pipeline_id
            response.submit_pipeline.status = "QUEUED"
        elif request.operation == "get_pipeline_status":
            pipeline_id = request.get_pipeline_status.pipeline_id
            response.get_pipeline_status.pipeline_id = pipeline_id
            response.get_pipeline_status.status = "SUCCEEDED"
        elif request.operation == "list_pipeline_events":
            pipeline_id = request.list_pipeline_events.pipeline_id
            event = response.list_pipeline_events.events.add()
            event.event_id = f"fake-{pipeline_id}-succeeded"
            event.pipeline_id = pipeline_id
            event.event_type = "PIPELINE_SUCCEEDED"
            event.message = "fake UDS media pipeline completed"
            event.progress = 100
        elif request.operation == "cancel_pipeline":
            pipeline_id = request.cancel_pipeline.pipeline_id
            response.cancel_pipeline.pipeline_id = pipeline_id
            response.cancel_pipeline.status = "CANCELED"
            response.cancel_pipeline.accepted = True
            response.cancel_pipeline.message = "fake UDS media pipeline canceled"
        else:
            response.ok = False
            response.error_message = f"unsupported operation: {request.operation}"
        return response

    @staticmethod
    def _read_exact(conn: socket.socket, size: int) -> bytes:
        chunks: list[bytes] = []
        remaining = size
        while remaining > 0:
            chunk = conn.recv(remaining)
            if not chunk:
                break
            chunks.append(chunk)
            remaining -= len(chunk)
        return b"".join(chunks)


def run_fake_uds_e2e(config: E2eConfig) -> None:
    socket_path = config.media_socket or config.backend_dir / "target/media-e2e/media.sock"
    proto_module = load_or_generate_proto(config)
    server = FakeUdsServer(socket_path=socket_path, proto_module=proto_module)
    try:
        server.start()
        run_media_upload_to_workspace_flow(config, verify_public_outputs=False)
    finally:
        server.stop()


def load_or_generate_proto(config: E2eConfig) -> ModuleType:
    generated_dir = config.backend_dir / "target/media-e2e-python-proto"
    generated_file = generated_dir / "media_service_pb2.py"
    proto_file = config.repo_root / "media/proto/media_service.proto"
    if not generated_file.exists():
        generated_dir.mkdir(parents=True, exist_ok=True)
        command = _protoc_command(proto_file, generated_dir)
        print("==> Generating Python protobuf: " + " ".join(command))
        result = subprocess.run(command, text=True, capture_output=True)
        if result.returncode != 0:
            raise RuntimeError(
                "Failed to generate Python protobuf. Install grpcio-tools or protoc, then retry.\n"
                + (result.stderr or result.stdout)
            )
    spec = importlib.util.spec_from_file_location("media_service_pb2", generated_file)
    if spec is None or spec.loader is None:
        raise RuntimeError(f"Cannot import generated protobuf: {generated_file}")
    module = importlib.util.module_from_spec(spec)
    sys.modules["media_service_pb2"] = module
    spec.loader.exec_module(module)
    return module


def _protoc_command(proto_file: Path, generated_dir: Path) -> list[str]:
    try:
        import grpc_tools.protoc  # noqa: F401
        return [
            sys.executable,
            "-m",
            "grpc_tools.protoc",
            f"-I{proto_file.parent}",
            f"--python_out={generated_dir}",
            str(proto_file),
        ]
    except ModuleNotFoundError:
        protoc = shutil.which("protoc")
        if protoc:
            return [protoc, f"-I{proto_file.parent}", f"--python_out={generated_dir}", str(proto_file)]
        raise RuntimeError("fake-uds mode requires grpcio-tools or protoc to generate Python protobuf.")
