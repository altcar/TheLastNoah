# The Last Noah

All-in-one streaming app for legacy Android TV boxes (Android 2.3 Gingerbread / API 10 → Android 4.x).

**Forked from [gohoski/notPipe](https://github.com/gohoski/notPipe)** — all of notPipe's multi-backend YouTube logic (Invidious, Piped, yt2009, YtApiLegacy, NNJSON, SSLDisabler) is kept intact.

## 📥 Download APK

**[GitHub Release — The Last Noah v1.0.0](https://github.com/altcar/TheLastNoah/releases/tag/v1.0.0)**

Direct: https://github.com/altcar/TheLastNoah/releases/download/v1.0.0/TheLastNoah-1.0.0-debug.apk

## Modes

| Mode | What it does |
|---|---|
| **YouTube** | notPipe multi-backend, no Google Play Services |
| **IPTV** | `.m3u` / `.m3u8` from [iptv.org](https://github.com/iptv-org/iptv) — 11,608 channels verified on Android 2.3.7; stream-parse + paginated SQLite (30/page) |
| **Screen Mirror** | live HLS `.m3u8` from a phone capture app |

## Remote control

- **LAN**: phone browser → `http://TV_BOX_IP:8080` (4-digit pairing code shown on TV + bottom status bar)
- **WAN**: Cloudflare Worker relay, no server to host yourself:
  - `http://the-last-noah-relay.hheylau.workers.dev` (works over plain HTTP — required for API 10–13)
  - `http://connect.shalev.eu.org` (custom domain on the same Worker)
  - UI: https://the-last-noah-relay.hheylau.workers.dev
- Every action is remote-controllable: navigation, select/back/menu, play/pause/seek/volume, mode switching, clipboard/URL paste, channel group filter.
- Relay source: `worker/src/index.js` (Cloudflare Worker + KV). Legacy Node.js version: `relay/server.js`.

### Why the relay is required
Android 2.3/3.x has **no TLS 1.2** — direct HTTPS to iptv.org/GitHub fails with `SSL handshake aborted: unsupported protocol`. The Worker exposes `GET /fetch?url=...` over plain HTTP; the app falls back to it automatically when a direct HTTPS request fails. Commands use `POST /push` and `GET /poll?token=XXXX`.

## Build

```bash
# Toolchain: JDK 8, Gradle 6.5, AGP 4.1.0, compileSdk 29, minSdk 10
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/TheLastNoah-1.0.0-debug.apk
```

## Validation

Installed and verified on an **Android 2.3.7 (API 10) emulator**: clean launch, zero fatal exceptions, LAN web remote + pairing, all three modes, 11,608 iptv.org channels parsed into SQLite (192 groups), Cloudflare Worker proxy fetch and poll/push.

## Key files

- `app/src/main/java/com/lastnoah/theapp/NoahMainActivity.java` — launcher, menu, bottom status bar
- `NoahIPTVActivity.java`, `NoahMirrorActivity.java`, `NoahPlayerActivity.java`
- `ChannelDB.java`, `PlaylistParser.java` — paginated storage + iptv.org parser
- `LocalServer.java`, `WanRelayClient.java`, `NoahKeySim.java` — remote control
- `worker/src/index.js` — Cloudflare Worker relay
