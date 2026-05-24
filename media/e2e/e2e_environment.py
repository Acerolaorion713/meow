from __future__ import annotations

import os
import shutil
import signal
import socket
import subprocess
import threading
import time
import uuid
from dataclasses import dataclass
from pathlib import Path

from e2e_keys import KeyMaterial, create_keypair

PSQL_COMMAND_TIMEOUT_SECONDS = 120
PSQL_SCHEMA_TIMEOUT_SECONDS = 300


@dataclass(frozen=True)
class PgArgs:
    host: str
    port: int
    user: str
    password: str


@dataclass
class RuntimeEnv:
    run_id: str
    tmp_root: Path
    backend_port: int
    main_db: str
    storage_db: str
    backend_stdout: Path
    backend_stderr: Path
    media_stdout: Path
    media_stderr: Path
    credential_key: KeyMaterial
    media_internal_key: KeyMaterial
    credential_passphrase: str
    media_socket_path: Path


class EnvironmentManager:
    def __init__(self, repo_root: Path, pg: PgArgs, backend_port: int):
        self.repo_root = repo_root
        self.pg = pg
        self.backend_port = backend_port
        self.backend_proc: subprocess.Popen | None = None
        self.media_proc: subprocess.Popen | None = None
        self._stream_threads: list[threading.Thread] = []

    def create(self) -> RuntimeEnv:
        print("[e2e] runtime: create start", flush=True)
        started_at = time.monotonic()
        run_id = uuid.uuid4().hex[:12]
        tmp_root = Path(f"/tmp/meow-media-oss-e2e/{run_id}")
        tmp_root.mkdir(parents=True, exist_ok=True)
        for p in ["keys", "logs", "fixtures", "backend/storage", "backend/temp", "media/sockets", "media/state"]:
            (tmp_root / p).mkdir(parents=True, exist_ok=True)

        credential_passphrase = f"pass-{uuid.uuid4().hex}"
        print("[e2e] runtime: generating credential keypair", flush=True)
        credential_key = create_keypair(tmp_root / "keys", "credential", "e2e-credential-key-1", "meow-credential-e2e", credential_passphrase)
        print("[e2e] runtime: generating media-internal keypair", flush=True)
        media_internal_key = create_keypair(tmp_root / "keys", "media-internal", "e2e-media-internal-key-1", "meow-media-e2e", None)

        env = RuntimeEnv(
            run_id=run_id,
            tmp_root=tmp_root,
            backend_port=self.backend_port,
            main_db=f"meow_media_oss_e2e_{run_id}",
            storage_db=f"meow_media_oss_storage_e2e_{run_id}",
            backend_stdout=tmp_root / "logs/backend.out.log",
            backend_stderr=tmp_root / "logs/backend.err.log",
            media_stdout=tmp_root / "logs/media.out.log",
            media_stderr=tmp_root / "logs/media.err.log",
            credential_key=credential_key,
            media_internal_key=media_internal_key,
            credential_passphrase=credential_passphrase,
            media_socket_path=tmp_root / "media/sockets/media.sock",
        )
        self._safety_check(env)
        elapsed = time.monotonic() - started_at
        print(f"[e2e] runtime: create done ({elapsed:.2f}s)", flush=True)
        return env

    def _safety_check(self, env: RuntimeEnv) -> None:
        main_ok = "media_oss_e2e" in env.main_db
        storage_ok = ("media_oss_e2e" in env.storage_db) or ("media_oss_storage_e2e" in env.storage_db)
        if not main_ok or not storage_ok:
            raise RuntimeError("unsafe db name")
        if not str((env.tmp_root / "backend/storage").resolve()).startswith(str(env.tmp_root.resolve())):
            raise RuntimeError("storage path must be inside tmp_root")
        if not str((env.tmp_root / "media").resolve()).startswith(str(env.tmp_root.resolve())):
            raise RuntimeError("media runtime path must be inside tmp_root")

    def _run_psql(self, database: str, sql: str) -> None:
        env = os.environ.copy()
        env["PGPASSWORD"] = self.pg.password
        sql_preview = " ".join(sql.split())
        print(f"[e2e] psql start: db={database} sql={sql_preview}", flush=True)
        started_at = time.monotonic()
        try:
            subprocess.run(
                [
                    "psql",
                    "-h",
                    self.pg.host,
                    "-p",
                    str(self.pg.port),
                    "-U",
                    self.pg.user,
                    "-d",
                    database,
                    "-v",
                    "ON_ERROR_STOP=1",
                    "-c",
                    sql,
                ],
                check=True,
                env=env,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.PIPE,
                text=True,
                timeout=PSQL_COMMAND_TIMEOUT_SECONDS,
            )
            elapsed = time.monotonic() - started_at
            print(f"[e2e] psql done: db={database} ({elapsed:.2f}s)", flush=True)
        except subprocess.TimeoutExpired as exc:
            raise RuntimeError(f"psql command timeout after {PSQL_COMMAND_TIMEOUT_SECONDS}s: database={database}") from exc
        except subprocess.CalledProcessError as exc:
            stderr = (exc.stderr or "").strip()
            tail = "\n".join(stderr.splitlines()[-30:]) if stderr else "<no stderr>"
            raise RuntimeError(
                f"psql command failed: db={database} sql={sql_preview} exit={exc.returncode}\n{tail}"
            ) from exc

    def _apply_sql_file(self, database: str, path: Path) -> None:
        env = os.environ.copy()
        env["PGPASSWORD"] = self.pg.password
        print(f"[e2e] psql file start: db={database} file={path}", flush=True)
        started_at = time.monotonic()
        try:
            subprocess.run(
                ["psql", "-h", self.pg.host, "-p", str(self.pg.port), "-U", self.pg.user, "-d", database, "-v", "ON_ERROR_STOP=1", "-f", str(path)],
                check=True,
                env=env,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.PIPE,
                text=True,
                timeout=PSQL_SCHEMA_TIMEOUT_SECONDS,
            )
            elapsed = time.monotonic() - started_at
            print(f"[e2e] psql file done: db={database} file={path.name} ({elapsed:.2f}s)", flush=True)
        except subprocess.TimeoutExpired as exc:
            raise RuntimeError(f"psql schema apply timeout after {PSQL_SCHEMA_TIMEOUT_SECONDS}s: database={database} file={path}") from exc
        except subprocess.CalledProcessError as exc:
            stderr = (exc.stderr or "").strip()
            tail = "\n".join(stderr.splitlines()[-30:]) if stderr else "<no stderr>"
            raise RuntimeError(
                f"psql file failed: db={database} file={path} exit={exc.returncode}\n{tail}"
            ) from exc

    def prepare_databases(self, env: RuntimeEnv) -> None:
        print(f"[e2e] recreate db: {env.main_db}, {env.storage_db}", flush=True)
        self._run_psql("postgres", f"DROP DATABASE IF EXISTS {env.main_db} WITH (FORCE)")
        self._run_psql("postgres", f"DROP DATABASE IF EXISTS {env.storage_db} WITH (FORCE)")
        self._run_psql("postgres", f"CREATE DATABASE {env.main_db}")
        self._run_psql("postgres", f"CREATE DATABASE {env.storage_db}")
        print("[e2e] apply schema-identity.sql", flush=True)
        self._apply_sql_file(env.main_db, self.repo_root / "backend/src/main/resources/sql/schema-identity.sql")
        print("[e2e] apply schema-content.sql", flush=True)
        self._apply_sql_file(env.main_db, self.repo_root / "backend/src/main/resources/sql/schema-content.sql")
        print("[e2e] apply schema-content-postgresql.sql", flush=True)
        self._apply_sql_file(env.main_db, self.repo_root / "backend/src/main/resources/sql/schema-content-postgresql.sql")
        print("[e2e] apply schema-record.sql", flush=True)
        self._apply_sql_file(env.main_db, self.repo_root / "backend/src/main/resources/sql/schema-record.sql")
        print("[e2e] apply schema-storage.sql", flush=True)
        self._apply_sql_file(env.storage_db, self.repo_root / "backend/src/main/resources/sql/schema-storage.sql")

    def start_backend(self, env: RuntimeEnv) -> None:
        backend_dir = self.repo_root / "backend"
        e = os.environ.copy()
        e.update(
            {
                "SPRING_PROFILES_ACTIVE": "e2e",
                "MEOW_E2E_SERVER_PORT": str(env.backend_port),
                "MEOW_E2E_DB_URL": f"jdbc:postgresql://{self.pg.host}:{self.pg.port}/{env.main_db}",
                "MEOW_E2E_DB_USERNAME": self.pg.user,
                "MEOW_E2E_DB_PASSWORD": self.pg.password,
                "MEOW_E2E_CONTENT_DB_URL": f"jdbc:postgresql://{self.pg.host}:{self.pg.port}/{env.main_db}",
                "MEOW_E2E_CONTENT_DB_USERNAME": self.pg.user,
                "MEOW_E2E_CONTENT_DB_PASSWORD": self.pg.password,
                "MEOW_E2E_RECORD_DB_URL": f"jdbc:postgresql://{self.pg.host}:{self.pg.port}/{env.main_db}",
                "MEOW_E2E_RECORD_DB_USERNAME": self.pg.user,
                "MEOW_E2E_RECORD_DB_PASSWORD": self.pg.password,
                "MEOW_E2E_STORAGE_DB_URL": f"jdbc:postgresql://{self.pg.host}:{self.pg.port}/{env.storage_db}",
                "MEOW_E2E_STORAGE_DB_USERNAME": self.pg.user,
                "MEOW_E2E_STORAGE_DB_PASSWORD": self.pg.password,
                "MEOW_E2E_STORAGE_BASE_PATH": str((env.tmp_root / "backend/storage").resolve()),
                "MEOW_E2E_STORAGE_TEMP_PATH": str((env.tmp_root / "backend/temp").resolve()),
                "MEOW_E2E_CREDENTIAL_ISSUER": "meow-credential-e2e",
                "MEOW_E2E_CREDENTIAL_KEY_ID": "e2e-credential-key-1",
                "MEOW_E2E_CREDENTIAL_PRIVATE_KEY_PEM": f"file:{env.credential_key.private_key_path}",
                "MEOW_E2E_CREDENTIAL_PRIVATE_KEY_PASSPHRASE": env.credential_passphrase,
                "MEOW_E2E_OSS_WRITE_TOKEN_ISSUER": "meow-credential-e2e",
                "MEOW_E2E_OSS_WRITE_TOKEN_JWKS_URL": f"file:{env.credential_key.jwks_path}",
                "MEOW_OSS_INTERNAL_TOKEN_ISSUER": "meow-media-e2e",
                "MEOW_OSS_INTERNAL_TOKEN_AUDIENCE": "meow-oss-internal",
                "MEOW_OSS_INTERNAL_TOKEN_JWKS_URL": f"file:{env.media_internal_key.jwks_path}",
                "MEOW_OSS_INTERNAL_TOKEN_JWKS_CACHE_SECONDS": "5",
                "MEOW_E2E_JWT_ISSUER": "meow-server-e2e",
                "MEOW_E2E_JWT_SECRET": "TestSecretKeyForJwtNeedsAtLeast32Chars123456",
            }
        )
        self.backend_proc = subprocess.Popen(
            [str(backend_dir / "mvnw"), "spring-boot:run", "-Dspring-boot.run.profiles=e2e"],
            cwd=backend_dir,
            env=e,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            bufsize=1,
            preexec_fn=os.setsid,
        )
        print(f"[e2e] backend pid={self.backend_proc.pid} waiting for port={env.backend_port}", flush=True)
        self._attach_stream_tee(self.backend_proc, env.backend_stdout, "backend", is_stderr=False)
        self._attach_stream_tee(self.backend_proc, env.backend_stderr, "backend", is_stderr=True)
        deadline = time.time() + 120
        next_heartbeat = time.time() + 5
        while time.time() < deadline:
            if self.backend_proc.poll() is not None:
                raise RuntimeError("backend exited early")
            try:
                with socket.create_connection(("127.0.0.1", env.backend_port), timeout=1):
                    print("[e2e] backend ready", flush=True)
                    return
            except OSError:
                now = time.time()
                if now >= next_heartbeat:
                    remaining = int(deadline - now)
                    print(f"[e2e] waiting backend ready... remaining={remaining}s", flush=True)
                    next_heartbeat = now + 5
                time.sleep(1)
        raise TimeoutError("backend not ready")

    def start_media(self, env: RuntimeEnv) -> None:
        media_dir = self.repo_root / "media"
        e = os.environ.copy()
        e.update(
            {
                "MEOW_MEDIA_HOME": str((env.tmp_root / "media").resolve()),
                "MEOW_MEDIA_SOCKET_PATH": str(env.media_socket_path.resolve()),
                "MEOW_MEDIA_STATE_PATH": str((env.tmp_root / "media/state/media.db").resolve()),
                "MEOW_MEDIA_STORAGE_BACKEND": "oss",
                "MEOW_MEDIA_OSS_ENDPOINT": f"http://127.0.0.1:{env.backend_port}",
                "MEOW_MEDIA_OSS_INTERNAL_BASE_URL": f"http://127.0.0.1:{env.backend_port}/internal/file",
                "MEOW_MEDIA_OSS_TOKEN_ISSUER": "meow-media-e2e",
                "MEOW_MEDIA_OSS_TOKEN_AUDIENCE": "meow-oss-internal",
                "MEOW_MEDIA_OSS_PRIVATE_KEY_FILE": str(env.media_internal_key.private_key_path.resolve()),
                "MEOW_MEDIA_OSS_KEY_ID": "e2e-media-internal-key-1",
                "MEOW_MEDIA_OSS_TOKEN_TTL_SECONDS": "300",
                "MEOW_MEDIA_MAX_RUNNING_PIPELINES": "1",
                "MEOW_MEDIA_MAX_FFMPEG_PROCESSES": "1",
            }
        )
        self.media_proc = subprocess.Popen(
            ["go", "run", "./cmd/media_service"],
            cwd=media_dir,
            env=e,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            bufsize=1,
            preexec_fn=os.setsid,
        )
        print(f"[e2e] media pid={self.media_proc.pid} waiting for socket={env.media_socket_path}", flush=True)
        self._attach_stream_tee(self.media_proc, env.media_stdout, "media", is_stderr=False)
        self._attach_stream_tee(self.media_proc, env.media_stderr, "media", is_stderr=True)
        deadline = time.time() + 60
        next_heartbeat = time.time() + 5
        while time.time() < deadline:
            if self.media_proc.poll() is not None:
                raise RuntimeError("media exited early")
            if env.media_socket_path.exists():
                print("[e2e] media ready", flush=True)
                return
            now = time.time()
            if now >= next_heartbeat:
                remaining = int(deadline - now)
                print(f"[e2e] waiting media ready... remaining={remaining}s", flush=True)
                next_heartbeat = now + 5
            time.sleep(0.2)
        raise TimeoutError("media socket not ready")

    def cleanup(self, env: RuntimeEnv, keep_env: bool) -> None:
        for p in [self.media_proc, self.backend_proc]:
            if p is None or p.poll() is not None:
                continue
            try:
                os.killpg(os.getpgid(p.pid), signal.SIGTERM)
                p.wait(timeout=10)
            except Exception:
                try:
                    os.killpg(os.getpgid(p.pid), signal.SIGKILL)
                except Exception:
                    pass

        if not keep_env:
            try:
                self._run_psql("postgres", f"DROP DATABASE IF EXISTS {env.main_db} WITH (FORCE)")
            except Exception as exc:
                print(f"[WARN] drop db failed: {env.main_db}: {exc}")
            try:
                self._run_psql("postgres", f"DROP DATABASE IF EXISTS {env.storage_db} WITH (FORCE)")
            except Exception as exc:
                print(f"[WARN] drop db failed: {env.storage_db}: {exc}")
            shutil.rmtree(env.tmp_root, ignore_errors=True)
        for t in self._stream_threads:
            t.join(timeout=1)

    @staticmethod
    def tail_log(path: Path, lines: int = 120) -> str:
        if not path.exists():
            return f"{path} not found"
        content = path.read_text(encoding="utf-8", errors="replace").splitlines()
        return "\n".join(content[-lines:])

    def _attach_stream_tee(self, process: subprocess.Popen, target_path: Path, name: str, is_stderr: bool) -> None:
        stream = process.stderr if is_stderr else process.stdout
        if stream is None:
            return
        prefix = f"[{name}:{'err' if is_stderr else 'out'}] "

        def pump() -> None:
            with target_path.open("a", encoding="utf-8", errors="replace") as f:
                for line in stream:
                    f.write(line)
                    f.flush()
                    print(prefix + line.rstrip("\n"), flush=True)

        t = threading.Thread(target=pump, daemon=True)
        t.start()
        self._stream_threads.append(t)
