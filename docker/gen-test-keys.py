from pathlib import Path
import sys

workspace = Path('/workspace')
out_dir = Path('/out')
out_dir.mkdir(parents=True, exist_ok=True)

sys.path.insert(0, str(workspace / 'backend' / 'scripts' / 'media-e2e'))
from common.credential_keys import ensure_credential_keys, ensure_media_internal_keys

# Fresh random keys each run.
for p in out_dir.glob('*'):
    if p.is_file():
        p.unlink()

ensure_credential_keys(out_dir / 'credential-private-encrypted.pem', out_dir / 'credential-jwks.json')
ensure_media_internal_keys(out_dir / 'media-internal-private.pem', out_dir / 'media-internal-jwks.json')
print(f'generated test keys in: {out_dir}')
