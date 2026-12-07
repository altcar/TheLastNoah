# Self-hosted YouTube backends (running on this PC)

## Services (Docker Compose, plain HTTP for API 10-13)

| Service | URL | Purpose |
|---|---|---|
| Invidious | http://192.168.1.146:3000 | Search / metadata (video playback blocked by YouTube PO-token) |
| Piped backend | http://192.168.1.146:3001 | Search / stream metadata |
| Piped proxy | http://192.168.1.146:3003 | Proxied video segments over HTTP |

Directories: `invidious/` and `piped/` (each has `docker-compose.yml`).

```bash
cd invidious && docker compose up -d     # Invidious + companion + postgres
cd piped && docker compose up -d          # Piped + proxy + postgres
docker compose ps                          # check status
```

## App configuration

The APK defaults to the local Piped backend (`http://192.168.1.146:3001` with
proxy `:3003`). Remote search from the phone website now actually runs the
search on the TV and lets you select a video with the D-pad.

## Current limitation

YouTube is actively blocking automated stream extraction from this IP:
- Invidious companion: `Failed to validate PO token: 403` for all attempts.
- Piped: `StreamExtractException: Could not get any stream` for many videos.

Search and metadata work; playback works only when YouTube happens to allow
the request. To make playback reliable, configure a **proxy** for Invidious
companion / Piped with a clean IP, or rotate the public IP (reboot router).
