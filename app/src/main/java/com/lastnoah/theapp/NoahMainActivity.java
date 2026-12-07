package com.lastnoah.theapp;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.ClipboardManager;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.gohoski.notpipe.R;
import android.widget.Toast;

import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.util.Enumeration;

/** The Last Noah — main launcher.
 *  Wraps notPipe's YouTube client with IPTV + Mirror + Remote layers. */
public class NoahMainActivity extends Activity {
    private static final String TAG = "NoahMain";

    // UI
    private LinearLayout menuLayout, statusBar;
    private Button mbtnYouTube, mbtnIPTV, mbtnMirror, mbtnRemote, mbtnPhone;
    private TextView ipText, pairingText, wanText, cacheText;

    // Servers
    private LocalServer localServer;
    private WanRelayClient wanClient;
    private Handler handler;
    private SharedPreferences prefs;
    private String localIp = "127.0.0.1";
    private String pairingToken = "0000";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.noah_main);

        handler = new Handler(Looper.getMainLooper());
        prefs = NoahApp.get().getPrefs();
        localIp = getLocalIp();
        ipText = (TextView) findViewById(R.id.ip_text);
        pairingText = (TextView) findViewById(R.id.pairing_text);
        wanText = (TextView) findViewById(R.id.wan_status_text);
        cacheText = (TextView) findViewById(R.id.cache_text);
        menuLayout = (LinearLayout) findViewById(R.id.menu_layout);
        statusBar = (LinearLayout) findViewById(R.id.status_bar);
        mbtnYouTube = (Button) findViewById(R.id.mbtn_yt);
        mbtnIPTV = (Button) findViewById(R.id.mbtn_iptv);
        mbtnMirror = (Button) findViewById(R.id.mbtn_mirror);
        mbtnRemote = (Button) findViewById(R.id.mbtn_remote);
        mbtnPhone = (Button) findViewById(R.id.mbtn_phone);

        // Focusable for D-pad
        for (Button b : new Button[]{mbtnYouTube, mbtnIPTV, mbtnMirror, mbtnRemote}) {
            b.setFocusable(true);
            b.setFocusableInTouchMode(false);
        }
        mbtnPhone.setFocusable(true);
        mbtnPhone.setFocusableInTouchMode(false);

        mbtnYouTube.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(NoahMainActivity.this,
                        io.github.gohoski.notpipe.MainActivity.class));
            }
        });
        mbtnIPTV.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(NoahMainActivity.this, NoahIPTVActivity.class));
            }
        });
        mbtnMirror.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(NoahMainActivity.this, NoahMirrorActivity.class);
                startActivity(i);
            }
        });
        mbtnRemote.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPairingInfo(); }
        });
        mbtnPhone.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(NoahMainActivity.this, NoahMirrorActivity.class)); }
        });

        ipText.setText("IP: " + localIp);
        startLocalServer();
        startWanRelay();
    }

    private void startLocalServer() {
        try {
            localServer = new LocalServer();
            localServer.setLocalIp(localIp);
            localServer.setModeListener(new LocalServer.ModeListener() {
                @Override public void onModeSwitch(String mode, String param) {
                    if ("youtube".equals(mode)) {
                        startActivity(new Intent(NoahMainActivity.this,
                                io.github.gohoski.notpipe.MainActivity.class));
                    } else if ("iptv".equals(mode)) {
                        startActivity(new Intent(NoahMainActivity.this, NoahIPTVActivity.class));
                    } else if ("mirror".equals(mode)) {
                        startActivity(new Intent(NoahMainActivity.this, NoahMirrorActivity.class));
                    }
                    if (param != null && !param.isEmpty()) {
                        try {
                            ClipboardManager cm = (ClipboardManager)
                                    getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null) cm.setText(param);
                        } catch (Exception e) {}
                    }
                }
            });
            localServer.start();
            pairingToken = localServer.getPairingToken();
            handler.post(new Runnable() {
                @Override public void run() { pairingText.setText("Code: " + pairingToken); }
            });
        } catch (Exception e) {
            Toast.makeText(this, "Server error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void startWanRelay() {
        wanClient = new WanRelayClient(pairingToken);
        wanClient.setListener(new WanRelayClient.WanListener() {
            @Override public void onWanStatus(String status, final boolean connected) {
                final String s = status;
                handler.post(new Runnable() {
                    @Override public void run() {
                        wanText.setText(s);
                        wanText.setTextColor(connected ? 0xFF44FF44 : 0xFF888888);
                    }
                });
            }
            @Override public void onWanActivity() {}
            @Override public void onModeSwitch(String mode, String param) {
                if ("youtube".equals(mode)) {
                    startActivity(new Intent(NoahMainActivity.this,
                            io.github.gohoski.notpipe.MainActivity.class));
                } else if ("mirror".equals(mode)) {
                    startActivity(new Intent(NoahMainActivity.this, NoahMirrorActivity.class));
                }
            }
        });
        wanClient.start();
    }

    private void showPairingInfo() {
        final String url = "http://" + localIp + ":8080";
        String info = "Pairing Code: " + pairingToken + "\n\n"
                + "Local (same Wi-Fi):\n"
                + "  Open phone browser:\n"
                + "  " + url + "\n\n"
                + "Remote (anywhere):\n"
                + "  Visit connect.shalev.eu.org/noah/relay\n"
                + "  Enter code: " + pairingToken;
        new android.app.AlertDialog.Builder(this)
                .setTitle("Remote Control")
                .setMessage(info)
                .setPositiveButton("Open Browser", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        try { startActivity(new Intent(Intent.ACTION_VIEW,
                                android.net.Uri.parse(url))); }
                        catch (Exception e) { Toast.makeText(NoahMainActivity.this, "No browser", Toast.LENGTH_SHORT).show(); }
                    }
                })
                .setNeutralButton("Copy IP", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        try {
                            final ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null) cm.setText(url);
                            Toast.makeText(NoahMainActivity.this, "Copied!", Toast.LENGTH_SHORT).show();
                        } catch (Exception e) {}
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Exit The Last Noah?")
                    .setPositiveButton("Yes", new android.content.DialogInterface.OnClickListener() {
                        @Override public void onClick(android.content.DialogInterface d, int w) { finish(); }
                    })
                    .setNegativeButton("No", null)
                    .show();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        if (localServer != null) localServer.stop();
        if (wanClient != null) wanClient.stop();
        super.onDestroy();
    }

    private String getLocalIp() {
        try {
            for (Enumeration<NetworkInterface> ni = NetworkInterface.getNetworkInterfaces();
                 ni.hasMoreElements(); ) {
                NetworkInterface iface = ni.nextElement();
                for (Enumeration<java.net.InetAddress> ia = iface.getInetAddresses();
                     ia.hasMoreElements(); ) {
                    java.net.InetAddress addr = ia.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && !addr.isLinkLocalAddress())
                        return addr.getHostAddress();
                }
            }
        } catch (Exception e) { android.util.Log.e(TAG, "getLocalIp", e); }
        return "127.0.0.1";
    }
}