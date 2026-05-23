# Media E2E

详细中文文档见：

```text
backend/docs/Modules/E2eMedia.md
```

常用命令：

```powershell
python backend/scripts/media-e2e/run_e2e.py --mode fake --platform windows --start-db --start-backend --pg-user postgres --pg-password <password>
```

```bash
python backend/scripts/media-e2e/run_e2e.py --mode fake-uds --platform linux --start-db --start-backend --pg-user postgres --pg-password "$PGPASSWORD"
python backend/scripts/media-e2e/run_e2e.py --mode real-media --platform linux --start-db --start-backend --media-socket /tmp/meow-media.sock --fixture-video backend/scripts/media-e2e/fixtures/tiny.mp4 --pg-user postgres --pg-password "$PGPASSWORD"
```
