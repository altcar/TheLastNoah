package com.lastnoah.theapp;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import android.content.Intent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/** WAN Relay Client — long-polls shalev.eu.org for remote commands.
 *  TV box polls every 5s; phone pushes commands to relay; relay stores them. */
public class WanRelayClient {
    private static final String TAG = "WanRelay";
    private static final String RELAY_BASE = "http://the-last-noah-relay.hheylau.workers.dev/noah/relay";
    private static final long POLL_INTERVAL_MS = 5000;
    private static final int TIMEOUT = 15000;

    private final String token;
    private final Handler uiHandler;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile WanListener listener;
    private Thread pollThread;
    private volatile boolean connected = false;
    private int failCount = 0;

    public WanRelayClient(String token) {
        this.token = token;
        this.uiHandler = new Handler(Looper.getMainLooper());
    }

    public void setListener(WanListener l) { this.listener = l; }

    public void start() {
        if (running.compareAndSet(false, true)) {
            pollThread = new Thread(new Runnable() {
                @Override public void run() { pollLoop(); }
            }, "WanRelayPoll");
            pollThread.setDaemon(true);
            pollThread.start();
            postStatus("WAN: Connecting…");
            Log.i(TAG, "WAN relay started, token=" + token);
        }
    }

    public void stop() {
        running.set(false);
        if (pollThread != null) pollThread.interrupt();
        connected = false;
        postStatus("WAN: Off");
    }

    public boolean isConnected() { return connected; }

    private void pollLoop() {
        while (running.get()) {
            try {
                Thread.sleep(POLL_INTERVAL_MS);
                if (!running.get()) break;

                String response = httpGet(RELAY_BASE + "/poll?token=" + token);

                if (response != null && !response.trim().isEmpty()) {
                    connected = true;
                    failCount = 0;
                    if (failCount == 0) postStatus("WAN: Connected");
                    parseAndDispatch(response.trim());
                } else {
                    connected = true;
                    failCount = 0;
                }
            } catch (InterruptedException e) {
                break;
            } catch (Exception e) {
                failCount++;
                Log.w(TAG, "poll error: " + e.getMessage());
                if (failCount > 3) {
                    connected = false;
                    postStatus("WAN: Disconnected");
                }
                try { Thread.sleep(15000); } catch (InterruptedException ie) { break; }
            }
        }
        postStatus("WAN: Off");
    }

    private void parseAndDispatch(String response) {
        if (response == null || response.isEmpty()) return;
        try {
            String[] lines = response.split("\n");
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty()) continue;
                int colon = line.indexOf(':');
                String action, value;
                if (colon >= 0) {
                    action = line.substring(0, colon).trim().toLowerCase();
                    value = line.substring(colon + 1).trim();
                } else {
                    action = line.trim().toLowerCase();
                    value = "";
                }
                final String a = action, v = value;
                uiHandler.post(new Runnable() {
                    @Override public void run() { dispatchAction(a, v); }
                });
            }
        } catch (Exception e) {
            Log.e(TAG, "parse error: " + e.getMessage());
        }
    }

    private void dispatchAction(String action, String value) {
        if (listener == null) return;
        if ("key".equals(action)) {
            NoahKeySim.send(value);
            listener.onWanActivity();
        } else if ("clipboard".equals(action) || "paste".equals(action)) {
            try {
                android.text.ClipboardManager cm = (android.text.ClipboardManager)
                        NoahApp.get().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setText(value);
            } catch (Exception e) { Log.e(TAG, "clipboard", e); }
            listener.onWanActivity();
        } else if ("goto".equals(action) || "mode".equals(action)) {
            listener.onModeSwitch(value, null);
        } else if ("youtubesearch".equals(action)) {
            // Remote website typed a search term - search from the TV's own IP
            try {
                Intent i = new Intent(NoahApp.get(), io.github.gohoski.notpipe.MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                i.putExtra("noah_search", value.trim());
                NoahApp.get().startActivity(i);
            } catch (Exception e) { Log.e(TAG, "youtubesearch", e); }
            listener.onWanActivity();
        } else if ("youtubeplay".equals(action)) {
            // Remote web UI selected a YouTube video - launch notPipe VideoActivity
            try {
                Intent i = new Intent(NoahApp.get(), io.github.gohoski.notpipe.VideoActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                i.putExtra("ID", value.trim());
                NoahApp.get().startActivity(i);
            } catch (Exception e) { Log.e(TAG, "youtubeplay", e); }
            listener.onWanActivity();
        } else if ("type".equals(action)) {
            if (!value.isEmpty()) NoahKeySim.typeText(value);
            listener.onWanActivity();
        } else if ("tap".equals(action) && value.contains(",")) {
            try {
                String[] p = value.split(",");
                NoahKeySim.tap(Integer.parseInt(p[0].trim()),
                              Integer.parseInt(p[1].trim()));
            } catch (Exception e) { Log.e(TAG, "tap", e); }
            listener.onWanActivity();
        }
    }

    private void postStatus(final String s) {
        if (listener != null) {
            final boolean c = connected;
            uiHandler.post(new Runnable() {
                @Override public void run() { listener.onWanStatus(s, c); }
            });
        }
    }

    private String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(TIMEOUT);
        conn.setRequestProperty("User-Agent", "TheLastNoah/1.0");
        conn.setRequestProperty("Accept", "text/plain, */*");
        int code = conn.getResponseCode();
        if (code == 204) return null;
        if (code != 200) throw new Exception("HTTP " + code);
        BufferedReader r = new BufferedReader(new InputStreamReader(conn.getInputStream()), 4096);
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        return sb.toString();
    }

    public interface WanListener {
        void onWanStatus(String status, boolean connected);
        void onWanActivity();
        void onModeSwitch(String mode, String param);
    }
}