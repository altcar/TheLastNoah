# Streaming from a phone to The Last Noah

## Why not Google Cast / Miracast on Android 2/3?

- **Miracast (Wi-Fi Display)** is a Wi-Fi Direct *hardware/firmware* feature. The
  sink (receiver) is implemented in the Wi-Fi chipset/driver, not in an app.
  Android 2.3/3.x has no WFD sink API, so a software Miracast receiver is not
  possible on these devices.
- **Google Cast receiver** requires the Cast SDK / Google Play Services and
  device certification. Neither exists on API 10-13.
- Only **software streaming** is possible on this hardware.

## What works instead

The app is a **stream receiver**, not a Cast/Miracast sink. Use a phone app that
*pushes* a stream to a server, then paste the resulting URL in Screen Mirror:

1. **Larix Broadcaster** (Android/iOS, free) — configure a connection to an
   RTMP/RTSP/SRT server you control, then paste the playback URL:
   - `rtsp://host:8554/stream` — **supported directly** (Android MediaPlayer
     handles RTSP natively, even on API 10).
   - `http(s)://host/live/stream.m3u8` — HLS, supported.
2. **Direct MP4/WebM** — paste any `http(s)` URL ending in `.mp4` or `.mkv`.
3. **Cloudflare Worker relay** — `http://the-last-noah-relay.hheylau.workers.dev`
   provides `/fetch?url=` for HTTPS→HTTP proxying of playlists.

## Remote control the phone side

Open https://the-last-noah-relay.hheylau.workers.dev on the phone:
- type a YouTube search → TV searches from its own IP → select a result to play;
- paste a playlist / stream / MP4 URL into the clipboard box → TV loads/plays it;
- full D-pad, playback, volume, MENU and BACK buttons.

## Known legacy limitation

On Android 2.3/3.x, direct HTTPS to public Invidious/Piped instances fails
(no TLS 1.2) and those instances also block Cloudflare Worker egress, so
**YouTube playback on API 10-13 requires a self-hosted Invidious/Piped instance
reachable over plain HTTP**. IPTV over HTTP and all local/RTSP/MP4 playback work
without this limitation.
