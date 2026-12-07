package com.lastnoah.theapp;

import fi.iki.elonen.NanoHTTPD;
import android.text.ClipboardManager;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.util.Map;
import java.util.HashMap;

/** Local HTTP server on the TV box (port 8080).
 *  Phone browser connects to control the app — no app install on phone needed. */
public class LocalServer extends NanoHTTPD {
    private static final String TAG = "LocalServer";
    private static final int PORT = 8080;

    private Handler uiHandler;
    private String pairingToken = "0000";
    private String localIp = "127.0.0.1";
    private ModeListener modeListener;

    public LocalServer() throws Exception {
        super(PORT);
        uiHandler = new Handler(Looper.getMainLooper());
        generateToken();
        Log.i(TAG, "LocalServer started on port " + PORT);
    }

    public void generateToken() {
        pairingToken = String.valueOf((int)(Math.random() * 9000) + 1000);
        Log.i(TAG, "Pairing token: " + pairingToken);
    }

    public String getPairingToken() { return pairingToken; }
    public String getLocalIp() { return localIp; }
    public String getLocalUrl() { return "http://" + localIp + ":" + PORT; }
    public void setLocalIp(String ip) { this.localIp = ip; }
    public void setModeListener(ModeListener l) { this.modeListener = l; }

    public interface ModeListener { void onModeSwitch(String mode, String param); }

    @Override
    public Response serve(IHTTPSession session) {
        String uri = session.getUri();
        try {
            // NanoHTTPD needs parseBody() for POST form data (clipboard paste)
            if (Method.POST.equals(session.getMethod())) {
                session.parseBody(new HashMap<String, String>());
            }
            if ("/pair".equals(uri))         return handlePair(session);
            if ("/key".equals(uri))          return handleKey(session);
            if ("/clipboard".equals(uri))    return handleClipboard(session);
            if ("/goto".equals(uri))          return handleGoto(session);
            if ("/search".equals(uri))        return handleSearch(session);
            if ("/status".equals(uri))        return handleStatus();
            if ("/".equals(uri))              return serveRemoteUI();
        } catch (Exception e) {
            Log.e(TAG, "serve error", e);
        }
        return newFixedLengthResponse("404 Not Found");
    }

    private Response handlePair(IHTTPSession session) {
        String token = session.getParms().get("token");
        if (pairingToken.equals(token)) return newFixedLengthResponse("OK\npaired");
        return newFixedLengthResponse("FAIL\ninvalid token");
    }

    private Response handleKey(IHTTPSession session) {
        final String key = session.getParms().get("key");
        if (key == null || key.isEmpty()) return newFixedLengthResponse("FAIL\nno key");
        new Thread(new Runnable() {
            @Override public void run() { NoahKeySim.send(key); }
        }).start();
        return newFixedLengthResponse("OK");
    }

    private Response handleClipboard(IHTTPSession session) {
        final String text = session.getParms().get("text");
        if (text == null) return newFixedLengthResponse("FAIL\nno text");
        uiHandler.post(new Runnable() {
            @Override public void run() {
                try {
                    ClipboardManager cm = (ClipboardManager)
                            NoahApp.get().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setText(text);
                    Log.d(TAG, "clipboard set");
                } catch (Exception e) { Log.e(TAG, "clipboard error", e); }
            }
        });
        return newFixedLengthResponse("OK");
    }

    private Response handleGoto(IHTTPSession session) {
        final String mode = session.getParms().get("mode");
        final String param = session.getParms().get("param");
        if (mode == null) return newFixedLengthResponse("FAIL\nno mode");
        uiHandler.post(new Runnable() {
            @Override public void run() {
                if (modeListener != null) modeListener.onModeSwitch(mode, param);
            }
        });
        return newFixedLengthResponse("OK");
    }

    private Response handleSearch(IHTTPSession session) {
        final String q = session.getParms().get("q");
        if (q == null || q.trim().isEmpty()) return newFixedLengthResponse("FAIL\nno query");
        uiHandler.post(new Runnable() {
            @Override public void run() {
                try {
                    Intent i = new Intent(NoahApp.get(), io.github.gohoski.notpipe.MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    i.putExtra("noah_search", q.trim());
                    NoahApp.get().startActivity(i);
                } catch (Exception e) { Log.e(TAG, "search", e); }
            }
        });
        return newFixedLengthResponse("OK");
    }

    private Response handleStatus() {
        return newFixedLengthResponse(
                "token=" + pairingToken + "\nip=" + localIp + "\nstatus=ok");
    }

    private Response serveRemoteUI() {
        String html = REMOTE_HTML
                .replace("{{TOKEN}}", pairingToken)
                .replace("{{IP}}", localIp)
                .replace("{{PORT}}", String.valueOf(PORT));
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html);
    }

    private static final String REMOTE_HTML =
        "<!DOCTYPE html><html><head>" +
        "<meta charset=utf-8>" +
        "<meta name='viewport' content='width=device-width,initial-scale=1,user-scalable=no'>" +
        "<style>" +
        "* { box-sizing:border-box; margin:0; padding:0; }" +
        "body { background:#0a0a0a; color:#fff; font-family:sans-serif; " +
               "min-height:100vh; display:flex; flex-direction:column; " +
               "align-items:center; padding:12px; font-size:14px; }" +
        ".h { font-size:20px; font-weight:bold; color:#ff6b00; margin-bottom:4px; text-align:center; }" +
        ".sub { font-size:12px; color:#888; margin-bottom:14px; text-align:center; }" +
        ".info { background:#1a1a1a; border-radius:8px; padding:10px 16px; margin-bottom:12px; " +
               "text-align:center; width:100%; max-width:400px; }" +
        ".panel { background:#1a1a1a; border-radius:10px; padding:12px; " +
                "width:100%; max-width:400px; margin-bottom:10px; }" +
        ".pt { font-size:11px; color:#888; margin-bottom:8px; text-transform:uppercase; }" +
        ".dpad { display:grid; grid-template-columns:56px 56px 56px; gap:4px; justify-content:center; }" +
        ".btn { background:#222; border:1px solid #333; border-radius:8px; color:#fff; " +
               "display:flex; align-items:center; justify-content:center; " +
               "cursor:pointer; font-size:16px; height:52px; -webkit-tap-highlight-color:transparent; }" +
        ".btn:active { background:#ff6b00; border-color:#ff6b00; }" +
        ".brow { display:flex; gap:6px; margin-top:4px; }" +
        ".btn2 { background:#1a1a1a; border:1px solid #444; border-radius:6px; color:#fff; " +
                "flex:1; padding:10px 0; font-size:13px; cursor:pointer; text-align:center; }" +
        ".btn2:active { background:#ff6b00; }" +
        ".modes { display:flex; flex-wrap:wrap; gap:6px; }" +
        ".mbtn { background:#1a1a1a; border:1px solid #ff6b00; border-radius:6px; " +
                "color:#ff6b00; padding:7px 12px; font-size:12px; cursor:pointer; }" +
        ".mbtn:active { background:#ff6b00; color:#fff; }" +
        ".txt { background:#111; border:1px solid #333; border-radius:6px; color:#fff; " +
               "width:100%; padding:10px; font-size:13px; resize:none; min-height:72px; }" +
        ".snd { background:#ff6b00; border:none; border-radius:6px; color:#fff; " +
               "width:100%; padding:12px; font-size:14px; cursor:pointer; margin-top:6px; }" +
        ".ok { color:#44ff44; font-size:11px; text-align:center; margin-top:4px; height:16px; }" +
        ".ft { font-size:10px; color:#444; text-align:center; margin-top:8px; line-height:1.6; }" +
        "</style></head><body>" +

        "<div class='h'>The Last Noah</div>" +
        "<div class='sub'>Remote Control &nbsp;|&nbsp; Code: <span id='tok' style='color:#ff6b00'>{{TOKEN}}</span></div>" +

        "<div class='info'>" +
        "  TV Box IP: <span style='color:#fff'>{{IP}}</span>" +
        "  &nbsp; Port: <span style='color:#fff'>{{PORT}}</span>" +
        "</div>" +

        "<div class='panel'>" +
        "<div class='pt'>Mode</div>" +
        "<div class='modes'>" +
        "<button class='mbtn' onclick=\"goto('youtube')\">YouTube</button>" +
        "<button class='mbtn' onclick=\"goto('iptv')\">IPTV</button>" +
        "<button class='mbtn' onclick=\"goto('mirror')\">Mirror</button>" +
        "<button class='mbtn' onclick=\"goto('menu')\">Menu</button>" +
        "</div></div>" +

        "<div class='panel'>" +
        "<div class='pt'>D-Pad</div>" +
        "<div class='dpad'>" +
        "<div></div>" +
        "<button class='btn' onclick=\"send('UP')\">▲</button><div></div>" +
        "<button class='btn' onclick=\"send('LEFT')\">◀</button>" +
        "<button class='btn' onclick=\"send('ENTER')\" style='background:#333'>●</button>" +
        "<button class='btn' onclick=\"send('RIGHT')\">▶</button><div></div>" +
        "<button class='btn' onclick=\"send('DOWN')\">▼</button><div></div>" +
        "</div>" +
        "<div class='brow'>" +
        "<button class='btn2' onclick=\"send('BACK')\">← Back</button>" +
        "<button class='btn2' onclick=\"send('HOME')\">⌂ Home</button>" +
        "<button class='btn2' onclick=\"send('MENU')\">☰ Menu</button>" +
        "</div></div>" +

        "<div class='panel'>" +
        "<div class='pt'>Playback</div>" +
        "<div class='brow'>" +
        "<button class='btn2' onclick=\"send('PLAY')\">▶ Play</button>" +
        "<button class='btn2' onclick=\"send('PAUSE')\">⏸ Pause</button>" +
        "<button class='btn2' onclick=\"send('PLAY_PAUSE')\">⏯</button>" +
        "</div>" +
        "<div class='brow'>" +
        "<button class='btn2' onclick=\"send('FF')\">⏩ +10s</button>" +
        "<button class='btn2' onclick=\"send('REW')\">⏪ -10s</button>" +
        "</div>" +
        "<div class='brow'>" +
        "<button class='btn2' onclick=\"send('VOL_UP')\">🔊 Vol+</button>" +
        "<button class='btn2' onclick=\"send('VOL_DOWN')\">🔉 Vol-</button>" +
        "<button class='btn2' onclick=\"send('VOL_MUTE')\">🔇 Mute</button>" +
        "</div></div>" +

        "<div class='panel'>" +
        "<div class='pt'>Paste URL / Text</div>" +
        "<textarea class='txt' id='clip' placeholder='Paste YouTube URL, IPTV URL, or any text…'></textarea>" +
        "<button class='snd' onclick='paste()'>Paste to TV Box</button>" +
        "<div id='ok' class='ok'></div>" +
        "</div>" +

        "<div class='ft'>" +
        "Open <span style='color:#888'>{{IP}}:{{PORT}}</span> on phone browser (same Wi-Fi)<br>" +
        "Use shalev.eu.org relay for control outside the house" +
        "</div>" +

        "<script>" +
        "var BASE='http://{{IP}}:{{PORT}}';" +
        "function send(k){var x=new XMLHttpRequest();" +
        "x.open('POST',BASE+'/key?key='+encodeURIComponent(k),true);x.send()}" +
        "function paste(){var t=document.getElementById('clip').value;if(!t)return;" +
        "var x=new XMLHttpRequest();" +
        "x.open('POST',BASE+'/clipboard?text='+encodeURIComponent(t),true);" +
        "x.onload=function(){document.getElementById('clip').value='';" +
        "document.getElementById('ok').textContent='✓ Pasted!';" +
        "setTimeout(function(){document.getElementById('ok').textContent=''},2000)};" +
        "x.onerror=function(){document.getElementById('ok').textContent='Failed'};x.send()}" +
        "function goto(m){var t=document.getElementById('clip').value;" +
        "var x=new XMLHttpRequest();" +
        "x.open('POST',BASE+'/goto?mode='+m+'&param='+encodeURIComponent(t||''),true);x.send()}" +
        "</script></body></html>";
}